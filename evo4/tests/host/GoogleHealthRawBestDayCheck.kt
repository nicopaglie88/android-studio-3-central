import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawBestDayLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Verifica host miglior giorno grezzi (passo 259): giorno con piu'
 * tipi presenti; a parita' vince il piu' recente; nessun giorno con
 * tipi = null; e' presenza, non valori.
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
    // 17: steps (1), 18: steps+distance (2), 19: steps+distance (2) -> vince 19 (parita', piu' recente).
    val build = buildFor(
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("steps", "distance_km"),
        "2026-12-19" to listOf("steps", "distance_km"),
    )
    val best = GoogleHealthRawBestDayLogic.bestDay(build, dates)!!
    check(best.date == "2026-12-19" && best.presentCount == 2 && best.totalTypes == 8) { "miglior giorno parita' recente: $best" }
    check(best.missingTypes.size == 6) { "mancanti del miglior giorno: $best" }
    val text = GoogleHealthRawBestDayLogic.bestDayText(build, dates)!!
    check(text.contains("2026-12-19") && text.contains("2/8") && text.contains("non dei valori")) { "testo: $text" }
    // Archivio vuoto: nessun miglior giorno.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawBestDayLogic.bestDay(emptyBuild, dates) == null) { "vuoto = null" }
    check(GoogleHealthRawBestDayLogic.bestDayText(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawBestDayCheck OK: parita' vince il piu' recente (19, 2/8), vuoto null")
}
