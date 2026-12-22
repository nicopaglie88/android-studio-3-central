import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarMillenniumTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di millennio: 1999-12-31..2000-01-02
    val dates = listOf("1999-12-31", "2000-01-01", "2000-01-02")
    val build = buildFor(
        "1999-12-31" to listOf("steps", "steps", "distance_km"),
        "2000-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2000-01-02" to listOf("sleep_duration_min"),
        "2000-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarMillenniumTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "millenni: ${s.rows.size}" }
    val m1 = s.rows[0]
    check(m1.period == "1000-1999" && m1.days == 1 && m1.topType == "steps" && m1.topTypeRecords == 2 && m1.totalRecords == 3) { "1000s: $m1" }
    val m2 = s.rows[1]
    check(m2.period == "2000-2999" && m2.days == 2 && m2.topType == "sleep" && m2.topTypeRecords == 3 && m2.totalRecords == 3) { "2000s solo finestra: $m2" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarMillenniumTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarMillenniumTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarMillenniumTopTypeLogic.calendarMillenniumTopTypeText(build, dates)!!
    check(text.contains("2000-2999 sleep 3/3")) { "testo: $text" }
    println("GoogleHealthRawCalendarMillenniumTopTypeCheck OK: 1000-1999 steps 2/3, 2000-2999 sleep 3/3 solo finestra, vuoto dichiarato, date vuote null")
}
