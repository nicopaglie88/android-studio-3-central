import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeGapLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host vuoti per tipo grezzi (passo 261): vuoto piu'
 * lungo e corrente per tipo; mai presente = finestra intera;
 * sempre presente = 0; finestra vuota = null.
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
    val dates = listOf("2026-12-17", "2026-12-18", "2026-12-19", "2026-12-20")
    // steps sempre presente; distance presente solo il 17 (vuoto corrente 3).
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps"),
    )
    val gaps = GoogleHealthRawTypeGapLogic.analyze(build, dates)!!
    val steps = gaps.first { it.dataType == "steps" }
    check(steps.longestGap == 0 && steps.currentGap == 0 && steps.absentDays == 0) { "steps: $steps" }
    val distance = gaps.first { it.dataType == "distance" }
    check(distance.longestGap == 3 && distance.currentGap == 3 && distance.absentDays == 3) { "distance: $distance" }
    val weight = gaps.first { it.dataType == "weight" }
    check(weight.longestGap == 4 && weight.currentGap == 4 && weight.absentDays == 4) { "weight mai presente: $weight" }
    val text = GoogleHealthRawTypeGapLogic.gapText(build, dates)!!
    check(text.contains("floors") && text.contains("4 giorni") && text.contains("sempre presenti: steps") && text.contains("non dati persi")) { "testo (parita' vuoto 4: primo in ordine di piano): $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyText = GoogleHealthRawTypeGapLogic.gapText(emptyBuild, dates)!!
    check(emptyText.contains("4 giorni")) { "vuoto totale dichiarato: $emptyText" }
    check(GoogleHealthRawTypeGapLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawTypeGapCheck OK: steps vuoto 0, distance vuoto 3, weight vuoto intera finestra 4")
}
