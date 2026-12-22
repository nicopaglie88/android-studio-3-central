import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeStreakLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host serie per tipo grezzi (passo 260): serie piu'
 * lunga e corrente per tipo; tipo mai presente = 0 dichiarato;
 * finestra vuota = null; e' presenza, non valori.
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
    // steps presente tutti e 3 i giorni; distance solo 17 e 19 (serie max 1, corrente 1).
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("steps"),
        "2026-12-19" to listOf("steps", "distance_km"),
    )
    val streaks = GoogleHealthRawTypeStreakLogic.analyze(build, dates)!!
    val steps = streaks.first { it.dataType == "steps" }
    check(steps.longestStreak == 3 && steps.currentStreak == 3 && steps.presentDays == 3) { "steps: $steps" }
    val distance = streaks.first { it.dataType == "distance" }
    check(distance.longestStreak == 1 && distance.currentStreak == 1 && distance.presentDays == 2) { "distance: $distance" }
    val weight = streaks.first { it.dataType == "weight" }
    check(weight.longestStreak == 0 && weight.presentDays == 0) { "weight mai presente: $weight" }
    val text = GoogleHealthRawTypeStreakLogic.streakText(build, dates)!!
    check(text.contains("steps") && text.contains("3 giorni") && text.contains("weight") && text.contains("non dei valori")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyStreaks = GoogleHealthRawTypeStreakLogic.analyze(emptyBuild, dates)!!
    check(emptyStreaks.all { it.longestStreak == 0 }) { "vuoto = tutte serie 0" }
    check(GoogleHealthRawTypeStreakLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawTypeStreakCheck OK: steps 3/3, distance max 1 corrente 1, weight 0 dichiarato")
}
