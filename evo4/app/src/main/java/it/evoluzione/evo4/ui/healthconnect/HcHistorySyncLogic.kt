package it.evoluzione.evo4.ui.healthconnect

import java.time.LocalDate

/**
 * Logica pura dello STORICO Health Connect e della SYNC 7 GIORNI
 * (checklist P1-21: «Health Connect storico, sync 7 giorni e
 * WorkManager in background»).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API/WorkManager reale in questo file:
 *   record e permessi sono forniti dal chiamante; il piano di
 *   sincronizzazione in background e' DICHIARATO come dati (finestra,
 *   intervallo, vincoli), mai affermato come gia' registrato nel
 *   sistema: l'arruolamento reale del worker e la lettura reale da
 *   Health Connect restano un passo successivo dichiarato;
 * - FINESTRA SYNC di esattamente 7 giorni dichiarati (HC_SYNC_WINDOW_DAYS)
 *   che termina alla data finale fornita inclusa: data finale non
 *   reale AAAA-MM-GG = rifiuto dichiarato, mai corretta; i record
 *   fuori finestra sono conteggiati e mai importati in silenzio;
 * - record valido solo per un tipo autorizzato dai permessi concessi
 *   forniti (stessa regola P1-20: concessione per tipo, mai estesa),
 *   con data reale e valore finito nell'intervallo dichiarato del
 *   tipo; invalidi/non autorizzati = rifiuti conteggiati, mai usati;
 * - SYNC IDEMPOTENTE: la chiave di un record e' tipo|data|valore;
 *   riapplicare lo stesso lotto allo storico esistente aggiunge 0
 *   record e li dichiara «gia' presenti», nessun duplicato mai;
 * - STORICO per giorno: ogni giorno della finestra ha il suo slot
 *   dichiarato, i giorni senza record sono dichiarati SENZA DATI e
 *   conteggiati, mai riempiti con zero o con valori di altri giorni;
 * - ultimo sync: solo se il chiamante fornisce data/ora reali del
 *   completamento; assente = «mai sincronizzato» dichiarato, mai
 *   una data inventata.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Giorni della finestra di sincronizzazione dichiarata P1-21. */
const val HC_SYNC_WINDOW_DAYS: Int = 7

/** Intervallo dichiarato del lavoro periodico in background (ore). */
const val HC_SYNC_PERIODIC_HOURS: Long = 6L

/** Vincolo di rete dichiarato per il lavoro in background. */
const val HC_SYNC_REQUIRES_NETWORK: Boolean = true

data class HcSyncPlan(
    val windowDays: Int,
    val periodicHours: Long,
    val requiresNetwork: Boolean,
    /** Arruolamento reale in WorkManager collegato: mai, per ora (dichiarato). */
    val workerEnqueued: Boolean = false,
    val statusText: String,
)

/**
 * Piano di sincronizzazione DICHIARATO: finestra 7 giorni, lavoro
 * periodico ogni 6 ore con vincolo di rete. L'arruolamento reale
 * del worker in WorkManager NON e' collegato a questa logica e
 * viene dichiarato non attivo, mai presunto registrato.
 */
fun buildHcSyncPlan(): HcSyncPlan = HcSyncPlan(
    windowDays = HC_SYNC_WINDOW_DAYS,
    periodicHours = HC_SYNC_PERIODIC_HOURS,
    requiresNetwork = HC_SYNC_REQUIRES_NETWORK,
    workerEnqueued = false,
    statusText = "Piano sync Health Connect dichiarato: finestra $HC_SYNC_WINDOW_DAYS giorni, " +
        "lavoro periodico ogni $HC_SYNC_PERIODIC_HOURS ore con vincolo di rete; " +
        "arruolamento reale in WorkManager non ancora collegato, mai presunto attivo",
)

data class HcHistoryDay(
    /** Data ISO AAAA-MM-GG del giorno nella finestra. */
    val date: String,
    /** Record validi del giorno, in ordine di fornitura. */
    val records: List<HcSample>,
    val statusText: String,
)

