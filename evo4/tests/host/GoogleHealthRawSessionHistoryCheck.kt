import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionHistoryLogic

/**
 * Verifica host storico giri grezzi di sessione (passo 254):
 * vuoto = nessun testo; giri OK accumulati con migliore copertura
 * come MASSIMO (mai somma), ultima sincronizzazione come massimo
 * fetched_at, totali di scarto sommati; un secondo giro identico
 * non gonfia la copertura.
 */
fun main() {
    check(GoogleHealthRawSessionHistoryLogic.historyText(GoogleHealthRawSessionHistory.EMPTY) == null) {
        "storico vuoto senza testo" }

    val date = "2026-12-18"
    val rowsJson = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(rowsJson, listOf(date))
    check(build.duplicatesDropped == 1 && build.presentDataTypes == listOf("steps")) {
        "build di prova: 1 duplicato, solo steps presente" }

    var history = GoogleHealthRawSessionHistoryLogic.record(GoogleHealthRawSessionHistory.EMPTY, build)
    history = GoogleHealthRawSessionHistoryLogic.record(history, build)
    check(history.turnsCompleted == 2) { "due giri registrati" }
    check(history.bestPresentTypes == 1) { "copertura migliore = massimo, non somma: ${history.bestPresentTypes}" }
    check(history.latestFetchedAtIso == "2026-12-18T22:00:00Z") { "ultima sync dai grezzi" }
    check(history.totalDuplicatesDropped == 2) { "duplicati sommati per giro" }
    val text = GoogleHealthRawSessionHistoryLogic.historyText(history)!!
    check(text.contains("giri grezzi in questa sessione: 2")) { "testo giri: $text" }
    check(text.contains("migliore copertura: 1/8")) { "testo copertura: $text" }
    check(text.contains("duplicati di archivio ignorati in sessione: 2")) { "testo duplicati: $text" }

    println("GoogleHealthRawSessionHistoryCheck OK: 2 giri, copertura migliore 1/8 (massimo), ultima sync 2026-12-18T22:00:00Z, duplicati totali 2")
}
