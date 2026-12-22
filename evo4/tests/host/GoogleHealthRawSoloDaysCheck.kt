import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSoloDaysLogic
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
            rowsByDataType = emptyMap(),
        )
    }
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "distance_km"),
        "2026-12-17" to listOf("weight_kg"),
        "2026-12-19" to listOf("steps", "weight_kg"),
    )
    val s = GoogleHealthRawSoloDaysLogic.analyze(build, dates)!!
    check(s.totalSoloDays == 3 && s.multiTypeDays == 2 && s.emptyDays == 2) { "conteggi: $s" }
    check(s.topSoloType == "steps" && s.topSoloDays == 2) { "top: $s" }
    check(s.soloDaysByType["weight"] == 1) { "weight solo: $s" }
    val text = GoogleHealthRawSoloDaysLogic.soloDaysText(build, dates)!!
    check(text.contains("3 giorni con un solo tipo, piu' esclusivo steps (2 giorni)")) { "testo: $text" }
    // Nessun giorno in esclusiva: top null dichiarato nel testo.
    val multiOnly = buildFor("2026-12-14" to listOf("steps", "weight_kg"))
    val s2 = GoogleHealthRawSoloDaysLogic.analyze(multiOnly, dates)!!
    check(s2.topSoloType == null && s2.totalSoloDays == 0) { "multi only: $s2" }
    check(GoogleHealthRawSoloDaysLogic.soloDaysText(multiOnly, dates)!!.contains("nessun tipo mai da solo")) { "testo null" }
    // Nessuna data valida = null.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawSoloDaysLogic.analyze(emptyBuild, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawSoloDaysCheck OK: solo steps 2/weight 1, multi 2, vuoti 2, top null dichiarato, date vuote null")
}
