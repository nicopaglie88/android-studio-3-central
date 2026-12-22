import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRowDensityLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(rows: Map<String, Int>, vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) ->
            codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") }
        }
        return GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()),
            daysAssembled = dayCodes.size, rawRowsUsed = rows.values.sum(),
            duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(),
            rowsByDataType = rows,
        )
    }
    val dates = listOf("2026-12-14", "2026-12-15", "2026-12-16")
    // steps presente 3 giorni con 300 righe -> 100,0/giorno; weight presente 1 giorno con 10 righe -> 10,0/giorno
    val build = buildFor(
        mapOf("steps" to 300, "weight" to 10, "floors" to 999),
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps"),
    )
    val s = GoogleHealthRawTypeRowDensityLogic.analyze(build, dates)!!
    check(s.topType == "steps" && s.topDensity == 100.0) { "top: $s" }
    check(s.lowType == "weight" && s.lowDensity == 10.0) { "low (floors mai presente escluso): $s" }
    check(s.presentTypes == 2 && s.absentTypes == 6) { "presenti/assenti: $s" }
    val text = GoogleHealthRawTypeRowDensityLogic.densityText(build, dates)!!
    check(text.contains("steps con 100,0 righe/giorno")) { "testo: $text" }
    check(GoogleHealthRawTypeRowDensityLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawTypeRowDensityLogic.analyze(emptyBuild, dates)!!
    check(e.topType == null && e.presentTypes == 0 && e.absentTypes == 8) { "vuoto: $e" }
    check(GoogleHealthRawTypeRowDensityLogic.densityText(emptyBuild, dates)!!.contains("nessun tipo presente")) { "testo vuoto" }
    println("GoogleHealthRawTypeRowDensityCheck OK: steps 100,0/giorno top, weight 10,0 low, assenti esclusi, vuoto dichiarato")
}
