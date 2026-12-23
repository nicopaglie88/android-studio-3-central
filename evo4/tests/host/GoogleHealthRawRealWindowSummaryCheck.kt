import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRealWindowSummaryLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra reale tipo Nicola: da ottobre 2026 a dicembre 2026
    val dates = listOf("2026-10-10", "2026-11-15", "2026-12-20", "2026-12-21")
    val build = buildFor(
        "2026-10-10" to listOf("steps", "steps"),
        "2026-11-15" to listOf("sleep_duration_min"),
        "2026-12-20" to listOf("steps"),
        "2026-12-21" to listOf("steps", "distance_km"),
    )
    val w = GoogleHealthRawRealWindowSummaryLogic.analyze(build, dates)!!
    check(w.firstDate == "2026-10-10" && w.lastDate == "2026-12-21" && w.days == 4) { "finestra: $w" }
    val text = GoogleHealthRawRealWindowSummaryLogic.realWindowSummaryText(build, dates)!!
    check(text.contains("finestra reale dati grezzi: 2026-10-10..2026-12-21, 4 giorni in finestra")) { "ancora finestra: $text" }
    check(text.contains("blocco di calendario di 1 anni") && text.contains("2026-2026")) { "per anno via generica: $text" }
    check(text.contains("2026-10") && text.contains("2026-11") && text.contains("2026-12")) { "per mese: $text" }
    check(!text.contains("quinquennio") && !text.contains("secolo")) { "niente blocchi astratti: $text" }
    check(GoogleHealthRawRealWindowSummaryLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawRealWindowSummaryCheck OK: finestra 2026-10-10..2026-12-21 (4 giorni), riepiloghi anno/mese/settimana sulla finestra, nessun blocco astratto")
}
