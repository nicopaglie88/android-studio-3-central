import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfWindowSplitLogic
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
    val dates = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17")
    val build = buildFor(
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps"),
        "2026-12-17" to listOf("steps", "distance_km", "floors_climbed"),
    )
    val s = GoogleHealthRawHalfWindowSplitLogic.analyze(build, dates)!!
    check(s.firstDays == 2 && s.secondDays == 2) { "meta': $s" }
    check(s.firstAverageTypes == 1.5 && s.secondAverageTypes == 1.5) { "medie: $s" }
    check(s.averageDelta == 0.0) { "delta: $s" }
    check(s.firstEmptyDays == 0 && s.secondEmptyDays == 1) { "vuoti: $s" }
    check(s.firstCompleteDays == 0 && s.secondCompleteDays == 0) { "completi: $s" }
    val text = GoogleHealthRawHalfWindowSplitLogic.splitText(build, dates)!!
    check(text.contains("prima meta' (2 giorni) media 1,5 tipi a giorno")) { "testo: $text" }
    check(text.contains("differenza medie +0,0")) { "testo delta: $text" }
    // Finestra dispari: prima meta' arrotondata per difetto (2 su 5).
    val dates5 = dates + "2026-12-18"
    val build5 = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km", "floors_climbed", "weight_kg"),
    )
    val s5 = GoogleHealthRawHalfWindowSplitLogic.analyze(build5, dates5)!!
    check(s5.firstDays == 2 && s5.secondDays == 3) { "dispari: $s5" }
    check(GoogleHealthRawHalfWindowSplitLogic.analyze(build, listOf("2026-12-14")) == null) { "1 giorno = null" }
    check(GoogleHealthRawHalfWindowSplitLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawHalfWindowSplitLogic.analyze(emptyBuild, dates)!!
    check(e.firstEmptyDays == 2 && e.secondEmptyDays == 2 && e.firstAverageTypes == 0.0) { "vuoto: $e" }
    println("GoogleHealthRawHalfWindowSplitCheck OK: medie 1,5/1,5 delta +0,0, dispari 2/3, vuoto dichiarato")
}
