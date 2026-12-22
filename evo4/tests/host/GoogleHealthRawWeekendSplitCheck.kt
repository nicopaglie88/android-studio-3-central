import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendSplitLogic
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
        )
    }
    val dates = listOf(
        "2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17",
        "2026-12-18", "2026-12-19", "2026-12-20",
    )
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "distance_km"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km"),
        "2026-12-19" to listOf("steps", "distance_km", "weight_kg", "floors_climbed"),
        "2026-12-20" to listOf("steps", "distance_km"),
    )
    val s = GoogleHealthRawWeekendSplitLogic.analyze(build, dates)!!
    check(kotlin.math.abs(s.weekdayAvgTypes - 1.6) < 0.001 && s.weekendAvgTypes == 3.0) { "medie: $s" }
    check(s.weekdayDays == 5 && s.weekendDays == 2 && kotlin.math.abs(s.diffTypes - 1.4) < 0.001) { "conteggi/diff: $s" }
    val text = GoogleHealthRawWeekendSplitLogic.splitText(build, dates)!!
    check(text.contains("weekend media 3/8") && text.contains("+1,4")) { "testo: $text" }
    check(GoogleHealthRawWeekendSplitLogic.analyze(build, listOf("2026-12-14", "2026-12-15")) == null) { "solo feriali = null" }
    check(GoogleHealthRawWeekendSplitLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawWeekendSplitLogic.analyze(emptyBuild, dates)!!
    check(e.weekdayAvgTypes == 0.0 && e.weekendAvgTypes == 0.0 && e.diffTypes == 0.0) { "vuoto: $e" }
    println("GoogleHealthRawWeekendSplitCheck OK: feriali 1,6 weekend 3,0 diff +1,4, solo-feriali null")
}