data class HcHistoryState(
    /** Data finale dichiarata della finestra; null = finestra non valida dichiarata. */
    val endDate: String?,
    /** Uno slot per ognuno dei 7 giorni della finestra, dal piu' vecchio al piu' recente. */
    val days: List<HcHistoryDay>,
    /** Record validi importati nella finestra. */
    val importedRecords: Int,
    /** Record rifiutati: non autorizzati, data non valida o valore fuori intervallo/non finito. */
    val rejectedRecords: Int,
    /** Record validi ma fuori dalla finestra di 7 giorni: conteggiati, mai importati. */
    val outsideWindowRecords: Int,
    /** Giorni della finestra senza alcun record valido. */
    val daysWithoutData: Int,
    val statusText: String,
)

private fun parseIsoDayOrNull(text: String?): LocalDate? {
    if (text.isNullOrBlank()) return null
    return runCatching { LocalDate.parse(text.trim()) }.getOrNull()
}

/** Chiave idempotente dichiarata di un record: tipo|data|valore. */
fun hcRecordKey(sample: HcSample): String = "${sample.kind.name}|${sample.date}|${sample.value}"

/**
 * Storico Health Connect sulla finestra di 7 giorni che termina a
 * [endDate] inclusa, dai soli record e permessi forniti.
 */
fun buildHcHistoryState(
    grantedPermissions: Set<String>,
    records: List<HcSample>,
    endDate: String,
): HcHistoryState {
    val end = parseIsoDayOrNull(endDate)
        ?: return HcHistoryState(
            endDate = null,
            days = emptyList(),
            importedRecords = 0,
            rejectedRecords = 0,
            outsideWindowRecords = 0,
            daysWithoutData = 0,
            statusText = "Storico Health Connect non calcolabile: data finale «$endDate» non valida (serve AAAA-MM-GG, data di calendario reale), mai corretta",
        )
    val start = end.minusDays((HC_SYNC_WINDOW_DAYS - 1).toLong())

    var rejected = 0
    var outside = 0
    val byDay = LinkedHashMap<LocalDate, MutableList<HcSample>>()
    var day = start
    while (!day.isAfter(end)) {
        byDay[day] = ArrayList()
        day = day.plusDays(1)
    }
    for (r in records) {
        val d = parseIsoDayOrNull(r.date)
        when {
            !r.kind.isGranted(grantedPermissions) -> rejected++
            d == null -> rejected++
            !r.value.isFinite() || r.value < r.kind.minValue || r.value > r.kind.maxValue -> rejected++
            d.isBefore(start) || d.isAfter(end) -> outside++
            else -> byDay.getValue(d).add(HcSample(r.kind, d.toString(), r.value))
        }
    }

    val days = byDay.entries.map { (d, recs) ->
        HcHistoryDay(
            date = d.toString(),
            records = recs.toList(),
            statusText = if (recs.isEmpty()) {
                "$d: nessun dato Health Connect, dichiarato senza dati, mai zero inventato"
            } else {
                "$d: ${recs.size} record validi importati"
            },
        )
    }
    val imported = days.sumOf { it.records.size }
    val without = days.count { it.records.isEmpty() }
    return HcHistoryState(
        endDate = end.toString(),
        days = days,
        importedRecords = imported,
        rejectedRecords = rejected,
        outsideWindowRecords = outside,
        daysWithoutData = without,
        statusText = "Storico Health Connect $start → $end ($HC_SYNC_WINDOW_DAYS giorni dichiarati): " +
            "$imported record importati, $without giorni senza dati dichiarati" +
            (if (rejected > 0) ", $rejected record rifiutati e conteggiati" else "") +
            (if (outside > 0) ", $outside record fuori finestra conteggiati e mai importati" else ""),
    )
}

