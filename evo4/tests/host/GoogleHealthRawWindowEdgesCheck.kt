import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWindowEdgesLogic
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
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20")
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps", "floors_climbed"),
    )
    val e = GoogleHealthRawWindowEdgesLogic.analyze(build, dates)!!
    check(e.atBothEdges == listOf("steps")) { "entrambi: $e" }
    check(e.onlyAtStart == listOf("distance")) { "solo inizio: $e" }
    check(e.onlyAtEnd == listOf("floors")) { "solo fine: $e" }
    check(e.atNoEdge.size == 5 && "weight" in e.atNoEdge) { "nessun bordo: $e" }
    val text = GoogleHealthRawWindowEdgesLogic.edgesText(build, dates)!!
    check(text.contains("a entrambi i bordi 1") && text.contains("solo alla fine 1")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val eb = GoogleHealthRawWindowEdgesLogic.analyze(emptyBuild, dates)!!
    check(eb.atNoEdge.size == 8 && eb.atBothEdges.isEmpty()) { "vuoto: $eb" }
    check(GoogleHealthRawWindowEdgesLogic.analyze(build, listOf("2026-12-17")) == null) { "1 giorno = null" }
    check(GoogleHealthRawWindowEdgesLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawWindowEdgesCheck OK: entrambi steps, solo inizio distance, solo fine floors, vuoto 8 a nessun bordo")
}
