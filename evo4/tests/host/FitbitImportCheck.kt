import it.evoluzione.evo4.data.fitbit.FitbitApiPlan
import it.evoluzione.evo4.data.fitbit.FitbitDaySummary
import it.evoluzione.evo4.data.fitbit.FitbitImport
import it.evoluzione.evo4.data.fitbit.FitbitMapping
import it.evoluzione.evo4.data.fitbit.FitbitMappingResult
import it.evoluzione.evo4.data.fitbit.FitbitPayloadParsing
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.ApplyResult
import it.evoluzione.evo4.data.sync.SyncEngine
import it.evoluzione.evo4.evoluzione.DataSource

/**
 * Verifica host orchestrazione import Fitbit (passo 32): collegata solo
 * con fetcher server configurato E consenso OAuth, testi distinti,
 * finestra con le regole della sync, riepilogo (non eseguito / vuoto /
 * replay / scritto / parziale dichiarato / scartati dichiarati),
 * persistenza idempotente simulata con SyncEngine sulla stessa
 * semantica di EvoRepository.applyFitbit, end-to-end dai payload.
 */
fun main() {
    // Stato fonte: servono ENTRAMBI i prerequisiti.
    check(FitbitImport.isConnected(serverConfigured = true, oauthConsentGranted = true)) { "collegata piena" }
    check(!FitbitImport.isConnected(serverConfigured = false, oauthConsentGranted = true)) { "senza server != collegata" }
    check(!FitbitImport.isConnected(serverConfigured = true, oauthConsentGranted = false)) { "senza consenso != collegata" }
    check(!FitbitImport.isConnected(serverConfigured = false, oauthConsentGranted = false)) { "senza nulla != collegata" }
    check(FitbitImport.status(true, true).let { it.source == DataSource.FITBIT_SERVER && it.connected }) { "status fitbit collegata" }
    check(!FitbitImport.status(true, false).connected) { "status senza consenso non collegata" }

    // Testi onesti distinti.
    check(FitbitImport.statusText(false, false).contains("non ancora configurato")) { "testo server" }
    check(FitbitImport.statusText(false, true).contains("non ancora configurato")) { "server prima del consenso" }
    check(FitbitImport.statusText(true, false).contains("Consenso OAuth")) { "testo consenso" }
    check(FitbitImport.statusText(true, true) == "Collegata") { "testo collegata" }

    // Finestra: 7 giorni crescenti a cavallo d'anno; rifiuti come la sync.
    val window = FitbitImport.windowDates("2027-01-02", 7)
    check(window == listOf("2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02")) { "finestra: $window" }
    check(FitbitImport.windowDates("02/01/2027", 7).isEmpty()) { "data non ISO = finestra vuota" }
    check(FitbitImport.windowDates("2027-01-02", 0).isEmpty() && FitbitImport.windowDates("2027-01-02", 32).isEmpty()) { "finestra fuori 1..31 rifiutata" }
    check(FitbitImport.IMPORT_DAYS == 7 && FitbitImport.IMPORT_LABEL.contains("7 giorni")) { "etichetta finestra coerente" }

    // End-to-end dai payload ufficiali: giorno completo + giorno parziale.
    val date = "2026-12-18"
    val ep = FitbitApiPlan.endpointsFor(date)
    val activities = """{"summary":{"steps":24110,"floors":12,"restingHeartRate":58,"distances":[{"activity":"totalDistance","distance":17.25}]}}"""
    val sleep = """{"summary":{"totalMinutesAsleep":370,"stages":{"deep":60,"light":180,"rem":90,"wake":40}}}"""
    val full = FitbitPayloadParsing.assemble(date, mapOf(ep[0] to activities, ep[1] to sleep))
    check(full.missingEndpoints.size == 3) { "3 endpoint mancanti dichiarati: ${full.missingEndpoints}" }
    val mapping = FitbitMapping.mapDays(listOf(full.summary, FitbitDaySummary(recordDate = date, weightKg = 500.0)))
    // Il secondo summary ha la stessa data: i suoi record si fondono per chiave naturale nello store.
    check(mapping.records.isNotEmpty() && mapping.rejected.size == 1) { "mapping con 1 scartato: $mapping" }
    check(mapping.records.all { it.source == "fitbit" }) { "source fitbit distinta" }

    // Import non eseguito (applied=null): dichiara il motivo, nessun conteggio.
    val notRunServer = FitbitImport.summarize(false, false, mapping, full.missingEndpoints, null)
    check(notRunServer.contains("non ancora configurato") && !notRunServer.contains("valori nuovi")) { "non eseguito server: $notRunServer" }
    val notRunConsent = FitbitImport.summarize(true, false, mapping, full.missingEndpoints, null)
    check(notRunConsent.contains("Consenso OAuth")) { "non eseguito consenso: $notRunConsent" }

    // Persistenza idempotente: stessa semantica di applyFitbit (SyncEngine su mappa esistente).
    val store = mutableMapOf<String, DailyValueRecord>()
    val first = SyncEngine.applyDailyValues(store, mapping.records)
    check(first.inserted == mapping.records.size && first.updated == 0 && store.size == mapping.records.size) { "prima applicazione: $first" }
    val replay = SyncEngine.applyDailyValues(store, mapping.records)
    check(replay == ApplyResult(0, 0, mapping.records.size)) { "replay senza duplicati: $replay" }
    val corrected = FitbitMapping.mapDay(FitbitDaySummary(recordDate = date, steps = 25000))
    val upd = SyncEngine.applyDailyValues(store, corrected.records)
    check(upd == ApplyResult(0, 1, 0) && store["steps|2026-12-18"]?.valueNumeric == 25000.0) { "correzione 1 update: $upd" }

    // Riepiloghi: scritto parziale con scartato dichiarato, replay, vuoto.
    val written = FitbitImport.summarize(true, true, mapping, full.missingEndpoints, first)
    check(written.contains("valori nuovi") && written.contains("parziale: 3 endpoint") && written.contains("1 valori scartati")) { "riepilogo scritto parziale: $written" }
    val replayText = FitbitImport.summarize(true, true, mapping, emptyList(), replay)
    check(replayText.contains("già aggiornato") && replayText.contains("nessun duplicato") && !replayText.contains("parziale")) { "riepilogo replay completo: $replayText" }
    val emptyText = FitbitImport.summarize(true, true, FitbitMappingResult(emptyList(), emptyList()), emptyList(), ApplyResult(0, 0, 0))
    check(emptyText.contains("nessun dato") && emptyText.contains("nessun valore scritto")) { "riepilogo vuoto: $emptyText" }

    println("FitbitImportCheck OK: collegata solo server+consenso OAuth, testi server/consenso/collegata distinti, finestra 7g con cavallo d'anno e rifiuti, import non eseguito dichiarato, scritto parziale con 3 endpoint mancanti e 1 scartato dichiarati, replay 0 duplicati e correzione 1 update, vuoto senza valori scritti")
}
