import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypePairOverlapLogic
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
        "2026-12-18" to listOf("steps", "distance_km", "floors_climbed"),
        "2026-12-19" to listOf("weight_kg"),
        "2026-12-20" to emptyList(),
    )
    val o = GoogleHealthRawTypePairOverlapLogic.analyze(build, dates)!!
    check(o.topPair == ("steps" to "distance") && o.topPairDays == 2) { "coppia top: $o" }
    check(o.isolatedTypes == listOf("weight")) { "isolati: $o" }
    check(o.daysWithMultipleTypes == 2 && o.totalDays == 4) { "giorni multipli: $o" }
    val text = GoogleHealthRawTypePairOverlapLogic.overlapText(build, dates)!!
    check(text.contains("steps+distance in 2 giorni") && text.contains("(weight)")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawTypePairOverlapLogic.analyze(emptyBuild, dates)!!
    check(e.topPair == null && e.topPairDays == 0 && e.isolatedTypes.isEmpty()) { "vuoto: $e" }
    check(GoogleHealthRawTypePairOverlapLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawTypePairOverlapCheck OK: coppia steps+distance 2 giorni, weight isolato, vuoto nessuna coppia")
}
