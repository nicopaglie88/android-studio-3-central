import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayCountDistributionLogic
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
    // conteggi tipi per giorno: 2, 1, 1, 0 -> distribuzione 0:1, 1:2, 2:1; moda 1
    val build = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to emptyList(),
    )
    val d = GoogleHealthRawDayCountDistributionLogic.analyze(build, dates)!!
    check(d.daysByTypeCount[0] == 1 && d.daysByTypeCount[1] == 2 && d.daysByTypeCount[2] == 1) { "distribuzione: $d" }
    check(d.modalTypeCount == 1 && d.totalDays == 4) { "moda: $d" }
    val text = GoogleHealthRawDayCountDistributionLogic.distributionText(build, dates)!!
    check(text.contains("1 tipi: 2 giorni") && text.contains("piu' frequente 1/8")) { "testo: $text" }
    // parita' tra conteggi: vince il conteggio tipi piu' piccolo
    val tie = buildFor(
        "2026-12-17" to listOf("steps", "distance_km"),
        "2026-12-18" to listOf("weight_kg"),
    )
    val t = GoogleHealthRawDayCountDistributionLogic.analyze(tie, dates)!!
    check(t.modalTypeCount == 0) { "parita' (0 conta 2 giorni vuoto+assenti): $t" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawDayCountDistributionLogic.analyze(emptyBuild, dates)!!
    check(e.daysByTypeCount[0] == 4 && e.modalTypeCount == 0) { "vuoto: $e" }
    check(GoogleHealthRawDayCountDistributionLogic.analyze(build, emptyList()) == null) { "finestra vuota = null" }
    println("GoogleHealthRawDayCountDistributionCheck OK: distribuzione 0:1/1:2/2:1, moda 1, vuoto tutti a 0")
}
