import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo d'anno: 2025-12-30..2026-01-02
    val dates = listOf("2025-12-30", "2025-12-31", "2026-01-01", "2026-01-02")
    val build = buildFor(
        "2025-12-30" to listOf("steps", "steps"),
        "2025-12-31" to listOf("steps", "distance_km"),
        "2026-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarYearTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "anni: ${s.rows.size}" }
    val y25 = s.rows[0]
    check(y25.year == "2025" && y25.days == 2 && y25.topType == "steps" && y25.topTypeRecords == 3 && y25.totalRecords == 4) { "2025: $y25" }
    val y26 = s.rows[1]
    check(y26.year == "2026" && y26.days == 2 && y26.topType == "sleep" && y26.topTypeRecords == 2 && y26.totalRecords == 2) { "2026 solo finestra: $y26" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarYearTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarYearTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarYearTopTypeLogic.calendarYearTopTypeText(build, dates)!!
    check(text.contains("2025 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawCalendarYearTopTypeCheck OK: 2025 steps 3/4, 2026 sleep 2/2 solo finestra, vuoto dichiarato, date vuote null")
}
