import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCountStabilityLogic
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
        )
    }
    val dates = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19")
    // conteggi: 2,2,2, 1, 3,3 -> piu' lunga 3 a conteggio 2 (fine 16), corrente 2 a conteggio 3
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps", "weight_kg"),
        "2026-12-16" to listOf("steps", "distance_km"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km", "weight_kg"),
        "2026-12-19" to listOf("steps", "floors_climbed", "weight_kg"),
    )
    val s = GoogleHealthRawCountStabilityLogic.analyze(build, dates)!!
    check(s.longestRun == 3 && s.longestRunCount == 2 && s.longestRunEndDate == "2026-12-16") { "piu' lunga: $s" }
    check(s.currentRun == 2 && s.currentRunCount == 3) { "corrente: $s" }
    val text = GoogleHealthRawCountStabilityLogic.stabilityText(build, dates)!!
    check(text.contains("serie piu' lunga a conteggio costante 3 giorni a 2/8")) { "testo: $text" }
    // Parita' di lunghezza: vince la serie piu' recente
    val tieDates = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17")
    val tieBuild = buildFor(
        "2026-12-14" to listOf("steps"), "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "distance_km"), "2026-12-17" to listOf("steps", "weight_kg"),
    )
    val t = GoogleHealthRawCountStabilityLogic.analyze(tieBuild, tieDates)!!
    check(t.longestRun == 2 && t.longestRunCount == 2 && t.longestRunEndDate == "2026-12-17") { "parita' recente: $t" }
    check(GoogleHealthRawCountStabilityLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawCountStabilityLogic.analyze(emptyBuild, dates)!!
    check(e.longestRun == 6 && e.longestRunCount == 0 && e.currentRun == 6) { "vuoto costante 0: $e" }
    println("GoogleHealthRawCountStabilityCheck OK: lunga 3 a 2 fino al 16, corrente 2 a 3, parita' recente, vuoto costante")
}
