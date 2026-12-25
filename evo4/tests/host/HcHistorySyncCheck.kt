import it.evoluzione.evo4.ui.healthconnect.HC_SYNC_PERIODIC_HOURS
import it.evoluzione.evo4.ui.healthconnect.HC_SYNC_WINDOW_DAYS
import it.evoluzione.evo4.ui.healthconnect.HcDataKind
import it.evoluzione.evo4.ui.healthconnect.HcLastSync
import it.evoluzione.evo4.ui.healthconnect.HcSample
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncStore
import it.evoluzione.evo4.ui.healthconnect.addHcPendingRecord
import it.evoluzione.evo4.ui.healthconnect.buildHcHistoryState
import it.evoluzione.evo4.ui.healthconnect.buildHcHistorySyncUiState
import it.evoluzione.evo4.ui.healthconnect.buildHcSyncPlan
import it.evoluzione.evo4.ui.healthconnect.buildHcSyncStatusState
import it.evoluzione.evo4.ui.healthconnect.hcRecordKey
import it.evoluzione.evo4.ui.healthconnect.mergeHcSyncBatch
import it.evoluzione.evo4.ui.healthconnect.parseHcGrantedPermissions
import it.evoluzione.evo4.ui.healthconnect.parseHcLastSync
import it.evoluzione.evo4.ui.healthconnect.parseHcSamples
import it.evoluzione.evo4.ui.healthconnect.parseHcSyncEndDate
import it.evoluzione.evo4.ui.healthconnect.persistHcHistorySyncData
import it.evoluzione.evo4.ui.healthconnect.removeHcPendingRecord
import it.evoluzione.evo4.ui.healthconnect.runHcDeclaredSync
import it.evoluzione.evo4.ui.healthconnect.serializeHcLastSync
import it.evoluzione.evo4.ui.healthconnect.setHcKindGranted

/**
 * Verifica host Storico Health Connect e sync 7 giorni (P1-21 da
 * mappa checklist R230): finestra esatta di 7 giorni con data finale
 * reale, record solo per tipi autorizzati e negli intervalli
 * dichiarati, giorni senza dati dichiarati e mai riempiti, record
 * fuori finestra conteggiati e mai importati, merge di sync
 * idempotente senza duplicati, piano WorkManager solo dichiarato e
 * mai presunto arruolato, ultimo sync mai inventato.
 */
