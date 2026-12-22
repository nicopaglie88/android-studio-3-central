import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCoverage
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host copertura archivio grezzi per tipo (passo 251):
 * conteggi per tipo dopo deduplica, presente solo con righe reali E
 * tipo assemblato nei giorni richiesti, righe fuori finestra
 * dichiarate a parte (mai «presenti»), tipi solo-archivio fuori dal
 * conteggio di copertura, testo compatto onesto, archivio vuoto mai
 * completo, copertura completa solo con tutti i tipi del piano.
 */
fun main() {
    val date = "2026-12-18"
    // Stesso archivio del ponte (passo 246): steps x2 punti + 1 duplicato,
    // floors rollup, peso, total-calories solo archivio.
    val rowsJson = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T23:00:00Z"},
      {"data_type":"floors","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"civilEndTime":{"date":{"year":2026,"month":12,"day":19}},"floors":{"countSum":"12"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"total-calories","point_key":"rollup:2026-12-18","payload":{"civilStartTime":{"date":{"year":2026,"month":12,"day":18}},"totalCalories":{"countSum":"2500"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    val build = GoogleHealthRawImport.build(rowsJson, listOf(date))
    check(build.rowsByDataType["steps"] == 2) { "steps deduplicati: ${build.rowsByDataType}" }
    check(build.rowsByDataType["floors"] == 1 && build.rowsByDataType["weight"] == 1) {
        "conteggi per tipo: ${build.rowsByDataType}" }
    check(build.rowsByDataType["total-calories"] == 1) { "solo-archivio contato a parte: ${build.rowsByDataType}" }

    val entries = GoogleHealthRawCoverage.entries(build)
    check(entries.size == 8) { "voci in ordine di piano: ${entries.size}" }
    check(entries.map { it.dataType } == listOf(
        "steps", "distance", "floors", "sleep",
        "daily-resting-heart-rate", "weight", "daily-oxygen-saturation",
        "daily-heart-rate-variability")) { "ordine piano: ${entries.map { it.dataType }}" }
    val byType = entries.associateBy { it.dataType }
    check(byType.getValue("steps").presentInDays && byType.getValue("steps").rowsInArchive == 2) { "steps presente" }
    check(byType.getValue("floors").presentInDays && byType.getValue("weight").presentInDays) { "floors/peso presenti" }
    check(!byType.getValue("distance").presentInDays && byType.getValue("distance").rowsInArchive == 0) {
        "distance mancante senza righe" }
    check(entries.none { it.dataType == "total-calories" }) { "solo-archivio fuori dalla copertura di piano" }
    check(GoogleHealthRawCoverage.presentCount(build) == 3) { "presenti: ${GoogleHealthRawCoverage.presentCount(build)}" }
    check(!GoogleHealthRawCoverage.isComplete(build)) { "copertura parziale mai completa" }

    val text = GoogleHealthRawCoverage.coverageText(build)
    check(text.contains("3/8 tipi presenti (steps, floors, weight)")) { "testo copertura: $text" }
    check(text.contains("mancanti: distance, sleep, daily-resting-heart-rate, daily-oxygen-saturation, daily-heart-rate-variability")) {
        "testo mancanti in ordine di piano: $text" }
    check(!text.contains("fuori finestra")) { "nessuna sezione fuori finestra vuota: $text" }

    // Riepilogo del ponte: la copertura viaggia nel testo per Evoluzione.
    val summary = GoogleHealthRawImport.summarize(build, null)
    check(summary.contains("copertura archivio grezzi: 3/8 tipi presenti")) { "riepilogo con copertura: $summary" }

    // Fuori finestra: righe steps di un ALTRO giorno in archivio, giorno
    // richiesto senza righe -> in archivio ma NON presente.
    val otherDay = GoogleHealthRawImport.build(rowsJson, listOf("2026-12-19"))
    val otherEntries = GoogleHealthRawCoverage.entries(otherDay).associateBy { it.dataType }
    check(otherEntries.getValue("steps").archivedOutOfWindow) { "steps fuori finestra dichiarato" }
    check(!otherEntries.getValue("steps").presentInDays) { "fuori finestra mai presente" }
    check(GoogleHealthRawCoverage.presentCount(otherDay) == 0) { "zero presenti fuori finestra" }
    val otherText = GoogleHealthRawCoverage.coverageText(otherDay)
    check(otherText.contains("0/8 tipi presenti") && otherText.contains("in archivio ma fuori finestra: steps, floors, weight")) {
        "testo fuori finestra: $otherText" }

    // Archivio vuoto: copertura zero, mai completa, nessun presente.
    val empty = GoogleHealthRawImport.build("[]", listOf(date))
    check(GoogleHealthRawCoverage.presentCount(empty) == 0 && !GoogleHealthRawCoverage.isComplete(empty)) {
        "vuoto mai completo" }
    check(GoogleHealthRawCoverage.coverageText(empty).startsWith("copertura archivio grezzi: 0/8 tipi presenti")) {
        "testo vuoto onesto" }
    check(!GoogleHealthRawImport.summarize(empty, null).contains("copertura archivio")) {
        "riepilogo vuoto senza nota copertura (gia' dichiarato vuoto)" }

    println("GoogleHealthRawCoverageCheck OK: conteggi per tipo deduplicati, presenti 3/8 (steps/floors/weight), fuori finestra dichiarato mai presente, solo-archivio fuori copertura, vuoto mai completo")
}
