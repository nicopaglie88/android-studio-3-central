import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayPatternLogic
import it.evoluzione.evo4.data.model.DailyValueRecord
import java.time.DayOfWeek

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
        "2026-12-16" to listOf("steps", "distance_km", "weight_kg"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps", "distance_km", "weight_kg", "floors_climbed"),
    )
    val p = GoogleHealthRawWeekdayPatternLogic.analyze(build, dates)!!
    check(p.bestWeekday == DayOfWeek.SUNDAY && p.bestWeekdayAvgTypes == 4.0) { "migliore: $p" }
    check(p.worstWeekday == DayOfWeek.TUESDAY && p.worstWeekdayAvgTypes == 1.0) { "peggiore (parita' -> primo lun->dom): $p" }
    check(p.weekdaysInWindow == 7 && p.totalDays == 7) { "conteggi: $p" }
    val text = GoogleHealthRawWeekdayPatternLogic.weekdayText(build, dates)!!
    check(text.contains("piu' coperto domenica (media 4/8 tipi)") && text.contains("meno coperto martedi' (media 1/8)")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawWeekdayPatternLogic.analyze(emptyBuild, dates)!!
    check(e.bestWeekday == DayOfWeek.MONDAY && e.bestWeekdayAvgTypes == 0.0 && e.weekdaysInWindow == 7) { "vuoto: $e" }
    check(GoogleHealthRawWeekdayPatternLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawWeekdayPatternCheck OK: migliore domenica 4, peggiore martedi' 1 (parita'), vuoto lunedi' 0")
}