fun main() {
    check(HC_SYNC_WINDOW_DAYS == 7 && HC_SYNC_PERIODIC_HOURS == 6L) { "finestra 7 giorni e periodo 6 ore dichiarati" }
    val plan = buildHcSyncPlan()
    check(!plan.workerEnqueued && plan.requiresNetwork && plan.statusText.contains("non e' ancora collegata")) { "piano WorkManager dichiarato, mai presunto arruolato: $plan" }

    val granted = setOf(
        "android.permission.health.READ_SLEEP",
        "android.permission.health.READ_HEART_RATE",
    )
    val records = listOf(
        HcSample(HcDataKind.SLEEP, "2026-12-14", 400.0), // primo giorno finestra
        HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0), // data finale
        HcSample(HcDataKind.HEART_RATE, "2026-12-20", 62.0),
        HcSample(HcDataKind.HRV, "2026-12-20", 55.0), // non autorizzato: rifiutato
        HcSample(HcDataKind.SLEEP, "2026-12-13", 390.0), // fuori finestra (prima)
        HcSample(HcDataKind.SLEEP, "2026-12-21", 390.0), // fuori finestra (dopo)
        HcSample(HcDataKind.HEART_RATE, "2026-02-30", 60.0), // data irreale: rifiutato
        HcSample(HcDataKind.SLEEP, "2026-12-19", 2000.0), // fuori intervallo: rifiutato
    )
    val h = buildHcHistoryState(granted, records, "2026-12-20")
    check(h.endDate == "2026-12-20" && h.days.size == 7 && h.days.first().date == "2026-12-14" && h.days.last().date == "2026-12-20") { "finestra esatta 7 giorni inclusiva: ${h.days.map { it.date }}" }
    check(h.importedRecords == 3 && h.rejectedRecords == 3 && h.outsideWindowRecords == 2) { "conteggi onesti importati/rifiutati/fuori finestra: $h" }
    check(h.daysWithoutData == 5 && h.days.first { it.date == "2026-12-15" }.statusText.contains("nessun dato Health Connect")) { "giorni senza dati detti in chiaro: $h" }
    check(h.days.last().records.size == 2 && h.statusText.contains("5 giorni senza dati")) { "storico per giorno derivato: ${h.statusText}" }

    val bad = buildHcHistoryState(granted, records, "2026-02-30")
    check(bad.endDate == null && bad.days.isEmpty() && bad.statusText.contains("non valida")) { "data finale irreale rifiutata, mai corretta: ${bad.statusText}" }
    val empty = buildHcHistoryState(granted, emptyList(), "2026-12-20")
    check(empty.importedRecords == 0 && empty.daysWithoutData == 7) { "storico vuoto onesto: 7 giorni senza dati dichiarati" }

    // Merge idempotente: primo lotto aggiunge, replay aggiunge 0
    val batch = listOf(
        HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0),
        HcSample(HcDataKind.HEART_RATE, "2026-12-20", 62.0),
    )
    val m1 = mergeHcSyncBatch(emptyList(), batch)
    check(m1.addedRecords == 2 && m1.alreadyPresentRecords == 0 && m1.history.size == 2) { "primo merge aggiunge: $m1" }
    val m2 = mergeHcSyncBatch(m1.history, batch)
    check(m2.addedRecords == 0 && m2.alreadyPresentRecords == 2 && m2.history.size == 2) { "replay stesso lotto: 0 aggiunti, nessun duplicato: $m2" }
    val m3 = mergeHcSyncBatch(m1.history, batch + HcSample(HcDataKind.SLEEP, "2026-12-19", 430.0))
    check(m3.addedRecords == 1 && m3.alreadyPresentRecords == 2 && m3.history.size == 3) { "merge parziale: solo il nuovo aggiunto: $m3" }
    check(hcRecordKey(batch[0]) == "SLEEP|2026-12-20|450.0") { "chiave idempotente dichiarata tipo|data|valore" }
    check(mergeHcSyncBatch(emptyList(), batch + batch[0]).alreadyPresentRecords == 1) { "duplicato dentro lo stesso lotto contato gia' presente, mai aggiunto due volte" }

    // Ultimo sync: mai inventato, roundtrip tollerante
    val never = buildHcSyncStatusState(null)
    check(never.lastSync == null && never.statusText.contains("nessun aggiornamento registrato")) { "nessun aggiornamento registrato, detto in chiaro: ${never.statusText}" }
    val done = buildHcSyncStatusState(HcLastSync("2026-12-20", 3))
    check(done.lastSync?.addedRecords == 3 && done.statusText.contains("ultimo aggiornamento il 2026-12-20")) { "ultimo aggiornamento dai dati registrati: ${done.statusText}" }
    check(buildHcSyncStatusState(HcLastSync("2026-02-30", 3)).lastSync == null) { "ultimo sync con data irreale scartato dichiarato" }
    check(parseHcLastSync(serializeHcLastSync(HcLastSync("2026-12-20", 3))) == HcLastSync("2026-12-20", 3)) { "ultimo sync roundtrip" }
    check(parseHcLastSync(null) == null && parseHcLastSync("") == null && parseHcLastSync("riga-corrotta") == null && parseHcLastSync("2026-12-20|-1") == null) { "ultimo sync parse tollerante onesto" }
    check(serializeHcLastSync(null) == "") { "mai sincronizzato serializzato vuoto dichiarato" }

    println("HcHistorySyncCheck OK: finestra sync esatta di 7 giorni con data finale reale e giorni senza dati dichiarati mai riempiti, record solo autorizzati e in intervallo con rifiuti e fuori finestra conteggiati, merge idempotente con replay a zero aggiunte e nessun duplicato, piano WorkManager dichiarato e mai presunto arruolato, ultimo sync mai inventato e persistenza tollerante")

    // Stato schermata (passo 128): lotto dichiarato, sync idempotente, store
    check(parseHcSyncEndDate("2026-12-20") == "2026-12-20" && parseHcSyncEndDate("2026-02-30") == null && parseHcSyncEndDate(null) == null && parseHcSyncEndDate("") == null) { "data finale dichiarata: solo date reali, mai corrette" }
    val p1 = addHcPendingRecord(emptyList(), HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0))
    check(p1.reason == null && p1.records.size == 1) { "record aggiunto al lotto dichiarato: $p1" }
    check(addHcPendingRecord(p1.records, HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0)).reason!!.contains("gia' presente nel lotto")) { "duplicato nel lotto rifiutato dichiarato" }
    check(addHcPendingRecord(p1.records, HcSample(HcDataKind.SLEEP, "2026-02-30", 400.0)).reason!!.contains("non valida")) { "data irreale nel lotto rifiutata" }
    check(addHcPendingRecord(p1.records, HcSample(HcDataKind.SLEEP, "2026-12-20", 2000.0)).reason!!.contains("fuori dall'intervallo")) { "valore fuori intervallo nel lotto rifiutato" }
    check(addHcPendingRecord(p1.records, HcSample(HcDataKind.SLEEP, "2026-12-20", Double.NaN)).reason!!.contains("fuori dall'intervallo")) { "valore non finito nel lotto rifiutato" }
    val pending = listOf(
        HcSample(HcDataKind.SLEEP, "2026-12-20", 450.0),
        HcSample(HcDataKind.HEART_RATE, "2026-12-19", 62.0),
        HcSample(HcDataKind.HRV, "2026-12-20", 55.0), // non autorizzato: contato rifiutato dal sync
        HcSample(HcDataKind.SLEEP, "2026-12-10", 400.0), // fuori finestra: contato, mai importato
    )
    val rm = removeHcPendingRecord(pending, pending[1])
    check(rm.reason == null && rm.records.size == 3 && rm.records.none { it.kind == HcDataKind.HEART_RATE }) { "rimozione dal lotto per chiave: $rm" }
    check(removeHcPendingRecord(pending, HcSample(HcDataKind.SLEEP, "2026-01-01", 1.0)).reason!!.contains("Nessun record")) { "rimozione assente dal lotto rifiutata" }

    val run1 = runHcDeclaredSync(granted, emptyList(), pending, "2026-12-20", null)
    check(run1.reason == null && run1.merge?.addedRecords == 2 && run1.historyRecords.size == 2 && run1.historyRecords.map { it.kind } == listOf(HcDataKind.HEART_RATE, HcDataKind.SLEEP)) { "sync dichiarato importa solo i validi in finestra, in ordine di giorno: $run1" }
    check(run1.batchState?.rejectedRecords == 1 && run1.batchState?.outsideWindowRecords == 1) { "sync: rifiutati e fuori finestra conteggiati: ${run1.batchState}" }
    check(run1.lastSync == HcLastSync("2026-12-20", 2)) { "ultimo sync dichiarato sulla data finale finestra: ${run1.lastSync}" }
    val run2 = runHcDeclaredSync(granted, run1.historyRecords, pending, "2026-12-20", run1.lastSync)
    check(run2.merge?.addedRecords == 0 && run2.merge?.alreadyPresentRecords == 2 && run2.historyRecords.size == 2) { "replay sync dichiarato: 0 aggiunti, nessun duplicato: ${run2.merge}" }
    val runBad = runHcDeclaredSync(granted, emptyList(), pending, "2026-02-30", null)
    check(runBad.reason != null && runBad.historyRecords.isEmpty() && runBad.lastSync == null) { "sync con data finale irreale rifiutato, mai corretto: ${runBad.reason}" }

    class MemStore : HcHistorySyncStore {
        var permissionsRaw: String? = null
        var pendingRaw: String? = null
        var historyRaw: String? = null
        var lastSyncRaw: String? = null
        var endDateRaw: String? = null
        override fun readPermissionsRaw(): String? = permissionsRaw
        override fun writePermissionsRaw(raw: String) { permissionsRaw = raw }
        override fun readPendingRaw(): String? = pendingRaw
        override fun writePendingRaw(raw: String) { pendingRaw = raw }
        override fun readHistoryRaw(): String? = historyRaw
        override fun writeHistoryRaw(raw: String) { historyRaw = raw }
        override fun readLastSyncRaw(): String? = lastSyncRaw
        override fun writeLastSyncRaw(raw: String) { lastSyncRaw = raw }
        override fun readEndDateRaw(): String? = endDateRaw
        override fun writeEndDateRaw(raw: String) { endDateRaw = raw }
    }
    val store = MemStore()
    val ui = persistHcHistorySyncData(store, granted, pending, run1.historyRecords, "2026-12-20", run1.lastSync, "salvato")
    check(ui.savedMessage == "salvato" && !ui.realReadConnected && !ui.syncStatus.plan.workerEnqueued) { "stato schermata derivato, lettura reale e worker dichiarati non collegati: $ui" }
    check(ui.history?.importedRecords == 2 && ui.batchPreview?.importedRecords == 2 && ui.endDate == "2026-12-20" && ui.lastSync == run1.lastSync) { "storico e anteprima lotto derivati dai soli dichiarati: ${ui.history?.statusText}" }
    check(parseHcGrantedPermissions(store.permissionsRaw) == granted && parseHcSamples(store.pendingRaw) == pending && parseHcSamples(store.historyRaw) == run1.historyRecords && parseHcLastSync(store.lastSyncRaw) == run1.lastSync && parseHcSyncEndDate(store.endDateRaw) == "2026-12-20") { "rilettura esatta da store di permessi, lotto, storico, ultimo sync e data finale" }
    val noDate = buildHcHistorySyncUiState(granted, pending, emptyList(), null, null)
    check(noDate.endDate == null && noDate.history == null && noDate.batchPreview == null && noDate.statusText.contains("nessun aggiornamento registrato")) { "senza data finale: nessun storico calcolato e nessun aggiornamento registrato" }
    val grantedSync = setHcKindGranted(emptySet(), HcDataKind.SLEEP, true)
    check(buildHcHistorySyncUiState(grantedSync, emptyList(), emptyList(), "2026-12-20", null).history?.daysWithoutData == 7) { "storico vuoto in finestra: 7 giorni senza dati dichiarati" }

    println("HcHistorySyncCheck OK: stato schermata con storico e anteprima lotto derivati dai soli dati dichiarati e lettura reale dichiarata non collegata, lotto con rifiuti dichiarati e nessun duplicato, sync dichiarato idempotente con replay a zero aggiunte e ultimo sync sulla data finale, salvataggio via store con rilettura esatta di permessi, lotto, storico, ultimo sync e data finale")
}
