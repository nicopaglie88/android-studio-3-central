import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayTopTypeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // 14 lun, 21 lun (stesso weekday, aggregati); 18 ven, 20 dom
    val dates = (14..21).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps"),
        "2026-12-21" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("sleep_duration_min", "sleep_duration_min", "steps"),
        "2026-12-25" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawWeekdayTopTypeLogic.analyze(build, dates)!!
    val mon = s.rows.first { it.weekdayName == "lunedi'" }
    check(mon.days == 2 && mon.topType == "steps" && mon.topTypeRecords == 3 && mon.totalRecords == 4) { "lun aggregato: $mon" }
    val fri = s.rows.first { it.weekdayName == "venerdi'" }
    check(fri.topType == "sleep" && fri.topTypeRecords == 2 && fri.totalRecords == 3) { "ven: $fri" }
    val sun = s.rows.first { it.weekdayName == "domenica" }
    check(sun.topType == null && sun.totalRecords == 0) { "dom vuota dichiarata: $sun" }
    check(s.rows.size == 7) { "righe solo weekdays in finestra: ${s.rows.size}" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawWeekdayTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawWeekdayTopTypeLogic.analyze(build, listOf("non-data")) == null) { "date vuote = null" }
    val text = GoogleHealthRawWeekdayTopTypeLogic.weekdayTopTypeText(build, dates)!!
    check(text.contains("domenica nessun record")) { "testo: $text" }
    println("GoogleHealthRawWeekdayTopTypeCheck OK: lun steps 3/4 aggregato 2 giorni, ven sleep 2/3, dom vuota dichiarata, vuoto null top, date vuote null")
}
