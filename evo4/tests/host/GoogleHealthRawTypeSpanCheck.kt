import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeSpanLogic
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
        "2026-12-14" to listOf("steps", "weight_kg"),
        "2026-12-16" to listOf("steps"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("weight_kg"),
    )
    val s = GoogleHealthRawTypeSpanLogic.analyze(build, dates)!!
    check(s.entries.size == 2 && s.neverPresentCount == 6) { "voci: $s" }
    // steps: 14-19 ampiezza 6, presente 3, densita' 50%. weight: 14-20 ampiezza 7 -> piu' ampio.
    check(s.widest.dataType == "weight" && s.widest.spanDays == 7 && s.widest.presentDays == 2) { "ampio: ${s.widest}" }
    check(s.densest.dataType == "steps" && s.densest.densityPercent == 50.0) { "denso: ${s.densest}" }
    val text = GoogleHealthRawTypeSpanLogic.typeSpanText(build, dates)!!
    check(text.contains("piu' ampio weight 7 giorni (dal 2026-12-14 al 2026-12-20, presente 2)")) { "testo: $text" }
    check(text.contains("piu' denso nel proprio intervallo steps 50,0%")) { "testo densita': $text" }
    // Tipo singolo giorno: intervallo 1, densita' 100%.
    val single = buildFor("2026-12-15" to listOf("steps"))
    val s1 = GoogleHealthRawTypeSpanLogic.analyze(single, dates)!!
    check(s1.widest.spanDays == 1 && s1.densest.densityPercent == 100.0) { "singolo: $s1" }
    // Nessun tipo presente = null dichiarato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawTypeSpanLogic.analyze(emptyBuild, dates) == null) { "vuoto = null" }
    println("GoogleHealthRawTypeSpanCheck OK: ampio weight 7gg, denso steps 50,0%, mai presenti 6, singolo 1/100%, vuoto null")
}