data class HcSyncMergeResult(
    /** Storico risultante: esistente + nuovi, senza duplicati, ordine stabile. */
    val history: List<HcSample>,
    /** Record effettivamente aggiunti da questo lotto. */
    val addedRecords: Int,
    /** Record del lotto gia' presenti nello storico: dichiarati, mai duplicati. */
    val alreadyPresentRecords: Int,
    val statusText: String,
)

/**
 * Applica un lotto di sync allo storico esistente in modo
 * IDEMPOTENTE: un record con la stessa chiave tipo|data|valore di
 * uno gia' presente non viene aggiunto una seconda volta; il
 * replay dello stesso lotto aggiunge 0 record.
 */
fun mergeHcSyncBatch(existing: List<HcSample>, batch: List<HcSample>): HcSyncMergeResult {
    val seen = existing.map { hcRecordKey(it) }.toMutableSet()
    val merged = existing.toMutableList()
    var added = 0
    var already = 0
    for (r in batch) {
        if (seen.add(hcRecordKey(r))) {
            merged.add(r)
            added++
        } else {
            already++
        }
    }
    return HcSyncMergeResult(
        history = merged.toList(),
        addedRecords = added,
        alreadyPresentRecords = already,
        statusText = "Sync Health Connect: $added record aggiunti, $already gia' presenti dichiarati, nessun duplicato",
    )
}

data class HcLastSync(
    /** Data ISO AAAA-MM-GG del completamento dichiarato. */
    val date: String,
    val addedRecords: Int,
)

data class HcSyncStatusState(
    val plan: HcSyncPlan,
    /** Ultimo sync completato dichiarato; null = mai sincronizzato dichiarato. */
    val lastSync: HcLastSync?,
    val statusText: String,
)

/**
 * Stato sync onesto: ultimo completamento solo dai dati dichiarati
 * forniti dal chiamante; nessun completamento fornito = «mai
 * sincronizzato» dichiarato, mai una data inventata.
 */
fun buildHcSyncStatusState(lastSync: HcLastSync?): HcSyncStatusState {
    val plan = buildHcSyncPlan()
    val valid = lastSync?.takeIf { parseIsoDayOrNull(it.date) != null && it.addedRecords >= 0 }
    return HcSyncStatusState(
        plan = plan,
        lastSync = valid,
        statusText = if (valid == null) {
            "Health Connect: mai sincronizzato in questa schermata (dichiarato); ${plan.statusText}"
        } else {
            "Health Connect: ultimo sync dichiarato il ${valid.date} con ${valid.addedRecords} record aggiunti; ${plan.statusText}"
        },
    )
}

// ---------- Persistenza tollerante ultimo sync (una riga: data|aggiunti) ----------

fun serializeHcLastSync(lastSync: HcLastSync?): String =
    if (lastSync == null) "" else "${lastSync.date}|${lastSync.addedRecords}"

fun parseHcLastSync(raw: String?): HcLastSync? {
    if (raw.isNullOrBlank()) return null
    val f = raw.trim().split("|")
    if (f.size < 2) return null
    val d = parseIsoDayOrNull(f[0]) ?: return null
    val n = f[1].trim().toIntOrNull() ?: return null
    if (n < 0) return null
    return HcLastSync(d.toString(), n)
}

// ---------- Schermata (passo 128): stato, operazioni dichiarate, store ----------

/** Data finale dichiarata normalizzata; null = assente o non reale, mai corretta. */
fun parseHcSyncEndDate(raw: String?): String? = parseIsoDayOrNull(raw)?.toString()

