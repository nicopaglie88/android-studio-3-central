import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayRecordVolumeLogic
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
    // 2026-12-14 e' lunedi', 2026-12-20 domenica.
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "weight_kg", "sleep_duration_min"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-20" to listOf("steps", "distance_km"),
    )
    val s = GoogleHealthRawWeekdayRecordVolumeLogic.analyze(build, dates)!!
    check(s.rows.size == 7) { "righe settimana: $s" }
    check(s.totalRecords == 9) { "totale: $s" }
    val wed = s.rows.first { it.weekdayName == "mercoledi'" }
    check(wed.records == 3 && wed.days == 1 && wed.averagePerDay == 3.0) { "mercoledi': $s" }
    val sat = s.rows.first { it.weekdayName == "sabato" }
    check(sat.records == 0 && sat.days == 1 && sat.averagePerDay == 0.0) { "sabato: $s" }
    check(s.topWeekdayName == "mercoledi'" && s.topAveragePerDay == 3.0) { "top: $s" }
    val text = GoogleHealthRawWeekdayRecordVolumeLogic.weekdayVolumeText(build, dates)!!
    check(text.contains("media piu' alta mercoledi' (3,0 record a giorno")) { "testo: $text" }
    // Finestra vuota di record: tutti i giorni presenti con 0, top = primo lun->dom.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawWeekdayRecordVolumeLogic.analyze(emptyBuild, dates)!!
    check(s2.totalRecords == 0 && s2.topWeekdayName == "lunedi'") { "vuoto: $s2" }
    check(GoogleHealthRawWeekdayRecordVolumeLogic.analyze(emptyBuild, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawWeekdayRecordVolumeCheck OK: mercoledi' 3/1 media 3,0 top, totale 9, sabato 0 dichiarato, vuoto top lunedi' a 0, date vuote null")
}
