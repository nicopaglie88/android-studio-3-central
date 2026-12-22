import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCompleteStreakLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host serie giorni completi grezzi (passo 259): serie piu'
 * lunga e serie corrente dai giorni con tutti gli 8 tipi presenti;
 * nessun giorno completo = 0 dichiarate; finestra vuota = null.
 */
fun main() {
    val allCodes = listOf(
        "steps", "distance_km", "floors_climbed", "resting_hr_bpm",
        "sleep_duration_min", "weight_kg", "spo2_percent", "hrv_ms",
    )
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
    val dates = listOf("2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19")
    // Completi: 15,16 (serie 2), 17 parziale, 18,19 completi (serie corrente 2, piu' lunga 2 fino al 19).
    val build = buildFor(
        "2026-12-15" to allCodes,
        "2026-12-16" to allCodes,
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to allCodes,
        "2026-12-19" to allCodes,
    )
    val streak = GoogleHealthRawCompleteStreakLogic.analyze(build, dates)!!
    check(streak.longestStreak == 2 && streak.longestStreakEndDate == "2026-12-19") { "piu' lunga: $streak" }
    check(streak.currentStreak == 2 && streak.totalDays == 5) { "corrente: $streak" }
    val text = GoogleHealthRawCompleteStreakLogic.streakText(build, dates)!!
    check(text.contains("serie corrente 2") && text.contains("non dei valori")) { "testo: $text" }
    // Nessun giorno completo: 0 dichiarate.
    val noneBuild = buildFor("2026-12-15" to listOf("steps"), "2026-12-16" to listOf("steps"))
    val none = GoogleHealthRawCompleteStreakLogic.analyze(noneBuild, listOf("2026-12-15", "2026-12-16"))!!
    check(none.longestStreak == 0 && none.currentStreak == 0 && none.longestStreakEndDate == null) { "nessuna serie: $none" }
    check(GoogleHealthRawCompleteStreakLogic.streakText(noneBuild, listOf("2026-12-15", "2026-12-16"))!!.contains("nessun giorno completo")) { "testo zero" }
    check(GoogleHealthRawCompleteStreakLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawCompleteStreakCheck OK: piu' lunga 2 (fino al 19), corrente 2, zero dichiarate, vuota null")
}
