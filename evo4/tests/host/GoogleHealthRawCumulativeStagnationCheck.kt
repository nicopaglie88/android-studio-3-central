import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCumulativeStagnationLogic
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
    // cumulativa: 2, 3, 3, 3 -> stagnazione piu' lunga 2, corrente 2
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps"),
    )
    val s = GoogleHealthRawCumulativeStagnationLogic.analyze(build, dates)!!
    check(s.longestStagnation == 2 && s.currentStagnation == 2 && s.fullCoverageDate == null) { "stagnazione: $s" }
    val text = GoogleHealthRawCumulativeStagnationLogic.stagnationText(build, dates)!!
    check(text.contains("piu' lunga 2") && text.contains("corrente 2")) { "testo: $text" }
    // crescita ogni giorno -> stagnazione 0
    val growing = buildFor(
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-19" to listOf("floors_climbed"),
        "2026-12-20" to listOf("spo2_percent"),
    )
    val g = GoogleHealthRawCumulativeStagnationLogic.analyze(growing, dates)!!
    check(g.longestStagnation == 0 && g.currentStagnation == 0) { "crescita: $g" }
    // completa il giorno 2, poi stagnazione attesa dichiarata
    val allCodes = listOf("steps", "distance_km", "floors_climbed", "resting_hr_bpm", "sleep_duration_min", "weight_kg", "spo2_percent", "hrv_ms")
    val full = buildFor(
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to allCodes,
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps"),
    )
    val f = GoogleHealthRawCumulativeStagnationLogic.analyze(full, dates)!!
    check(f.fullCoverageDate == "2026-12-18" && f.currentStagnation == 2) { "completa: $f" }
    val fText = GoogleHealthRawCumulativeStagnationLogic.stagnationText(full, dates)!!
    check(fText.contains("attesa")) { "testo completa: $fText" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawCumulativeStagnationLogic.analyze(emptyBuild, dates)!!
    check(e.longestStagnation == 3 && e.currentStagnation == 3) { "vuoto: $e" }
    check(GoogleHealthRawCumulativeStagnationLogic.analyze(build, listOf("2026-12-17")) == null) { "1 giorno = null" }
    check(GoogleHealthRawCumulativeStagnationLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawCumulativeStagnationCheck OK: lunga/corrente 2, crescita 0, completa dichiarata attesa, vuoto 3")
}
