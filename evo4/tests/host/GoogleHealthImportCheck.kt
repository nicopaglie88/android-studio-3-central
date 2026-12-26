import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.sync.ApplyResult

/**
 * Verifica host orchestrazione import Google Health (passo 236):
 * collegata solo con fetcher server configurato E consenso OAuth
 * Google, testi distinti e onesti, finestra con le regole della sync,
 * riepilogo (non eseguito / vuoto / replay / scritto / parziale
 * dichiarato / scartati dichiarati).
 */
fun main() {
    // Stato fonte: servono ENTRAMBI i prerequisiti.
    check(GoogleHealthImport.isConnected(serverConfigured = true, oauthConsentGranted = true)) { "collegata piena" }
    check(!GoogleHealthImport.isConnected(serverConfigured = false, oauthConsentGranted = true)) { "senza server != collegata" }
    check(!GoogleHealthImport.isConnected(serverConfigured = true, oauthConsentGranted = false)) { "senza consenso != collegata" }
    check(!GoogleHealthImport.isConnected(serverConfigured = false, oauthConsentGranted = false)) { "senza nulla != collegata" }

    // Testi onesti distinti.
    check(GoogleHealthImport.statusText(false, false).contains("non attivo")) { "testo server (lotto 629)" }
    check(GoogleHealthImport.statusText(false, true).contains("non attivo")) { "server prima del consenso (lotto 629)" }
    check(GoogleHealthImport.statusText(true, false).contains("Consenso OAuth Google")) { "testo consenso" }
    check(GoogleHealthImport.statusText(true, true) == "Collegata") { "testo collegata" }

    // Finestra: 7 giorni crescenti a cavallo d'anno; rifiuti come la sync.
    val window = GoogleHealthImport.windowDates("2027-01-02", 7)
    check(window == listOf("2026-12-27", "2026-12-28", "2026-12-29", "2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02")) { "finestra: $window" }
    check(GoogleHealthImport.windowDates("02/01/2027", 7).isEmpty()) { "data non ISO = finestra vuota" }
    check(GoogleHealthImport.windowDates("2027-01-02", 0).isEmpty() && GoogleHealthImport.windowDates("2027-01-02", 32).isEmpty()) { "finestra fuori 1..31 rifiutata" }
    check(GoogleHealthImport.IMPORT_DAYS == 7 && GoogleHealthImport.IMPORT_LABEL.contains("7 giorni")) { "etichetta finestra coerente" }

    val oneRecord = GoogleHealthMappingResult(
        listOf(DailyValueRecord("steps", "2026-12-18", 24110.0, "passi", "google_health")), emptyList())
    val emptyMapping = GoogleHealthMappingResult(emptyList(), emptyList())

    // Non eseguito: applied null dichiara il prerequisito mancante, non conta valori.
    check(GoogleHealthImport.summarize(false, false, oneRecord, emptyList(), null).contains("non attivo")) { "riepilogo non eseguito server (lotto 629)" }
    check(GoogleHealthImport.summarize(true, false, oneRecord, emptyList(), null).contains("non ancora concesso")) { "riepilogo non eseguito consenso" }

    // Vuoto onesto.
    check(GoogleHealthImport.summarize(true, true, emptyMapping, emptyList(), ApplyResult(0, 0, 0)).contains("nessun dato")) { "riepilogo vuoto" }

    // Replay: gia' aggiornato, nessun duplicato.
    val replay = GoogleHealthImport.summarize(true, true, oneRecord, emptyList(), ApplyResult(0, 0, 1))
    check(replay.contains("già aggiornato") && replay.contains("nessun duplicato")) { "riepilogo replay: $replay" }

    // Scritto + parziale dichiarato + scartati dichiarati.
    val partial = GoogleHealthImport.summarize(
        true, true,
        GoogleHealthMappingResult(oneRecord.records, listOf("steps: passi fuori range")),
        listOf("sleep", "weight"),
        ApplyResult(1, 0, 0),
    )
    check(partial.contains("1 valori nuovi") && partial.contains("parziale: 2 tipi di dato non arrivati") && partial.contains("1 valori fuori intervallo scartati")) { "riepilogo parziale: $partial" }

    println("GoogleHealthImportCheck OK: collegata solo con fetcher E consenso OAuth Google, testi onesti distinti, finestra sync 7 giorni, riepiloghi non eseguito/vuoto/replay/scritto/parziale/scartati dichiarati")
}
