import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCoverageSpanLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) ->
            codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") }
        }
        return GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()),
            daysAssembled = dayCodes.size, rawRowsUsed = records.size,
            duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(),
            rowsByDataType = emptyMap(),
        )
    }
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps", "weight_kg"),
        "2026-12-19" to listOf("steps"),
    )
    val s = GoogleHealthRawCoverageSpanLogic.analyze(build, dates)!!
    check(s.firstCoveredDate == "2026-12-14" && s.lastCoveredDate == "2026-12-19") { "estremi: $s" }
    check(s.spanDays == 6 && s.coveredDaysInSpan == 3 && s.emptyDaysInSpan == 3) { "ampiezza: $s" }
    check(s.densityPercent == 50.0) { "densita': $s" }
    val text = GoogleHealthRawCoverageSpanLogic.spanText(build, dates)!!
    check(text.contains("dal 2026-12-14 al 2026-12-19, ampiezza 6 giorni")) { "testo: $text" }
    check(text.contains("densita' 50,0%")) { "testo densita': $text" }
    // Un solo giorno coperto: ampiezza 1, densita' 100%.
    val single = buildFor("2026-12-16" to listOf("steps"))
    val s1 = GoogleHealthRawCoverageSpanLogic.analyze(single, dates)!!
    check(s1.spanDays == 1 && s1.densityPercent == 100.0 && s1.emptyDaysInSpan == 0) { "singolo: $s1" }
    // Nessun giorno coperto = null dichiarato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawCoverageSpanLogic.analyze(emptyBuild, dates) == null) { "vuoto = null" }
    check(GoogleHealthRawCoverageSpanLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawCoverageSpanCheck OK: intervallo 14-19 ampiezza 6 densita' 50,0%, singolo 1/100%, vuoto null")
}
