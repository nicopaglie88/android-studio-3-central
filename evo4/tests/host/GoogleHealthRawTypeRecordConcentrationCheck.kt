import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRecordConcentrationLogic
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
    val dates = (14..17).map { "2026-12-$it" }
    // steps: 4 record, max 3 il 15 -> 75,0%. weight: 2 record in giorni diversi -> 50,0%. distance: 1 -> 100,0% top.
    val build = buildFor(
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps", "steps", "steps"),
        "2026-12-16" to listOf("weight_kg", "distance_km"),
        "2026-12-25" to listOf("steps", "steps"),
    )
    val s = GoogleHealthRawTypeRecordConcentrationLogic.analyze(build, dates)!!
    check(s.mostConcentratedType == "distance" && s.mostConcentrationPercent == 100.0) { "top distance 100%: $s" }
    val steps = s.byType.first { it.type == "steps" }
    check(steps.totalRecords == 4 && steps.topDayRecords == 3 && steps.topDayDate == "2026-12-15" && steps.concentrationPercent == 75.0) { "steps: $steps" }
    check(s.typesWithoutRecords == 5) { "senza record (floors, resting, sleep, spo2, hrv): $s" }
    val text = GoogleHealthRawTypeRecordConcentrationLogic.concentrationText(build, dates)!!
    check(text.contains("piu' concentrato distance 100,0% dei suoi 1 record")) { "testo: $text" }
    // Parita' 100% tra steps (1 record) e distance (1 record): vince steps, primo in ordine di piano.
    val tieBuild = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("distance_km"),
    )
    val st = GoogleHealthRawTypeRecordConcentrationLogic.analyze(tieBuild, dates)!!
    check(st.mostConcentratedType == "steps") { "parita' -> piano: $st" }
    // Vuoto: nessun tipo top dichiarato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawTypeRecordConcentrationLogic.analyze(emptyBuild, dates)!!
    check(s2.mostConcentratedType == null && s2.typesWithoutRecords == 8) { "vuoto: $s2" }
    val text2 = GoogleHealthRawTypeRecordConcentrationLogic.concentrationText(emptyBuild, dates)!!
    check(text2.contains("nessun tipo con record in finestra")) { "testo vuoto: $text2" }
    // Nessuna data valida: null.
    check(GoogleHealthRawTypeRecordConcentrationLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawTypeRecordConcentrationCheck OK: top distance 100,0%, steps 75,0% max 3 il 15, senza record 5, parita' -> ordine piano, vuoto dichiarato, date vuote null")
}
