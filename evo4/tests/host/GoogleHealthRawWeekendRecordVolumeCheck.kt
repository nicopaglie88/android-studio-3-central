import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendRecordVolumeLogic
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
    // 2026-12-14 lun .. 2026-12-20 dom.
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps"),
        "2026-12-19" to listOf("steps", "distance_km", "floors_climbed", "codice_ignoto"),
        "2026-12-20" to listOf("steps"),
        "2026-12-25" to listOf("steps", "steps"),
    )
    val s = GoogleHealthRawWeekendRecordVolumeLogic.analyze(build, dates)!!
    check(s.weekdayDays == 5 && s.weekendDays == 2) { "giorni gruppo: $s" }
    check(s.weekdayRecords == 3 && s.weekendRecords == 4) { "record gruppo (fuori finestra e codici ignoti esclusi): $s" }
    check(s.weekdayAveragePerDay == 0.6 && s.weekendAveragePerDay == 2.0) { "medie: $s" }
    check(kotlin.math.abs(s.weekendSharePercent - 400.0 / 7) < 0.001) { "quota weekend: $s" }
    val text = GoogleHealthRawWeekendRecordVolumeLogic.weekendVolumeText(build, dates)!!
    check(text.contains("weekend 4 record su 2 giorni (media 2,0 a giorno, 57,1% del totale finestra)")) { "testo: $text" }
    // Finestra di soli feriali: gruppo weekend assente = null.
    val weekdayOnly = (14..18).map { "2026-12-$it" }
    check(GoogleHealthRawWeekendRecordVolumeLogic.analyze(build, weekdayOnly) == null) { "solo feriali = null" }
    check(GoogleHealthRawWeekendRecordVolumeLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    // Vuoto dichiarato: gruppi presenti, zero record, quota 0.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawWeekendRecordVolumeLogic.analyze(emptyBuild, dates)!!
    check(e.weekdayRecords == 0 && e.weekendRecords == 0 && e.weekendSharePercent == 0.0) { "vuoto: $e" }
    println("GoogleHealthRawWeekendRecordVolumeCheck OK: feriali 3/5 media 0,6, weekend 4/2 media 2,0 quota 57,1%, solo-feriali null, vuoto dichiarato")
}
