import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeDebutsLogic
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
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "weight_kg", "sleep_duration_min"),
        "2026-12-18" to listOf("weight_kg"),
    )
    val s = GoogleHealthRawTypeDebutsLogic.analyze(build, dates)!!
    check(s.typesAppeared == 4 && s.typesNeverAppeared == 4) { "apparsi: $s" }
    check(s.debutDateByType["steps"] == "2026-12-14" && s.debutDateByType["weight"] == "2026-12-16") { "debutti: $s" }
    check(s.debutsOnFirstDay == 2) { "primo giorno: $s" }
    // Parita' 2 debutti il 14 e il 16 -> vince il primo giorno.
    check(s.maxDebutDate == "2026-12-14" && s.maxDebutsInOneDay == 2) { "max parita' primo: $s" }
    val text = GoogleHealthRawTypeDebutsLogic.debutsText(build, dates)!!
    check(text.contains("4 tipi debuttati in finestra, 4 mai presenti")) { "testo: $text" }
    // Nessun debutto: finestra vuota di record.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawTypeDebutsLogic.analyze(emptyBuild, dates)!!
    check(s2.maxDebutDate == null && s2.typesAppeared == 0) { "vuoto: $s2" }
    check(GoogleHealthRawTypeDebutsLogic.debutsText(emptyBuild, dates)!!.contains("nessun debutto in finestra")) { "testo vuoto" }
    check(GoogleHealthRawTypeDebutsLogic.analyze(emptyBuild, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawTypeDebutsCheck OK: apparsi 4/mai 4, primo giorno 2, max 2 il 14 a parita', vuoto dichiarato, date vuote null")
}
