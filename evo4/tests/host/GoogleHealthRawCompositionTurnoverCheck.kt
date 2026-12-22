import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCompositionTurnoverLogic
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
    val dates = listOf("2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17", "2026-12-18")
    // 14 {steps,distance} -> 15 {steps,distance} identica; -> 16 {steps,weight} parziale (nuovi 1);
    // -> 17 {floors} disgiunta (nuovi 1); -> 18 {floors,weight,spo2} parziale (nuovi 2, max)
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps", "distance_km"),
        "2026-12-16" to listOf("steps", "weight_kg"),
        "2026-12-17" to listOf("floors_climbed"),
        "2026-12-18" to listOf("floors_climbed", "weight_kg", "spo2_percent"),
    )
    val s = GoogleHealthRawCompositionTurnoverLogic.analyze(build, dates)!!
    check(s.identicalPairs == 1 && s.partialPairs == 2 && s.disjointPairs == 1 && s.totalPairs == 4) { "coppie: $s" }
    check(s.maxNewTypes == 2 && s.maxNewTypesDate == "2026-12-18") { "max nuovi: $s" }
    val text = GoogleHealthRawCompositionTurnoverLogic.turnoverText(build, dates)!!
    check(text.contains("identiche 1, parzialmente diverse 2, senza tipi in comune 1")) { "testo: $text" }
    check(GoogleHealthRawCompositionTurnoverLogic.analyze(build, listOf("2026-12-14")) == null) { "una data = null" }
    // Due giorni vuoti = identici; vuoto -> pieno = disgiunta
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawCompositionTurnoverLogic.analyze(emptyBuild, dates)!!
    check(e.identicalPairs == 4 && e.disjointPairs == 0 && e.maxNewTypes == 0) { "vuoto identico: $e" }
    println("GoogleHealthRawCompositionTurnoverCheck OK: identiche 1/parziali 2/disgiunte 1, max nuovi 2 il 18, vuoto identico")
}
