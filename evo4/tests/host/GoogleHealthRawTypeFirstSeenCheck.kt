import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeFirstSeenLogic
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
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19")
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps", "weight_kg"),
        "2026-12-19" to listOf("steps"),
    )
    val seen = GoogleHealthRawTypeFirstSeenLogic.analyze(build, dates)!!
    val steps = seen.first { it.dataType == "steps" }
    check(steps.firstDate == "2026-12-17" && steps.daysFromWindowStart == 0) { "steps: $steps" }
    val weight = seen.first { it.dataType == "weight" }
    check(weight.firstDate == "2026-12-18" && weight.daysFromWindowStart == 1) { "weight: $weight" }
    val floors = seen.first { it.dataType == "floors" }
    check(floors.firstDate == null && floors.daysFromWindowStart == null) { "floors mai: $floors" }
    val text = GoogleHealthRawTypeFirstSeenLogic.firstSeenText(build, dates)!!
    check(text.contains("weight") && text.contains("2026-12-18") && text.contains("mai comparsi")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyText = GoogleHealthRawTypeFirstSeenLogic.firstSeenText(emptyBuild, dates)!!
    check(emptyText.contains("nessun tipo presente")) { "vuoto: $emptyText" }
    check(GoogleHealthRawTypeFirstSeenLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawTypeFirstSeenCheck OK: steps giorno 0, weight giorno 1, floors mai comparso")
}
