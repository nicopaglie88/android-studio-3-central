import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSemesterTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di semestre: 2026-06-29..2026-07-02
    val dates = listOf("2026-06-29", "2026-06-30", "2026-07-01", "2026-07-02")
    val build = buildFor(
        "2026-06-29" to listOf("steps", "steps", "steps"),
        "2026-06-30" to listOf("distance_km"),
        "2026-07-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-07-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarSemesterTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "semestri: ${s.rows.size}" }
    val h1 = s.rows[0]
    check(h1.semester == "2026-H1" && h1.days == 2 && h1.topType == "steps" && h1.topTypeRecords == 3 && h1.totalRecords == 4) { "H1: $h1" }
    val h2 = s.rows[1]
    check(h2.semester == "2026-H2" && h2.days == 2 && h2.topType == "sleep" && h2.topTypeRecords == 2 && h2.totalRecords == 2) { "H2 solo finestra: $h2" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarSemesterTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarSemesterTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarSemesterTopTypeLogic.calendarSemesterTopTypeText(build, dates)!!
    check(text.contains("2026-H1 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawCalendarSemesterTopTypeCheck OK: H1 steps 3/4, H2 sleep 2/2 solo finestra, vuoto dichiarato, date vuote null")
}
