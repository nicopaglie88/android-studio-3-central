import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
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
    // 8 giorni -> meta' 4/4: prima 1+2+4+1=8 media 2,0; seconda 0+0+2+1=3 media 0,75 -> fmt 0,8; delta -1,25 -> -1,3 (Locale ITALY %.1f).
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
    val s = GoogleHealthRawHalfRecordVolumeLogic.analyze(build, dates)!!
    check(s.first.days == 4 && s.second.days == 4) { "giorni meta': $s" }
    check(s.first.records == 8 && s.second.records == 3) { "record meta': $s" }
    check(s.totalRecords == 11) { "totale solo finestra: $s" }
    check(s.first.averagePerDay == 2.0 && s.second.averagePerDay == 0.75) { "medie: $s" }
    check(s.averageDelta == -1.25) { "delta: $s" }
    val text = GoogleHealthRawHalfRecordVolumeLogic.halfRecordVolumeText(build, dates)!!
    check(text.contains("differenza medie -1,3 record a giorno")) { "testo: $text" }
    // 7 giorni -> prima meta' per difetto 3, seconda 4.
    val dates7 = (14..20).map { "2026-12-$it" }
    val s7 = GoogleHealthRawHalfRecordVolumeLogic.analyze(build, dates7)!!
    check(s7.first.days == 3 && s7.second.days == 4) { "dispari: $s7" }
    // Finestra vuota di record: medie 0 dichiarate.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawHalfRecordVolumeLogic.analyze(emptyBuild, dates)!!
    check(s2.totalRecords == 0 && s2.averageDelta == 0.0) { "vuoto: $s2" }
    // Meno di 2 giorni: meta' non esistono.
    check(GoogleHealthRawHalfRecordVolumeLogic.analyze(build, dates.take(1)) == null) { "1 giorno = null" }
    println("GoogleHealthRawHalfRecordVolumeCheck OK: meta' 8/3 medie 2,0/0,8 delta -1,3, dispari 3/4, fuori finestra escluso, vuoto 0 dichiarato, <2 giorni null")
}
