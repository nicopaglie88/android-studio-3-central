import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarQuarterTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di trimestre: 2026-09-29..2026-10-02
    val dates = listOf("2026-09-29", "2026-09-30", "2026-10-01", "2026-10-02")
    val build = buildFor(
        "2026-09-29" to listOf("steps", "steps", "steps"),
        "2026-09-30" to listOf("distance_km"),
        "2026-10-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-10-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawCalendarQuarterTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "trimestri: ${s.rows.size}" }
    val q3 = s.rows[0]
    check(q3.quarter == "2026-Q3" && q3.days == 2 && q3.topType == "steps" && q3.topTypeRecords == 3 && q3.totalRecords == 4) { "Q3: $q3" }
    val q4 = s.rows[1]
    check(q4.quarter == "2026-Q4" && q4.days == 2 && q4.topType == "sleep" && q4.topTypeRecords == 2 && q4.totalRecords == 2) { "Q4 solo finestra: $q4" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawCalendarQuarterTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawCalendarQuarterTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawCalendarQuarterTopTypeLogic.calendarQuarterTopTypeText(build, dates)!!
    check(text.contains("2026-Q3 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawCalendarQuarterTopTypeCheck OK: Q3 steps 3/4, Q4 sleep 2/2 solo finestra, vuoto dichiarato, date vuote null")
}
