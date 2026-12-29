package it.evoluzione.evo4.data.repository

import it.evoluzione.evo4.data.local.room.DailyValueDao
import it.evoluzione.evo4.data.local.room.FoodDao
import it.evoluzione.evo4.data.local.room.SyncStateDao
import it.evoluzione.evo4.data.local.room.toEntity
import it.evoluzione.evo4.data.local.room.toItemEntities
import it.evoluzione.evo4.data.local.room.toMealEntity
import it.evoluzione.evo4.data.local.room.toRecord
import it.evoluzione.evo4.data.local.room.toDayEntities
import it.evoluzione.evo4.data.local.room.toPlanEntity
import it.evoluzione.evo4.data.local.room.toPlanExerciseEntities
import it.evoluzione.evo4.data.local.room.toSessionEntity
import it.evoluzione.evo4.data.local.room.toSessionExerciseEntities
import it.evoluzione.evo4.data.local.room.toSetEntities
import it.evoluzione.evo4.data.local.room.toWatermark
import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.remote.RemoteDataSource
import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.SyncEngine
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Repository EVO 4.0: ponte remoto -> Room con la STESSA semantica idempotente di
 * LocalStore/SyncEngine (che restano il riferimento puro dei test host):
 * - daily: decisione inserted/updated/skipped calcolata da SyncEngine su una mappa
 *   seminata dalle righe Room esistenti, poi upsert REPLACE su PK naturale;
 * - pasti: PK = UUID backend; dedup su externalRequestId (bozza locale con id
 *   provvisorio -> sostituita dall'UUID server, mai un duplicato);
 * - watermark change_log persistito nella riga singola di sync_state (SyncStateDao):
 *   è l'equivalente suspend di WatermarkStore — l'interfaccia sincrona di LocalStore
 *   resta solo per i test host, niente runBlocking nel codice app.
 */
class EvoRepository(
    private val dailyDao: DailyValueDao,
    private val foodDao: FoodDao,
    private val syncStateDao: SyncStateDao,
    private val remote: RemoteDataSource,
    private val workoutDao: it.evoluzione.evo4.data.local.room.WorkoutDao? = null,
) {
    companion object {
        /** Lotto 507: pagina change_log = limite di default del trasporto; tetto pagine per giro. */
        const val CHANGELOG_PAGE_LIMIT: Int = 500
        const val MAX_CHANGELOG_PAGES: Int = 40
    }
    suspend fun watermark(): Watermark = syncStateDao.load()?.toWatermark() ?: Watermark()

    suspend fun saveWatermark(watermark: Watermark) = syncStateDao.save(watermark.toEntity())

    /** Scarica i daily di [recordDate] dal remoto e li applica in Room. Replay = tutto skipped. */
    suspend fun syncDaily(recordDate: String): ApplyResult {
        val existing = dailyDao.byDate(recordDate).map { it.toRecord() }
        // Lotto 602: il totale kcal server non sovrascrive il totale letto
        // da Health Connect sul telefono (sistema EVO 2.0); resta riserva.
        val incoming = it.evoluzione.evo4.data.health.TotalCaloriesSourceLogic
            .filterServerIncoming(existing, remote.fetchDailyValues(recordDate))
        val scratch = existing.associateBy { it.naturalKey }.toMutableMap()
        val result = SyncEngine.applyDailyValues(scratch, incoming)
        if (incoming.isNotEmpty()) dailyDao.upsertAll(incoming.map { it.toEntity() })
        return result
    }

    /** Scarica i pasti di [mealDate] dal remoto e li applica in Room con dedup externalRequestId. */
    suspend fun syncMeals(mealDate: String): ApplyResult =
        applyRemoteMeals(remote.fetchFoodMeals(mealDate))

    /**
     * Scarica lo STORICO pasti completo dal remoto (passo 361, correzione
     * chat alimenti da collaudo reale): la sync a finestra di 7 giorni non
     * raggiungeva i pasti storici e il catalogo integrato restava a 0 pur
     * con 75 voci storiche sul backend. Stessa applicazione idempotente di
     * [syncMeals]; replay = tutto skipped, nessun duplicato. Senza remoto
     * collegato non scarica nulla e lo dichiara (totale a zero).
     */
    suspend fun syncMealsHistory(limit: Int = 500): ApplyResult {
        if (!isRemoteConnected()) return ApplyResult(0, 0, 0)
        return applyRemoteMeals(remote.fetchAllFoodMeals(limit))
    }

    /**
     * Sync storico pasti PAGINATA e resiliente (passo 365, correzione da
     * collaudo reale 2026-12-23 15:38: lo scarico monolitico andava in
     * timeout sul telefono). Pagine da [PagedHistorySyncLogic.PAGE_SIZE]
     * pasti via limit/offset; ogni pagina e' ritentata fino a
     * [PagedHistorySyncLogic.MAX_ATTEMPTS] tentativi con attesa crescente
     * ([delayer] iniettato: in app attende davvero, nei test host no) e
     * viene applicata in Room SUBITO, appena arriva — il progresso resta
     * anche se una pagina successiva fallisce: l'esito dichiara
     * complete/parziale e l'offset fallito, mai un'eccezione che azzera
     * tutto. Alla sync successiva si riparte da offset 0 e l'applicazione
     * idempotente (UUID backend / externalRequestId) completa senza
     * duplicati. Senza remoto collegato: esito NOT_CONNECTED dichiarato.
     */
    suspend fun syncMealsHistoryPaged(
        delayer: suspend (Long) -> Unit = { kotlinx.coroutines.delay(it) },
    ): it.evoluzione.evo4.data.sync.PagedHistoryResult {
        if (!isRemoteConnected()) return it.evoluzione.evo4.data.sync.PagedHistoryResult.NOT_CONNECTED
        var downloaded = 0; var inserted = 0; var updated = 0; var skipped = 0
        var pages = 0
        while (pages < it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.MAX_PAGES) {
            val offset = it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.offsetOf(pages)
            var page: List<FoodMealRecord>? = null
            var attempts = 0
            while (page == null && attempts < it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.MAX_ATTEMPTS) {
                attempts++
                try {
                    page = remote.fetchFoodMealsPage(
                        it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.PAGE_SIZE, offset,
                    )
                } catch (e: Exception) {
                    if (attempts < it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.MAX_ATTEMPTS) {
                        delayer(it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.retryDelayMs(attempts))
                    }
                }
            }
            if (page == null) {
                // Pagina fallita dopo tutti i ritentativi: progresso conservato, parziale dichiarato.
                return it.evoluzione.evo4.data.sync.PagedHistoryResult(
                    downloadedMeals = downloaded, inserted = inserted, updated = updated,
                    skipped = skipped, pagesCompleted = pages, complete = false,
                    failedOffset = offset, attemptsOnFailedPage = attempts,
                )
            }
            val applied = applyRemoteMeals(page)
            downloaded += page.size
            inserted += applied.inserted; updated += applied.updated; skipped += applied.skipped
            pages++
            if (it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.isLastPage(page.size)) {
                return it.evoluzione.evo4.data.sync.PagedHistoryResult(
                    downloadedMeals = downloaded, inserted = inserted, updated = updated,
                    skipped = skipped, pagesCompleted = pages, complete = true,
                    failedOffset = null, attemptsOnFailedPage = 0,
                )
            }
        }
        // Tetto pagine dichiarato raggiunto senza pagina corta: parziale onesto.
        return it.evoluzione.evo4.data.sync.PagedHistoryResult(
            downloadedMeals = downloaded, inserted = inserted, updated = updated,
            skipped = skipped, pagesCompleted = pages, complete = false,
            failedOffset = it.evoluzione.evo4.data.sync.PagedHistorySyncLogic.offsetOf(pages),
            attemptsOnFailedPage = 0,
        )
    }

    /**
     * Database alimenti verificato dal remoto (lotto 867, E67-b):
     * sorgente del parametro verifiedDb del catalogo integrato.
     * Senza remoto collegato o con la lettura in errore ritorna lista
     * VUOTA: il catalogo resta locale+storico e nessun valore viene
     * inventato; l'errore di rete non rompe mai la chat/Diario.
     */
    suspend fun verifiedFoods(): List<it.evoluzione.evo4.data.model.FoodItemRecord> {
        if (!isRemoteConnected()) return emptyList()
        return runCatching { remote.fetchVerifiedFoods() }.getOrDefault(emptyList())
    }

    /** Tutti i pasti locali (storico completo in Room), per il catalogo chat. */
    suspend fun allLocalMeals(): List<FoodMealRecord> =
        foodDao.mealsAll().map { entity -> entity.toRecord(foodDao.itemsOf(entity.backendId)) }

    private suspend fun applyRemoteMeals(incomingRaw: List<FoodMealRecord>): ApplyResult {
        // Lotto 918 (E102): i pasti tombstone (cancellati in app) non
        // rientrano mai dalla sync — filtro PRIMA di ogni applicazione.
        val tombstones = foodDao.tombstones().map { entity ->
            it.evoluzione.evo4.data.sync.MealTombstone(entity.backendId, entity.externalRequestId)
        }
        val incoming = it.evoluzione.evo4.data.sync.MealDeleteLogic.filterIncoming(incomingRaw, tombstones)
        var inserted = 0; var updated = 0; var skipped = 0
        for (meal in incoming) {
            val byId = foodDao.mealById(meal.backendId)
            val byExt = meal.externalRequestId?.let { foodDao.mealByExternalRequestId(it) }
            val existingId = byId?.backendId ?: byExt?.backendId
            when {
                existingId == null -> { persistMeal(meal); inserted++ }
                existingId == meal.backendId && byId != null &&
                    byId.toRecord(foodDao.itemsOf(existingId)) == meal -> skipped++
                else -> {
                    if (existingId != meal.backendId) {
                        foodDao.deleteItemsOf(existingId)
                        foodDao.deleteMeal(existingId)
                    }
                    persistMeal(meal); updated++
                }
            }
        }
        return ApplyResult(inserted, updated, skipped)
    }

    /**
     * Persiste un singolo daily value locale (scrittura da UI, es. pesata o
     * acqua da MisuraLogic): upsert REPLACE sulla PK naturale (code, date) —
     * replay e correzioni dello stesso giorno senza duplicati.
     */
    suspend fun saveDailyValue(record: it.evoluzione.evo4.data.model.DailyValueRecord) =
        dailyDao.upsertAll(listOf(record.toEntity()))

    /**
     * Persiste un pasto locale (creato da UI con UUID client ed
     * externalRequestId = stesso UUID): REPLACE su PK, replay = nessun
     * duplicato; la futura sync lo fonde con l'UUID server via externalRequestId.
     */
    suspend fun saveMeal(meal: FoodMealRecord) = persistMeal(
        // Lotto 899 (E87): un pasto che nasce in app porta l'orario di
        // registrazione vero (istante del salvataggio). I pasti che
        // arrivano dalla fonte passano da persistMeal e conservano
        // il loro created_at, mai uno stampato a posteriori.
        if (meal.createdAt == null) {
            meal.copy(createdAt = java.time.Instant.now().toString())
        } else {
            meal
        },
    )

    /**
     * Rimuove un pasto locale e le sue voci (FK CASCADE sulle voci).
     * Lotto 918 (E102): PRIMA registra la tombstone persistente — senza,
     * la sync reimportava il pasto dal server in silenzio. La tombstone
     * si chiude solo a propagazione Neon verificata dai conteggi
     * ([propagateMealDeletions]).
     */
    suspend fun deleteMeal(backendId: String) {
        val existing = foodDao.mealById(backendId)
        foodDao.upsertTombstone(
            it.evoluzione.evo4.data.local.room.DeletedMealEntity(
                backendId = backendId,
                externalRequestId = existing?.externalRequestId,
                deletedAt = java.time.Instant.now().toString(),
            ),
        )
        deleteMealLocal(backendId)
    }

    /** Rimozione SOLO locale, senza tombstone: merge/import interni (mai una cancellazione di Nicola). */
    private suspend fun deleteMealLocal(backendId: String) {
        foodDao.deleteItemsOf(backendId)
        foodDao.deleteMeal(backendId)
    }

    /**
     * Propagazione cancellazioni pasti verso Neon (lotto 918, E102;
     * gemella di quella sedute dei lotti 504/505, stessa verifica dei
     * conteggi): istantanea server dalla lettura pasti esistente,
     * DELETE via [client], poi RI-LETTURA: la tombstone si chiude solo
     * per gli id verificati ASSENTI sul server; gli id ancora presenti
     * (DELETE rifiutata o non ancora visibile) restano tombstone — il
     * pasto non ricompare in app e l'esito resta onesto.
     * Senza remoto collegato o con lettura in errore: FAILED dichiarato,
     * tombstone intatte.
     */
    suspend fun propagateMealDeletions(
        client: it.evoluzione.evo4.data.sync.MealDeleteHttpClient,
    ): it.evoluzione.evo4.data.sync.MealDeleteResult {
        val tombstones = foodDao.tombstones()
        if (tombstones.isEmpty()) {
            return it.evoluzione.evo4.data.sync.MealDeleteResult(
                it.evoluzione.evo4.data.sync.MealDeleteOutcome.NONE,
            )
        }
        if (!isRemoteConnected()) {
            return it.evoluzione.evo4.data.sync.MealDeleteResult(
                it.evoluzione.evo4.data.sync.MealDeleteOutcome.FAILED,
                stillOnServer = tombstones.size,
            )
        }
        val serverIds = runCatching { remote.fetchAllFoodMeals(500).map { it.backendId }.toSet() }
            .getOrNull()
            ?: return it.evoluzione.evo4.data.sync.MealDeleteResult(
                it.evoluzione.evo4.data.sync.MealDeleteOutcome.FAILED,
                stillOnServer = tombstones.size,
            )
        val ids = tombstones.map { it.backendId }
        val result = client.delete(ids, serverIds)
        if (result.outcome == it.evoluzione.evo4.data.sync.MealDeleteOutcome.NO_SESSION) return result
        // Verifica dei conteggi: ri-lettura e chiusura tombstone solo
        // per gli id assenti. Ri-lettura in errore = nessuna chiusura.
        val afterIds = runCatching { remote.fetchAllFoodMeals(500).map { it.backendId }.toSet() }
            .getOrNull() ?: return result.copy(stillOnServer = tombstones.size)
        var verifiedAbsent = 0
        var still = 0
        for (tombstone in tombstones) {
            if (tombstone.backendId in afterIds) {
                still++
            } else {
                foodDao.deleteTombstone(tombstone.backendId)
                verifiedAbsent++
            }
        }
        val outcome = when {
            still == 0 && result.outcome != it.evoluzione.evo4.data.sync.MealDeleteOutcome.FAILED ->
                if (result.deletedRows > 0) it.evoluzione.evo4.data.sync.MealDeleteOutcome.DELETED
                else it.evoluzione.evo4.data.sync.MealDeleteOutcome.NONE
            result.outcome == it.evoluzione.evo4.data.sync.MealDeleteOutcome.DELETED ->
                it.evoluzione.evo4.data.sync.MealDeleteOutcome.PARTIAL
            else -> result.outcome
        }
        return result.copy(outcome = outcome, verifiedAbsent = verifiedAbsent, stillOnServer = still)
    }

    private suspend fun persistMeal(meal: FoodMealRecord) {
        foodDao.upsertMeal(meal.toMealEntity())
        foodDao.deleteItemsOf(meal.backendId)
        foodDao.upsertItems(meal.toItemEntities())
    }

    /**
     * Consuma il change_log oltre il watermark e lo avanza (persistito).
     * Ritorna quanti eventi nuovi sono stati visti; i replay non avanzano nulla.
     * Lotto 507: consuma PAGINE successive finche' una pagina torna
     * piu' corta del limite (prima: una sola pagina da 500 per giro —
     * sul campo il watermark restava fermo a ~id 533 mentre su Neon
     * gli eventi CORPO erano oltre id 13224). Tetto pagine dichiarato.
     */
    suspend fun advanceWatermarkFromRemote(): Int {
        var total = 0
        var pages = 0
        while (pages < MAX_CHANGELOG_PAGES) {
            pages++
            val current = watermark()
            val batch = remote.fetchChangeLogAfter(current)
            val fresh = SyncEngine.newEvents(current, batch)
            val last = fresh.lastOrNull() ?: break
            saveWatermark(current.advance(ChangeLogEntry(last.id, last.changedAt, last.tableName, last.operation, last.rowId)))
            total += fresh.size
            if (batch.size < CHANGELOG_PAGE_LIMIT) break
        }
        return total
    }

    /**
     * Scarico STORICO dei valori giornalieri per data (lotto 507):
     * tutta la finestra [fromIso]..[toIso] con la lettura per data
     * gia' esistente, idempotente (replay = tutto skipped). E' il
     * percorso che porta in locale anche la famiglia CORPO storica
     * (ultimo set BIA reale 2026-12-15), mai raggiunta dalla sync a
     * finestra di 7 giorni. Senza remoto collegato: totale a zero
     * date, dichiarato dal chiamante.
     */
    suspend fun syncDailyHistory(fromIso: String, toIso: String): it.evoluzione.evo4.data.sync.SyncTotals {
        if (!isRemoteConnected()) return it.evoluzione.evo4.data.sync.SyncTotals()
        val dates = it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.historyDates(fromIso, toIso)
        var totals = it.evoluzione.evo4.data.sync.SyncTotals()
        for (date in dates) {
            totals += syncDaily(date)
            totals = totals.copy(dates = totals.dates + 1)
        }
        return totals
    }

    /**
     * True se la sorgente remota e' un trasporto reale (non il segnaposto
     * non collegato). Lotto 558: con la sorgente a sessione il giudizio
     * e' sulla config di valutazione corrente (sessione valida o
     * rinnovabile), non su una fotografia all'avvio.
     */
    fun isRemoteConnected(): Boolean =
        when (val r = remote) {
            is it.evoluzione.evo4.data.remote.SessionRemoteDataSource -> r.isConnectedNow()
            else -> r !== it.evoluzione.evo4.data.remote.NotConnectedRemoteDataSource
        }

    /**
     * Sync orchestrata degli ultimi [days] giorni fino a [endIso] (inclusa):
     * per ogni data in ordine crescente applica daily+pasti, poi consuma il
     * change_log e avanza il watermark. Senza collegamento NON scarica e
     * NON avanza nulla (totale a zero date, riepilogo onesto di
     * SyncCoordinator.summarize). Finestra/data non valide = zero date.
     * Replay = inserted/updated 0, nessun duplicato.
     */
    suspend fun syncRecent(endIso: String, days: Int = 7): it.evoluzione.evo4.data.sync.SyncTotals {
        if (!isRemoteConnected()) return it.evoluzione.evo4.data.sync.SyncTotals()
        val dates = it.evoluzione.evo4.data.sync.SyncCoordinator.recentDates(endIso, days)
        var totals = it.evoluzione.evo4.data.sync.SyncTotals()
        for (date in dates) {
            totals += syncDaily(date)
            totals += syncMeals(date)
            totals = totals.copy(dates = totals.dates + 1)
        }
        if (dates.isNotEmpty()) {
            totals = totals.copy(changeLogEvents = advanceWatermarkFromRemote())
        }
        return totals
    }

    /**
     * Applica in Room il risultato del mapping Health Connect (passo 28):
     * stessa decisione SyncEngine della sync remota, seminata dai record
     * esistenti per data, poi upsert REPLACE su PK naturale. Replay dello
     * stesso lotto = tutto skipped, nessun duplicato; i valori scartati
     * dal mapping non arrivano qui (restano dichiarati in HcMappingResult).
     */
    suspend fun applyHealthConnect(
        result: it.evoluzione.evo4.data.health.HcMappingResult,
    ): ApplyResult {
        var total = ApplyResult(0, 0, 0)
        for ((date, records) in result.records.groupBy { it.recordDate }) {
            val existing = dailyDao.byDate(date).map { it.toRecord() }
            val scratch = existing.associateBy { it.naturalKey }.toMutableMap()
            val applied = SyncEngine.applyDailyValues(scratch, records)
            total = ApplyResult(
                total.inserted + applied.inserted,
                total.updated + applied.updated,
                total.skipped + applied.skipped,
            )
        }
        if (result.records.isNotEmpty()) dailyDao.upsertAll(result.records.map { it.toEntity() })
        return total
    }

    /**
     * Applica in Room il risultato del mapping Fitbit (passo 32): stessa
     * semantica idempotente di applyHealthConnect — decisione SyncEngine
     * seminata dai record esistenti per data, upsert REPLACE su PK
     * naturale. Replay = tutto skipped, nessun duplicato; source dei
     * record resta «fitbit», distinta da health_connect. I valori
     * scartati dal mapping non arrivano qui (dichiarati nel risultato).
     */
    suspend fun applyFitbit(
        result: it.evoluzione.evo4.data.fitbit.FitbitMappingResult,
    ): ApplyResult {
        var total = ApplyResult(0, 0, 0)
        for ((date, records) in result.records.groupBy { it.recordDate }) {
            val existing = dailyDao.byDate(date).map { it.toRecord() }
            val scratch = existing.associateBy { it.naturalKey }.toMutableMap()
            val applied = SyncEngine.applyDailyValues(scratch, records)
            total = ApplyResult(
                total.inserted + applied.inserted,
                total.updated + applied.updated,
                total.skipped + applied.skipped,
            )
        }
        if (result.records.isNotEmpty()) dailyDao.upsertAll(result.records.map { it.toEntity() })
        return total
    }

    /**
     * Applica in Room il risultato del mapping Google Health (passo 239):
     * stessa semantica idempotente di applyHealthConnect/applyFitbit —
     * decisione SyncEngine seminata dai record esistenti per data, upsert
     * REPLACE su PK naturale. Replay = tutto skipped, nessun duplicato;
     * source dei record resta «google_health», distinta da
     * health_connect e dalla legacy «fitbit». I valori scartati dal
     * mapping non arrivano qui (dichiarati nel risultato).
     */
    suspend fun applyGoogleHealth(
        result: it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult,
    ): ApplyResult {
        var total = ApplyResult(0, 0, 0)
        for ((date, records) in result.records.groupBy { it.recordDate }) {
            val existing = dailyDao.byDate(date).map { it.toRecord() }
            val scratch = existing.associateBy { it.naturalKey }.toMutableMap()
            val applied = SyncEngine.applyDailyValues(scratch, records)
            total = ApplyResult(
                total.inserted + applied.inserted,
                total.updated + applied.updated,
                total.skipped + applied.skipped,
            )
        }
        if (result.records.isNotEmpty()) dailyDao.upsertAll(result.records.map { it.toEntity() })
        return total
    }

    suspend fun snapshot(recordDate: String): DaySnapshot =
        DaySnapshot.from(dailyDao.byDate(recordDate).map { it.toRecord() }, recordDate)

    suspend fun diary(mealDate: String): DayDiary {
        val meals = foodDao.mealsByDate(mealDate).map { entity ->
            entity.toRecord(foodDao.itemsOf(entity.backendId))
        }
        return DayDiary(mealDate, meals)
    }

    /**
     * Pasti locali degli ultimi [days] giorni fino a oggi (per il catalogo
     * alimenti storico della chat): letti per data via diary(), nessun remoto.
     * Giorni/dates non validi = lista vuota dichiarata dal chiamante.
     */
    suspend fun recentMeals(days: Int): List<FoodMealRecord> {
        if (days <= 0) return emptyList()
        val today = java.time.LocalDate.now()
        val result = mutableListOf<FoodMealRecord>()
        for (back in 0 until days) {
            result += diary(today.minusDays(back.toLong()).toString()).meals
        }
        return result
    }

    // --- Letture locali per la Home (solo Room, nessun remoto) ---

    /** Snapshot giornalieri in [fromIso, toIso] inclusi, in ordine di data. */
    suspend fun snapshotsBetween(fromIso: String, toIso: String): List<DaySnapshot> =
        dailyDao.byDateRange(fromIso, toIso)
            .map { it.toRecord() }
            .groupBy { it.recordDate }
            .toSortedMap()
            .map { (date, records) -> DaySnapshot.from(records, date) }

    /** Numero totale di pasti locali (conteggio reale per l'inventario Cancellazione). */
    suspend fun mealCount(): Int = foodDao.mealCount()

    /** Storico pesate (date, kg) crescente per data, da TUTTI i record locali weight_kg. */
    suspend fun weightHistory(): List<Pair<String, Double>> =
        dailyDao.byCode("weight_kg").mapNotNull { entity ->
            entity.valueNumeric?.let { entity.recordDate to it }
        }

    /** True se esiste almeno una scheda locale (per la precedenza hero SPEC §2.2). */
    suspend fun hasAnyPlan(): Boolean = (workoutDao?.planCount() ?: 0) > 0

    /** Etichetta della seduta ACTIVE (in corso), se esiste: ha la precedenza hero massima. */
    suspend fun activeSessionLabel(): String? =
        workoutDao?.sessionsByStatus("ACTIVE")?.firstOrNull()
            ?.let { it.planDayLabel ?: "Seduta in corso" }

    // --- Schede/sedute locali per la sezione Allenamento (solo Room) ---

    /** Tutte le schede locali con giornate ed esercizi, ricostruite dai DAO. */
    suspend fun allPlans(): List<it.evoluzione.evo4.data.model.WorkoutPlanRecord> {
        val dao = workoutDao ?: return emptyList()
        return dao.plansAll().map { plan ->
            plan.toRecord(dao.daysOf(plan.id), dao.planExercisesOf(plan.id))
        }
    }

    /**
     * Giornate pianificate dalle schede Room locali (passo 80), nell'ordine
     * dichiarato dalle schede e, dentro ogni scheda, per posizione giornata:
     * fatti gia' letti per la logica pura Pianificazione (buildLinkedWeek).
     */
    suspend fun plannedDays(): List<it.evoluzione.evo4.ui.pianificazione.PlannedDay> =
        allPlans().flatMap { plan ->
            plan.days.sortedBy { it.position }.map { day ->
                it.evoluzione.evo4.ui.pianificazione.PlannedDay(plan.name, day.label, day.exercises.size)
            }
        }

    /** Tutte le sedute locali con esercizi e serie, ricostruite dai DAO. */
    suspend fun allSessions(): List<it.evoluzione.evo4.data.model.WorkoutSessionRecord> {
        val dao = workoutDao ?: return emptyList()
        return dao.sessionsAll().map { session ->
            session.toRecord(dao.sessionExercisesOf(session.id), dao.setsOf(session.id))
        }
    }

    /**
     * Persiste una scheda (REPLACE su PK UUID client): giornate/esercizi prima
     * cancellati (FK CASCADE sulle giornate rimuove gli esercizi orfani) e poi
     * riscritti dal record, cosi' rimozioni e rinumerazioni non lasciano residui.
     * Replay dello stesso record = stesso contenuto, nessun duplicato.
     */
    /** Eliminazione fisica di una scheda locale (lotto 533): esercizi, giornate, riga. */
    suspend fun deletePlan(planId: String) {
        val dao = workoutDao ?: return
        dao.deletePlanExercisesOf(planId)
        dao.deleteDaysOf(planId)
        dao.deletePlanRow(planId)
    }

    suspend fun savePlan(plan: it.evoluzione.evo4.data.model.WorkoutPlanRecord) {
        val dao = workoutDao ?: return
        dao.deleteDaysOf(plan.id)
        dao.upsertPlan(plan.toPlanEntity())
        dao.upsertDays(plan.toDayEntities())
        dao.upsertPlanExercises(plan.toPlanExerciseEntities())
    }

    /**
     * Applica un piano di import backup (ui/backup/BackupImportLogic, puro e
     * host-verificato): upsert REPLACE dei soli record da scrivere, rimozione
     * dei pasti fusi via externalRequestId con id diverso. Replay dello stesso
     * piano = stesse scritture idempotenti, nessun duplicato.
     */
    suspend fun applyImport(
        dailyToWrite: List<it.evoluzione.evo4.data.model.DailyValueRecord>,
        mealsToWrite: List<FoodMealRecord>,
        mealIdsToDelete: List<String>,
        plansToWrite: List<it.evoluzione.evo4.data.model.WorkoutPlanRecord>,
        sessionsToWrite: List<it.evoluzione.evo4.data.model.WorkoutSessionRecord>,
    ) {
        if (dailyToWrite.isNotEmpty()) dailyDao.upsertAll(dailyToWrite.map { it.toEntity() })
        for (oldId in mealIdsToDelete) deleteMealLocal(oldId)
        for (meal in mealsToWrite) persistMeal(meal)
        for (planRecord in plansToWrite) savePlan(planRecord)
        for (session in sessionsToWrite) saveSession(session)
    }

    /**
     * Eliminazione fisica di una seduta locale (lotto 539): serie,
     * esercizi, riga. La propagazione verso Neon avviene al giro
     * «Aggiorna» (lotto 505: righe server assenti in locale cancellate,
     * con blocco se il locale e' vuoto).
     */
    suspend fun deleteSession(sessionId: String) {
        val dao = workoutDao ?: return
        dao.deleteSetsOf(sessionId)
        dao.deleteExercisesOf(sessionId)
        dao.deleteSessionRow(sessionId)
    }

    /** Persiste una seduta (REPLACE su PK UUID client): replay = nessun duplicato. */
    suspend fun saveSession(session: it.evoluzione.evo4.data.model.WorkoutSessionRecord) {
        val dao = workoutDao ?: return
        dao.upsertSession(session.toSessionEntity())
        dao.deleteExercisesOf(session.id)
        dao.upsertSessionExercises(session.toSessionExerciseEntities())
        dao.upsertSets(session.toSetEntities())
    }
}
