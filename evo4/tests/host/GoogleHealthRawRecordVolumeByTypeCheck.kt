import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordVolumeByTypeLogic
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
    val s = GoogleHealthRawRecordVolumeByTypeLogic.analyze(build, dates)!!
    check(s.totalRecords == 5) { "totale solo finestra: $s" }
    check(s.topType == "steps" && s.topCount == 3) { "top: $s" }
    check(s.topSharePercent == 60.0) { "quota: $s" }
    check(s.typesWithoutRecords == 5) { "senza record: $s" }
    check(s.countsByType["weight"] == 1 && s.countsByType["distance"] == 1) { "conteggi: $s" }
    val text = GoogleHealthRawRecordVolumeByTypeLogic.volumeByTypeText(build, dates)!!
    check(text.contains("steps con piu' record (3 su 5, 60,0%)")) { "testo: $text" }
    check(text.contains("tipi del piano senza record 5")) { "testo senza: $text" }
    // Parita': vince il primo tipo in ordine di piano (steps prima di distance).
    val tie = buildFor("2026-12-14" to listOf("distance_km", "steps"))
    val t = GoogleHealthRawRecordVolumeByTypeLogic.analyze(tie, dates)!!
    check(t.topType == "steps" && t.topCount == 1) { "parita' ordine piano: $t" }
    check(GoogleHealthRawRecordVolumeByTypeLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawRecordVolumeByTypeLogic.analyze(emptyBuild, dates)!!
    check(e.totalRecords == 0 && e.topType == null && e.typesWithoutRecords == 8) { "vuoto: $e" }
    val emptyText = GoogleHealthRawRecordVolumeByTypeLogic.volumeByTypeText(emptyBuild, dates)!!
    check(emptyText.contains("nessun record in finestra")) { "testo vuoto: $emptyText" }
    println("GoogleHealthRawRecordVolumeByTypeCheck OK: top steps 3/5=60,0%, senza record 5, parita' piano, vuoto dichiarato")
}
