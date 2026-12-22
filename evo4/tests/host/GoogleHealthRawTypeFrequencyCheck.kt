import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeFrequencyLogic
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
    val dates = listOf(
        "2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17",
        "2026-12-18", "2026-12-19", "2026-12-20",
    )
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "distance_km", "weight_kg"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps", "distance_km", "weight_kg", "floors_climbed"),
    )
    val f = GoogleHealthRawTypeFrequencyLogic.analyze(build, dates)!!
    check(f.topType == "steps" && f.topTypeDays == 7 && f.topSharePercent == 50) { "top: $f" }
    check(f.rarestPresentType == "floors" && f.rarestPresentDays == 1) { "raro: $f" }
    check(f.habitualTypes == listOf("steps", "distance")) { "abituali: $f" }
    check(f.neverPresentCount == 4 && f.totalDays == 7) { "mai presenti: $f" }
    val text = GoogleHealthRawTypeFrequencyLogic.frequencyText(build, dates)!!
    check(text.contains("piu' frequente steps in 7/7 giorni (50%") && text.contains("meno frequente tra i presenti floors in 1 giorni")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawTypeFrequencyLogic.analyze(emptyBuild, dates)!!
    check(e.topType == null && e.topSharePercent == 0 && e.neverPresentCount == 8 && e.habitualTypes.isEmpty()) { "vuoto: $e" }
    check(GoogleHealthRawTypeFrequencyLogic.frequencyText(emptyBuild, dates)!!.contains("nessun tipo presente")) { "testo vuoto" }
    check(GoogleHealthRawTypeFrequencyLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawTypeFrequencyCheck OK: top steps 7/7 50%, raro floors 1, abituali steps+distance, vuoto dichiarato")
}
