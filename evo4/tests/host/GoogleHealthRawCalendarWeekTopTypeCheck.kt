import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarWeekTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // 2026-12-13 dom (W50), 14 lun e 20 dom (W51), 21 lun (W52)
    val dates = listOf("2026-12-13", "2026-12-14", "2026-12-20", "2026-12-21")
    val build = buildFor(
        "2026-12-13" to listOf("steps", "steps"),
        "2026-12-14" to listOf("steps"),
        "2026-12-20" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-12-21" to listOf("weight_kg"),
        "2026-12-28" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarWeekTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 3) { "settimane: ${s.rows.size}" }
    val w50 = s.rows[0]
    check(w50.week == "2026-W50" && w50.days == 1 && w50.topType == "steps" && w50.topTypeRecords == 2 && w50.totalRecords == 2) { "W50: $w50" }
    val w51 = s.rows[1]
    check(w51.week == "2026-W51" && w51.days == 2 && w51.topType == "sleep" && w51.topTypeRecords == 2 && w51.totalRecords == 3) { "W51: $w51" }
    val w52 = s.rows[2]
    check(w52.week == "2026-W52" && w52.days == 1 && w52.topType == "weight" && w52.topTypeRecords == 1 && w52.totalRecords == 1) { "W52 solo finestra: $w52" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarWeekTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarWeekTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarWeekTopTypeLogic.calendarWeekTopTypeText(build, dates)!!
    check(text.contains("2026-W51 sleep 2/3")) { "testo: $text" }
    println("GoogleHealthRawCalendarWeekTopTypeCheck OK: W50 steps 2/2, W51 sleep 2/3 aggregata lun-dom, W52 weight 1/1 solo finestra, vuoto dichiarato, date vuote null")
}