data class HcHistorySyncUiState(
    /** Permessi DICHIARATI concessi in questa schermata (non verificati dal sistema, dichiarato). */
    val grantedPermissions: Set<String>,
    /** Lotto di record DICHIARATI in attesa di sync, in ordine di inserimento. */
    val pendingRecords: List<HcSample>,
    /** Storico importato dichiarato (record gia' sincronizzati), in ordine stabile. */
    val historyRecords: List<HcSample>,
    /** Data finale dichiarata normalizzata della finestra; null = non impostata/valida dichiarata. */
    val endDate: String?,
    /** Storico 7 giorni derivato dai soli record importati; null = data finale non valida dichiarata. */
    val history: HcHistoryState?,
    /** Anteprima del lotto sulla finestra: conteggi onesti prima del sync; null = data finale non valida. */
    val batchPreview: HcHistoryState?,
    /** Ultimo sync completato dichiarato; null = mai sincronizzato dichiarato. */
    val lastSync: HcLastSync?,
    val syncStatus: HcSyncStatusState,
    /** Lettura reale Health Connect collegata a questa schermata: mai, per ora (dichiarato). */
    val realReadConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = syncStatus.statusText
}

/**
 * Stato schermata onesto: permessi, lotto e storico sono quelli
 * DICHIARATI in questa schermata e salvati in locale; la lettura
 * reale da Health Connect e l'arruolamento reale del worker
 * WorkManager NON sono ancora collegati a questa schermata,
 * quindi nessun valore viene letto dal sistema e il piano in
 * background non viene mai presunto attivo.
 */
fun buildHcHistorySyncUiState(
    grantedPermissions: Set<String>,
    pendingRecords: List<HcSample>,
    historyRecords: List<HcSample>,
    endDateRaw: String?,
    lastSync: HcLastSync?,
): HcHistorySyncUiState {
    val endDate = parseHcSyncEndDate(endDateRaw)
    return HcHistorySyncUiState(
        grantedPermissions = grantedPermissions,
        pendingRecords = pendingRecords,
        historyRecords = historyRecords,
        endDate = endDate,
        history = endDate?.let { buildHcHistoryState(grantedPermissions, historyRecords, it) },
        batchPreview = endDate?.let { buildHcHistoryState(grantedPermissions, pendingRecords, it) },
        lastSync = buildHcSyncStatusState(lastSync).lastSync,
        syncStatus = buildHcSyncStatusState(lastSync),
        realReadConnected = false,
    )
}

data class HcPendingResult(
    val records: List<HcSample>,
    val reason: String?,
)

/**
 * Aggiunge un record al lotto DICHIARATO in attesa di sync: data
 * reale, valore finito e nell'intervallo dichiarato del tipo
 * richiesti, altrimenti rifiuto dichiarato (cosi' il lotto
 * persistito si rilegge sempre esatto). Autorizzazione del tipo
 * e finestra NON sono giudicate qui: le conta il sync (rifiuti e
 * fuori finestra conteggiati, mai corretti). Stessa chiave
 * tipo|data|valore gia' nel lotto = rifiuto dichiarato, mai un
 * duplicato nel lotto.
 */
fun addHcPendingRecord(pending: List<HcSample>, sample: HcSample): HcPendingResult {
    val day = parseIsoDayOrNull(sample.date)
        ?: return HcPendingResult(pending, "Data «${sample.date}» non valida (serve AAAA-MM-GG, data di calendario reale): record rifiutato")
    if (!sample.value.isFinite() || sample.value < sample.kind.minValue || sample.value > sample.kind.maxValue) {
        return HcPendingResult(pending, "Valore ${sample.value} fuori dall'intervallo dichiarato per ${sample.kind.label} (${sample.kind.minValue}–${sample.kind.maxValue} ${sample.kind.unit}): record rifiutato, mai corretto")
    }
    val normalized = HcSample(sample.kind, day.toString(), sample.value)
    if (pending.any { hcRecordKey(it) == hcRecordKey(normalized) }) {
        return HcPendingResult(pending, "Record gia' presente nel lotto dichiarato (chiave ${hcRecordKey(normalized)}): duplicato rifiutato")
    }
    return HcPendingResult(pending + normalized, null)
}

