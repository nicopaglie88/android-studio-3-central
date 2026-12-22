import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarCenturyTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di secolo: 1999-12-31..2000-01-02
    val dates = listOf("1999-12-31", "2000-01-01", "2000-01-02")
    val build = buildFor(
        "1999-12-31" to listOf("steps", "steps", "distance_km"),
        "2000-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2000-01-02" to listOf("sleep_duration_min"),
        "2000-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarCenturyTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "secoli: ${s.rows.size}" }
    val c19 = s.rows[0]
    check(c19.period == "1900-1999" && c19.days == 1 && c19.topType == "steps" && c19.topTypeRecords == 2 && c19.totalRecords == 3) { "1900s: $c19" }
    val c20 = s.rows[1]
    check(c20.period == "2000-2099" && c20.days == 2 && c20.topType == "sleep" && c20.topTypeRecords == 3 && c20.totalRecords == 3) { "2000s solo finestra: $c20" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarCenturyTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarCenturyTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarCenturyTopTypeLogic.calendarCenturyTopTypeText(build, dates)!!
    check(text.contains("2000-2099 sleep 3/3")) { "testo: $text" }
    println("GoogleHealthRawCalendarCenturyTopTypeCheck OK: 1900-1999 steps 2/3, 2000-2099 sleep 3/3 solo finestra, vuoto dichiarato, date vuote null")
}
