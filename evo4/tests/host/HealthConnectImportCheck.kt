import it.evoluzione.evo4.data.health.HealthConnectImport
import it.evoluzione.evo4.data.health.HealthConnectMapping
import it.evoluzione.evo4.data.health.HealthConnectPlan
import it.evoluzione.evo4.data.health.HcAvailability
import it.evoluzione.evo4.data.health.HcDayAggregate
import it.evoluzione.evo4.data.health.HcMappingResult
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.SyncEngine
import it.evoluzione.evo4.evoluzione.DataSource
import it.evoluzione.evo4.ui.evoluzione.buildEvoluzioneState
import it.evoluzione.evo4.ui.evoluzione.currentEvoluzioneState

/**
 * Verifica host cablaggio Health Connect (passo 28): stato fonte solo con
 * disponibilità piena e zero permessi mancanti, testi onesti per ogni
 * condizione, riepilogo import (non eseguito / vuoto / replay / scritto /
 * scartati dichiarati), persistenza idempotente simulata con SyncEngine
 * sulla stessa semantica di EvoRepository.applyHealthConnect, riga HC in
 * Evoluzione con testo reale.
 */
fun main() {
    val all = HealthConnectPlan.READ_PERMISSIONS
    val someMissing = all - "android.permission.health.READ_STEPS"

    // Stato fonte: collegata solo AVAILABLE + 0 mancanti.
    check(HealthConnectImport.isConnected(HcAvailability.AVAILABLE, emptySet())) { "collegata piena" }
    check(!HealthConnectImport.isConnected(HcAvailability.AVAILABLE, someMissing)) { "permessi parziali != collegata" }
    check(!HealthConnectImport.isConnected(HcAvailability.UNAVAILABLE, emptySet())) { "non disponibile != collegata" }
    check(!HealthConnectImport.isConnected(HcAvailability.UPDATE_REQUIRED, emptySet())) { "update != collegata" }
    val st = HealthConnectImport.statuses(HcAvailability.AVAILABLE, emptySet())
    check(st.first { it.source == DataSource.HEALTH_CONNECT }.connected) { "status HC collegata" }
    check(st.first { it.source == DataSource.ZEPP_BILANCIA }.connected) { "status Zepp via HC collegata" }
    check(HealthConnectImport.statuses(HcAvailability.AVAILABLE, someMissing).all { !it.connected }) { "permessi mancanti: nessuna collegata" }

    // Testi onesti distinti.
    check(HealthConnectImport.statusText(HcAvailability.UNAVAILABLE, emptySet()).contains("non disponibile")) { "testo unavailable" }
    check(HealthConnectImport.statusText(HcAvailability.UPDATE_REQUIRED, emptySet()).contains("aggiornamento")) { "testo update" }
    check(HealthConnectImport.statusText(HcAvailability.AVAILABLE, someMissing).contains("mancanti (11 di 12)")) { "testo permessi: ${HealthConnectImport.statusText(HcAvailability.AVAILABLE, someMissing)}" }
    check(HealthConnectImport.statusText(HcAvailability.AVAILABLE, emptySet()) == "Collegata") { "testo collegata" }

    // Dati reali-tipo 2026-12-18 (passi 24110, sonno 370) via mapping reale.
    val mapping = HealthConnectMapping.mapDays(listOf(
        HcDayAggregate(recordDate = "2026-12-18", steps = 24110, sleepDurationMin = 370, weightKg = 500.0)
    ))
    check(mapping.records.size == 2 && mapping.rejected.size == 1) { "mapping: $mapping" }

    // Import non eseguito (applied=null): dichiara il motivo, nessun conteggio.
    val notRun = HealthConnectImport.summarize(HcAvailability.AVAILABLE, someMissing, mapping, null)
    check(notRun.contains("mancanti") && !notRun.contains("valori nuovi")) { "non eseguito onesto: $notRun" }

    // Persistenza idempotente: stessa semantica di applyHealthConnect (SyncEngine su mappa esistente).
    val store = mutableMapOf<String, DailyValueRecord>()
    val first = SyncEngine.applyDailyValues(store, mapping.records)
    check(first == ApplyResult(2, 0, 0) && store.size == 2) { "prima applicazione: $first" }
    val replay = SyncEngine.applyDailyValues(store, mapping.records)
    check(replay == ApplyResult(0, 0, 2) && store.size == 2) { "replay senza duplicati: $replay" }
    val corrected = HealthConnectMapping.mapDay(HcDayAggregate(recordDate = "2026-12-18", steps = 25000))
    val upd = SyncEngine.applyDailyValues(store, corrected.records)
    check(upd == ApplyResult(0, 1, 0) && store["steps|2026-12-18"]?.valueNumeric == 25000.0) { "correzione 1 update: $upd" }

    // Riepiloghi: scritto con scartato dichiarato, replay, vuoto.
    val written = HealthConnectImport.summarize(HcAvailability.AVAILABLE, emptySet(), mapping, first)
    check(written.contains("2 valori nuovi") && written.contains("1 valori scartati")) { "riepilogo scritto: $written" }
    val replayText = HealthConnectImport.summarize(HcAvailability.AVAILABLE, emptySet(), mapping, replay)
    check(replayText.contains("già aggiornato") && replayText.contains("nessun duplicato")) { "riepilogo replay: $replayText" }
    val emptyText = HealthConnectImport.summarize(HcAvailability.AVAILABLE, emptySet(), HcMappingResult(emptyList(), emptyList()), ApplyResult(0, 0, 0))
    check(emptyText.contains("nessun dato") && emptyText.contains("nessun valore scritto")) { "riepilogo vuoto: $emptyText" }

    // Riga HC in Evoluzione: testo reale del lettore, conteggio fonti coerente.
    val ui = buildEvoluzioneState(st, null, 5, hcStatusText = HealthConnectImport.statusText(HcAvailability.AVAILABLE, emptySet()))
    val hcRow = ui.rows.first { it.label == "Health Connect" }
    check(hcRow.connected && hcRow.statusText == "Collegata" && ui.connectedCount == 2) { "riga HC: $hcRow / ${ui.connectedCount}" }
    val uiMissing = currentEvoluzioneState(5, null,
        statuses = HealthConnectImport.statuses(HcAvailability.AVAILABLE, someMissing),
        hcStatusText = HealthConnectImport.statusText(HcAvailability.AVAILABLE, someMissing))
    check(!uiMissing.rows.first { it.label == "Health Connect" }.connected && uiMissing.connectedCount == 0) { "riga HC permessi mancanti non collegata" }
    check(uiMissing.rows.first { it.label == "Health Connect" }.statusText.contains("mancanti")) { "riga HC testo permessi" }

    println("HealthConnectImportCheck OK: collegata solo AVAILABLE+0 permessi mancanti, Zepp via HC stessa condizione, testi unavailable/update/permessi distinti, import non eseguito dichiarato, scritto 2 nuovi con 1 scartato dichiarato, replay 0 duplicati e correzione 1 update, vuoto senza valori scritti, riga Evoluzione coerente")
}
