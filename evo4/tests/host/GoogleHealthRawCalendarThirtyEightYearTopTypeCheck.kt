import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di blocchi 2014-2051, 2052-2089
    val dates = listOf("2051-12-31", "2052-01-01", "2052-01-02")
    val build = buildFor(
        "2051-12-31" to listOf("steps", "steps", "distance_km"),
        "2052-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2052-01-02" to listOf("sleep_duration_min"),
        "2052-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarThirtyEightYearTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "blocchi: ${s.rows.size}" }
    val b1 = s.rows[0]
    check(b1.period == "2014-2051" && b1.days == 1 && b1.topType == "steps" && b1.topTypeRecords == 2 && b1.totalRecords == 3) { "2014-2051: $b1" }
    val b2 = s.rows[1]
    check(b2.period == "2052-2089" && b2.days == 2 && b2.topType == "sleep" && b2.topTypeRecords == 3 && b2.totalRecords == 3) { "2052-2089 solo finestra: $b2" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarThirtyEightYearTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarThirtyEightYearTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarThirtyEightYearTopTypeLogic.calendarThirtyEightYearTopTypeText(build, dates)!!
    check(text.contains("2052-2089 sleep 3/3")) { "testo: $text" }
    println("GoogleHealthRawCalendarThirtyEightYearTopTypeCheck OK: 2014-2051 steps 2/3, 2052-2089 sleep 3/3 solo finestra, vuoto dichiarato, date vuote null")
}
