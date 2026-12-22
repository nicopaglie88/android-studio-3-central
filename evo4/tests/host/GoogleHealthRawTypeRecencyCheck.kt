import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRecencyLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host recenza per tipo grezzi (passo 260): ultima data
 * presente nella finestra e distanza dalla fine finestra; tipo
 * mai presente = null dichiarati; finestra vuota = null.
 */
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
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19")
    // steps fino al 19 (distanza 0); distance solo il 17 (distanza 2).
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps"),
        "2026-12-19" to listOf("steps"),
    )
    val recencies = GoogleHealthRawTypeRecencyLogic.analyze(build, dates)!!
    val steps = recencies.first { it.dataType == "steps" }
    check(steps.lastPresentDate == "2026-12-19" && steps.daysSinceLastPresent == 0) { "steps: $steps" }
    val distance = recencies.first { it.dataType == "distance" }
    check(distance.lastPresentDate == "2026-12-17" && distance.daysSinceLastPresent == 2) { "distance: $distance" }
    val weight = recencies.first { it.dataType == "weight" }
    check(weight.lastPresentDate == null && weight.daysSinceLastPresent == null) { "weight mai presente: $weight" }
    val text = GoogleHealthRawTypeRecencyLogic.recencyText(build, dates)!!
    check(text.contains("distance") && text.contains("2026-12-17") && text.contains("weight") && text.contains("non ultima sincronizzazione")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyText = GoogleHealthRawTypeRecencyLogic.recencyText(emptyBuild, dates)!!
    check(emptyText.contains("nessun tipo presente")) { "vuoto dichiarato: $emptyText" }
    check(GoogleHealthRawTypeRecencyLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawTypeRecencyCheck OK: steps distanza 0, distance distanza 2, weight mai presente")
}
