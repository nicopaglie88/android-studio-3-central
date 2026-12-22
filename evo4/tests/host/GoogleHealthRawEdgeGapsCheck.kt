import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawEdgeGapsLogic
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
            rowsByDataType = emptyMap(),
        )
    }
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-16" to listOf("steps"),
        "2026-12-18" to listOf("steps"),
    )
    val s = GoogleHealthRawEdgeGapsLogic.analyze(build, dates)!!
    check(s.leadingEmptyDays == 2 && s.leadingUntilDate == "2026-12-15") { "iniziale: $s" }
    check(s.trailingEmptyDays == 2 && s.trailingFromDate == "2026-12-19") { "finale: $s" }
    val text = GoogleHealthRawEdgeGapsLogic.edgeGapsText(build, dates)!!
    check(text.contains("iniziali 2 giorni (fino al 2026-12-15), finali 2 giorni (dal 2026-12-19)")) { "testo: $text" }
    // Copertura che tocca entrambi i bordi: zeri dichiarati, nessuna data.
    val full = buildFor("2026-12-14" to listOf("steps"), "2026-12-20" to listOf("steps"))
    val s2 = GoogleHealthRawEdgeGapsLogic.analyze(full, dates)!!
    check(s2.leadingEmptyDays == 0 && s2.trailingEmptyDays == 0 && s2.leadingUntilDate == null && s2.trailingFromDate == null) { "bordi: $s2" }
    // Nessun giorno coperto = null dichiarato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawEdgeGapsLogic.analyze(emptyBuild, dates) == null) { "vuoto = null" }
    println("GoogleHealthRawEdgeGapsCheck OK: iniziali 2/finali 2 con date, bordi toccati 0/0, vuoto null")
}
