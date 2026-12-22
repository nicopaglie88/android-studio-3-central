import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCumulativeCoverageLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host copertura cumulativa grezzi (passo 261): tipi
 * distinti cumulati per giorno, prima data di copertura
 * completa o null dichiarato; finestra vuota = null.
 */
fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) ->
            codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") }
        }
        return GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()),
            daysAssembled = dayCodes.size, rawRowsUsed = records.size,
            duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(),
        )
    }
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19")
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps", "weight_kg"),
        "2026-12-19" to listOf("steps"),
    )
    val series = GoogleHealthRawCumulativeCoverageLogic.analyze(build, dates)!!
    check(series.map { it.cumulativeTypes } == listOf(2, 3, 3)) { "serie: $series" }
    check(series[1].newTypesThatDay == listOf("weight")) { "nuovi giorno 2: ${series[1]}" }
    check(GoogleHealthRawCumulativeCoverageLogic.firstFullCoverageDate(build, dates) == null) { "mai completa = null" }
    val text = GoogleHealthRawCumulativeCoverageLogic.cumulativeText(build, dates)!!
    check(text.contains("3/8") && text.contains("mai raggiunta")) { "testo: $text" }
    // Copertura completa raggiunta il secondo giorno.
    val allCodes = listOf("steps", "distance_km", "floors_climbed", "resting_hr_bpm", "sleep_duration_min", "weight_kg", "spo2_percent", "hrv_ms")
    val fullBuild = buildFor(
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to allCodes,
        "2026-12-19" to listOf("steps"),
    )
    check(GoogleHealthRawCumulativeCoverageLogic.firstFullCoverageDate(fullBuild, dates) == "2026-12-18") { "completa il 18" }
    val fullText = GoogleHealthRawCumulativeCoverageLogic.cumulativeText(fullBuild, dates)!!
    check(fullText.contains("8/8") && fullText.contains("2026-12-18") && fullText.contains("giorno 2")) { "testo completa: $fullText" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyText = GoogleHealthRawCumulativeCoverageLogic.cumulativeText(emptyBuild, dates)!!
    check(emptyText.contains("0/8") && emptyText.contains("mai raggiunta")) { "vuoto dichiarato: $emptyText" }
    check(GoogleHealthRawCumulativeCoverageLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawCumulativeCoverageCheck OK: serie 2/3/3, completa il 2026-12-18 giorno 2, vuoto 0/8")
}
