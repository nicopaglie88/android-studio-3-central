import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayToDayChangeLogic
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
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20")
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps", "weight_kg"),
        "2026-12-19" to emptyList(),
        "2026-12-20" to listOf("steps", "distance_km", "weight_kg"),
    )
    val c = GoogleHealthRawDayToDayChangeLogic.analyze(build, dates)!!
    check(c.transitions == 2 && c.stablePairs == 1) { "transizioni: $c" }
    check(c.maxJump == 3 && c.maxJumpDate == "2026-12-20") { "salto: $c" }
    check(c.netChange == 1 && c.totalDays == 4) { "netta: $c" }
    val text = GoogleHealthRawDayToDayChangeLogic.changeText(build, dates)!!
    check(text.contains("transizioni 2") && text.contains("salto massimo 3 tipi il 2026-12-20") && text.contains("+1")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawDayToDayChangeLogic.analyze(emptyBuild, dates)!!
    check(e.transitions == 0 && e.stablePairs == 3 && e.maxJump == 0 && e.maxJumpDate == null && e.netChange == 0) { "vuoto: $e" }
    check(GoogleHealthRawDayToDayChangeLogic.analyze(build, listOf("2026-12-17")) == null) { "1 giorno = null" }
    println("GoogleHealthRawDayToDayChangeCheck OK: transizioni 2/stabili 1, salto 3 il 20, netta +1, vuoto stabile")
}
