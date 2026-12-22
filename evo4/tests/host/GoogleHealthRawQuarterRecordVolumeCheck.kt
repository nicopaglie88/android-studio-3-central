import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawQuarterRecordVolumeLogic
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
    // 8 giorni -> quarti 2/2/2/2.
    val dates = (14..21).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps", "distance_km"),
        "2026-12-16" to listOf("steps", "weight_kg", "sleep_duration_min", "floors_climbed"),
        "2026-12-17" to listOf("steps"),
        "2026-12-20" to listOf("steps", "distance_km"),
        "2026-12-21" to listOf("steps"),
        "2026-12-25" to listOf("steps", "steps", "steps"),
    )
    val s = GoogleHealthRawQuarterRecordVolumeLogic.analyze(build, dates)!!
    check(s.quarters.map { it.days } == listOf(2, 2, 2, 2)) { "giorni quarti: $s" }
    check(s.quarters.map { it.records } == listOf(3, 5, 0, 3)) { "record quarti: $s" }
    check(s.totalRecords == 11) { "totale solo finestra: $s" }
    check(s.topQuarterIndex == 2 && s.topAveragePerDay == 2.5) { "top Q2: $s" }
    val text = GoogleHealthRawQuarterRecordVolumeLogic.quarterVolumeText(build, dates)!!
    check(text.contains("media piu' alta Q2 (2,5 record a giorno")) { "testo: $text" }
    // 7 giorni -> resto ai primi quarti: 2/2/2/1.
    val dates7 = (14..20).map { "2026-12-$it" }
    val s7 = GoogleHealthRawQuarterRecordVolumeLogic.analyze(build, dates7)!!
    check(s7.quarters.map { it.days } == listOf(2, 2, 2, 1)) { "resto: $s7" }
    // Finestra vuota di record: totale 0, top = primo quarto a 0.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawQuarterRecordVolumeLogic.analyze(emptyBuild, dates)!!
    check(s2.totalRecords == 0 && s2.topQuarterIndex == 1 && s2.topAveragePerDay == 0.0) { "vuoto: $s2" }
    // Meno di 4 giorni: quarti non esistono.
    check(GoogleHealthRawQuarterRecordVolumeLogic.analyze(build, dates.take(3)) == null) { "3 giorni = null" }
    println("GoogleHealthRawQuarterRecordVolumeCheck OK: quarti 2/2/2/2 record 3/5/0/3 top Q2 media 2,5, resto 2/2/2/1, fuori finestra escluso, vuoto top Q1 a 0, <4 giorni null")
}