/** Rimuove un record dal lotto per chiave tipo|data|valore: assente = rifiuto dichiarato. */
fun removeHcPendingRecord(pending: List<HcSample>, sample: HcSample): HcPendingResult {
    if (pending.none { hcRecordKey(it) == hcRecordKey(sample) }) {
        return HcPendingResult(pending, "Nessun record ${sample.kind.label} del ${sample.date} con quel valore nel lotto dichiarato: rimozione rifiutata")
    }
    return HcPendingResult(pending.filterNot { hcRecordKey(it) == hcRecordKey(sample) }, null)
}

data class HcSyncRunResult(
    /** Storico risultante dopo il sync; invariato se reason != null. */
    val historyRecords: List<HcSample>,
    /** Ultimo sync dichiarato dopo questa esecuzione; invariato se reason != null. */
    val lastSync: HcLastSync?,
    /** Esito del merge idempotente; null se reason != null. */
    val merge: HcSyncMergeResult?,
    /** Anteprima del lotto sulla finestra usata dal sync; null se reason != null. */
    val batchState: HcHistoryState?,
    val reason: String?,
)

/**
 * Esegue il sync DICHIARATO: dal lotto passano solo i record
 * validi nella finestra di 7 giorni (autorizzati, in intervallo,
 * in finestra — gli altri restano conteggiati nell'anteprima e
 * mai importati), poi il merge idempotente li aggiunge allo
 * storico: rieseguire lo stesso sync aggiunge 0 record e dichiara
 * i «gia' presenti». L'ultimo sync dichiarato usa la data finale
 * della finestra, mai una data inventata.
 */
fun runHcDeclaredSync(
    grantedPermissions: Set<String>,
    historyRecords: List<HcSample>,
    pendingRecords: List<HcSample>,
    endDateRaw: String?,
    previousLastSync: HcLastSync?,
): HcSyncRunResult {
    val endDate = parseHcSyncEndDate(endDateRaw)
        ?: return HcSyncRunResult(historyRecords, previousLastSync, null, null,
            "Data finale «$endDateRaw» non valida o non impostata (serve AAAA-MM-GG, data di calendario reale): sync rifiutato, mai corretto")
    val batchState = buildHcHistoryState(grantedPermissions, pendingRecords, endDate)
    val candidates = batchState.days.flatMap { it.records }
    val merge = mergeHcSyncBatch(historyRecords, candidates)
    return HcSyncRunResult(
        historyRecords = merge.history,
        lastSync = HcLastSync(endDate, merge.addedRecords),
        merge = merge,
        batchState = batchState,
        reason = null,
    )
}

interface HcHistorySyncStore {
    fun readPermissionsRaw(): String?
    fun writePermissionsRaw(raw: String)
    fun readPendingRaw(): String?
    fun writePendingRaw(raw: String)
    fun readHistoryRaw(): String?
    fun writeHistoryRaw(raw: String)
    fun readLastSyncRaw(): String?
    fun writeLastSyncRaw(raw: String)
    fun readEndDateRaw(): String?
    fun writeEndDateRaw(raw: String)
}

/** Salvataggio: persiste permessi, lotto, storico, ultimo sync e data finale dichiarati. */
fun persistHcHistorySyncData(
    store: HcHistorySyncStore,
    grantedPermissions: Set<String>,
    pendingRecords: List<HcSample>,
    historyRecords: List<HcSample>,
    endDate: String?,
    lastSync: HcLastSync?,
    message: String = "Dati storico/sync Health Connect salvati su questo dispositivo",
): HcHistorySyncUiState {
    store.writePermissionsRaw(serializeHcGrantedPermissions(grantedPermissions))
    store.writePendingRaw(serializeHcSamples(pendingRecords))
    store.writeHistoryRaw(serializeHcSamples(historyRecords))
    store.writeLastSyncRaw(serializeHcLastSync(lastSync))
    store.writeEndDateRaw(endDate ?: "")
    return buildHcHistorySyncUiState(grantedPermissions, pendingRecords, historyRecords, endDate, lastSync)
        .copy(savedMessage = message)
}
