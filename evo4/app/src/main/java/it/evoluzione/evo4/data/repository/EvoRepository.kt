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
    suspend fun watermark(): Watermark = syncStateDao.load()?.toWatermark() ?: Watermark()

    suspend fun saveWatermark(watermark: Watermark) = syncStateDao.save(watermark.toEntity())

    /** Scarica i daily di [recordDate] dal remoto e li applica in Room. Replay = tutto skipped. */
    suspend fun syncDaily(recordDate: String): ApplyResult {
        val incoming = remote.fetchDailyValues(recordDate)
        val existing = dailyDao.byDate(recordDate).map { it.toRecord() }
        val scratch = existing.associateBy { it.naturalKey }.toMutableMap()
        val result = SyncEngine.applyDailyValues(scratch, incoming)
        if (incoming.isNotEmpty()) dailyDao.upsertAll(incoming.map { it.toEntity() })
        return result
    }

    /** Scarica i pasti di [mealDate] dal remoto e li applica in Room con dedup externalRequestId. */
    suspend fun syncMeals(mealDate: String): ApplyResult {
        val incoming = remote.fetchFoodMeals(mealDate)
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
    suspend fun saveMeal(meal: FoodMealRecord) = persistMeal(meal)

    /** Rimuove un pasto locale e le sue voci (FK CASCADE sulle voci). */
    suspend fun deleteMeal(backendId: String) {
        foodDao.deleteItemsOf(backendId)
        foodDao.deleteMeal(backendId)
    }

    private suspend fun persistMeal(meal: FoodMealRecord) {
        foodDao.upsertMeal(meal.toMealEntity())
        foodDao.deleteItemsOf(meal.backendId)
        foodDao.upsertItems(meal.toItemEntities())
    }

    /**
     * Consuma il change_log oltre il watermark e lo avanza (persistito).
     * Ritorna quanti eventi nuovi sono stati visti; i replay non avanzano nulla.
     */
    suspend fun advanceWatermarkFromRemote(): Int {
        val current = watermark()
        val fresh = SyncEngine.newEvents(current, remote.fetchChangeLogAfter(current))
        val last = fresh.lastOrNull() ?: return 0
        saveWatermark(current.advance(ChangeLogEntry(last.id, last.changedAt, last.tableName, last.operation, last.rowId)))
        return fresh.size
    }

    suspend fun snapshot(recordDate: String): DaySnapshot =
        DaySnapshot.from(dailyDao.byDate(recordDate).map { it.toRecord() }, recordDate)

    suspend fun diary(mealDate: String): DayDiary {
        val meals = foodDao.mealsByDate(mealDate).map { entity ->
            entity.toRecord(foodDao.itemsOf(entity.backendId))
        }
        return DayDiary(mealDate, meals)
    }

    // --- Letture locali per la Home (solo Room, nessun remoto) ---

    /** Snapshot giornalieri in [fromIso, toIso] inclusi, in ordine di data. */
    suspend fun snapshotsBetween(fromIso: String, toIso: String): List<DaySnapshot> =
        dailyDao.byDateRange(fromIso, toIso)
            .map { it.toRecord() }
            .groupBy { it.recordDate }
            .toSortedMap()
            .map { (date, records) -> DaySnapshot.from(records, date) }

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
        for (oldId in mealIdsToDelete) deleteMeal(oldId)
        for (meal in mealsToWrite) persistMeal(meal)
        for (planRecord in plansToWrite) savePlan(planRecord)
        for (session in sessionsToWrite) saveSession(session)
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
