import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendTopTypeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // 14 lun .. 20 dom: feriali 14-18, weekend 19 sab + 20 dom
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps"),
        "2026-12-15" to listOf("steps", "distance_km"),
        "2026-12-19" to listOf("sleep_duration_min", "sleep_duration_min", "steps"),
        "2026-12-25" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawWeekendTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "gruppi: ${s.rows.size}" }
    val wd = s.rows.first { !it.weekend }
    check(wd.days == 5 && wd.topType == "steps" && wd.topTypeRecords == 3 && wd.totalRecords == 4) { "feriali solo finestra: $wd" }
    val we = s.rows.first { it.weekend }
    check(we.days == 2 && we.topType == "sleep" && we.topTypeRecords == 2 && we.totalRecords == 3) { "weekend: $we" }
    // solo feriali: 14..18, riga weekend assente dichiarata nel testo
    val wdDates = (14..18).map { "2026-12-$it" }
    val s3 = GoogleHealthRawWeekendTopTypeLogic.analyze(build, wdDates)!!
    check(s3.rows.size == 1 && !s3.rows[0].weekend) { "solo feriali: $s3" }
    val text3 = GoogleHealthRawWeekendTopTypeLogic.weekendTopTypeText(build, wdDates)!!
    check(text3.contains("altro gruppo assente")) { "testo solo-feriali: $text3" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawWeekendTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawWeekendTopTypeLogic.analyze(build, listOf("non-data")) == null) { "date vuote = null" }
    println("GoogleHealthRawWeekendTopTypeCheck OK: feriali steps 3/4 solo finestra, weekend sleep 2/3, solo-feriali dichiarato, vuoto null top, date vuote null")
}
