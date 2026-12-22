import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di ventiquattrennio: 2039-12-31..2040-01-02
    val dates = listOf("2039-12-31", "2040-01-01", "2040-01-02")
    val build = buildFor(
        "2039-12-31" to listOf("steps", "steps", "distance_km"),
        "2040-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2040-01-02" to listOf("sleep_duration_min"),
        "2040-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarTwentyFourYearTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "ventiquattrenni: ${s.rows.size}" }
    val y25 = s.rows[0]
    check(y25.period == "2016-2039" && y25.days == 1 && y25.topType == "steps" && y25.topTypeRecords == 2 && y25.totalRecords == 3) { "2016-2039: $y25" }
    val y26 = s.rows[1]
    check(y26.period == "2040-2063" && y26.days == 2 && y26.topType == "sleep" && y26.topTypeRecords == 3 && y26.totalRecords == 3) { "2040-2063 solo finestra: $y26" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarTwentyFourYearTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarTwentyFourYearTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarTwentyFourYearTopTypeLogic.calendarTwentyFourYearTopTypeText(build, dates)!!
    check(text.contains("2016-2039 steps 2/3")) { "testo: $text" }
    println("GoogleHealthRawCalendarTwentyFourYearTopTypeCheck OK: 2016-2039 steps 2/3, 2040-2063 sleep 3/3 solo finestra, vuoto dichiarato, date vuote null")
}
