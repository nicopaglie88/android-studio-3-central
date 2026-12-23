import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarBlockTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    val dates = listOf("2024-12-30", "2024-12-31", "2025-01-01", "2025-01-02")
    val build = buildFor(
        "2024-12-30" to listOf("steps", "steps"),
        "2024-12-31" to listOf("steps", "distance_km"),
        "2025-01-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2025-01-05" to listOf("weight_kg", "weight_kg"),
    )
    val s5 = GoogleHealthRawCalendarBlockTopTypeLogic.analyze(build, dates, 5)!!
    check(s5.blockYears == 5 && s5.rows.size == 2) { "blocchi 5: $s5" }
    check(s5.rows[0].period == "2020-2024" && s5.rows[0].days == 2 && s5.rows[0].topType == "steps" && s5.rows[0].topTypeRecords == 3 && s5.rows[0].totalRecords == 4) { "2020-24: ${s5.rows[0]}" }
    check(s5.rows[1].period == "2025-2029" && s5.rows[1].topType == "sleep" && s5.rows[1].topTypeRecords == 2 && s5.rows[1].totalRecords == 2) { "2025-29 solo finestra: ${s5.rows[1]}" }
    val s1 = GoogleHealthRawCalendarBlockTopTypeLogic.analyze(build, dates, 1)!!
    check(s1.rows.map { it.period } == listOf("2024-2024", "2025-2025")) { "blocchi 1: ${s1.rows}" }
    check(s1.rows[0].topType == "steps" && s1.rows[0].topTypeRecords == 3) { "2024: ${s1.rows[0]}" }
    val s108 = GoogleHealthRawCalendarBlockTopTypeLogic.analyze(build, dates, 108)!!
    check(s108.rows.size == 1 && s108.rows[0].period == "1944-2051" && s108.rows[0].totalRecords == 6) { "blocco 108: ${s108.rows}" }
    check(GoogleHealthRawCalendarBlockTopTypeLogic.analyze(build, dates, 0) == null) { "blockYears 0 = null" }
    check(GoogleHealthRawCalendarBlockTopTypeLogic.analyze(build, emptyList(), 5) == null) { "date vuote = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val se = GoogleHealthRawCalendarBlockTopTypeLogic.analyze(emptyBuild, dates, 5)!!
    check(se.rows.all { it.topType == null }) { "vuoto dichiarato: $se" }
    val text = GoogleHealthRawCalendarBlockTopTypeLogic.calendarBlockTopTypeText(build, dates, 5)!!
    check(text.contains("blocco di calendario di 5 anni") && text.contains("2020-2024 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawCalendarBlockTopTypeCheck OK: generica 5 anni = vecchia per-5 (2020-2024 steps 3/4, 2025-2029 sleep 2/2), 1 anno ok, 108 anni un blocco 1944-2051, 0=null, vuoto dichiarato")
}
