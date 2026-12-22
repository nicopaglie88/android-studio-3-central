import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordVolumeLogic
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
    val dates = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17")
    val build = buildFor(
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps"),
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-25" to listOf("steps", "steps", "steps"), // fuori finestra: non conteggiato
    )
    val s = GoogleHealthRawRecordVolumeLogic.analyze(build, dates)!!
    check(s.totalRecords == 5 && s.days == 4) { "totale solo finestra: $s" }
    check(s.daysWithRecords == 3 && s.emptyDays == 1) { "giorni con/senza: $s" }
    check(s.averagePerDay == 1.25) { "media: $s" }
    check(s.maxCount == 2 && s.maxDate == "2026-12-17") { "max a parita' vince il piu' recente: $s" }
    val text = GoogleHealthRawRecordVolumeLogic.volumeText(build, dates)!!
    check(text.contains("5 record in 4 giorni (media 1,3 a giorno)")) { "testo: $text" }
    check(text.contains("giorni senza record 1")) { "testo vuoto: $text" }
    check(GoogleHealthRawRecordVolumeLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawRecordVolumeLogic.analyze(emptyBuild, dates)!!
    check(e.totalRecords == 0 && e.emptyDays == 4 && e.maxCount == 0) { "vuoto: $e" }
    println("GoogleHealthRawRecordVolumeCheck OK: totale 5 solo finestra, media 1,3, max 2 il 17 a parita', vuoto dichiarato")
}
