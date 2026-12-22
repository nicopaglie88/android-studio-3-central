import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendTypeCrossLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) ->
            codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") }
        }
        return GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()),
            daysAssembled = dayCodes.size, rawRowsUsed = records.size,
            duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(),
            rowsByDataType = emptyMap(),
        )
    }
    // 2026-12-14 lun .. 2026-12-20 dom
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps"),
        "2026-12-19" to listOf("steps", "sleep_duration_min"),
        "2026-12-20" to listOf("sleep_duration_min"),
    )
    val s = GoogleHealthRawWeekendTypeCrossLogic.analyze(build, dates)!!
    check(s.weekdayDays == 5 && s.weekendDays == 2) { "giorni gruppi: $s" }
    check(s.weekdayTopType == "steps" && s.weekdayTopDays == 5) { "top feriali: $s" }
    check(s.weekendTopType == "sleep" && s.weekendTopDays == 2) { "top weekend: $s" }
    val text = GoogleHealthRawWeekendTypeCrossLogic.crossText(build, dates)!!
    check(text.contains("weekend (2 giorni) sleep presente in 2")) { "testo: $text" }
    // Solo feriali: gruppo weekend assente dichiarato, nessun tipo inventato
    val wdDates = (14..18).map { "2026-12-$it" }
    val wd = GoogleHealthRawWeekendTypeCrossLogic.analyze(build, wdDates)!!
    check(wd.weekendDays == 0 && wd.weekendTopType == null && wd.weekendTopDays == 0) { "solo feriali: $wd" }
    check(GoogleHealthRawWeekendTypeCrossLogic.crossText(build, wdDates)!!.contains("nessun giorno di weekend")) { "testo solo feriali" }
    check(GoogleHealthRawWeekendTypeCrossLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawWeekendTypeCrossLogic.analyze(emptyBuild, dates)!!
    check(e.weekdayTopType == null && e.weekendTopType == null) { "vuoto: $e" }
    println("GoogleHealthRawWeekendTypeCrossCheck OK: feriali steps 5/5, weekend sleep 2/2, solo-feriali dichiarato, vuoto dichiarato")
}
