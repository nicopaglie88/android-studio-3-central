import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di quinquennio: 2024-12-30..2025-01-02
    val dates = listOf("2024-12-30", "2024-12-31", "2025-01-01", "2025-01-02")
    val build = buildFor(
        "2024-12-30" to listOf("steps", "steps"),
        "2024-12-31" to listOf("steps", "distance_km"),
        "2025-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2025-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarFiveYearTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "quinquenni: ${s.rows.size}" }
    val y25 = s.rows[0]
    check(y25.period == "2020-2024" && y25.days == 2 && y25.topType == "steps" && y25.topTypeRecords == 3 && y25.totalRecords == 4) { "2020-24: $y25" }
    val y26 = s.rows[1]
    check(y26.period == "2025-2029" && y26.days == 2 && y26.topType == "sleep" && y26.topTypeRecords == 2 && y26.totalRecords == 2) { "2026 solo finestra: $y26" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarFiveYearTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarFiveYearTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarFiveYearTopTypeLogic.calendarFiveYearTopTypeText(build, dates)!!
    check(text.contains("2020-2024 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawCalendarFiveYearTopTypeCheck OK: 2020-2024 steps 3/4, 2025-2029 sleep 2/2 solo finestra, vuoto dichiarato, date vuote null")
}
