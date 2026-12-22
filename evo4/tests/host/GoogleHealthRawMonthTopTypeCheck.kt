import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawMonthTopTypeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra a cavallo di mese: 2026-11-29..2026-12-02
    val dates = listOf("2026-11-29", "2026-11-30", "2026-12-01", "2026-12-02")
    val build = buildFor(
        "2026-11-29" to listOf("steps", "steps"),
        "2026-11-30" to listOf("steps", "distance_km"),
        "2026-12-01" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-12-05" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawMonthTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 2) { "mesi: ${s.rows.size}" }
    val nov = s.rows[0]
    check(nov.month == "2026-11" && nov.days == 2 && nov.topType == "steps" && nov.topTypeRecords == 3 && nov.totalRecords == 4) { "nov solo finestra: $nov" }
    val dec = s.rows[1]
    check(dec.month == "2026-12" && dec.days == 2 && dec.topType == "sleep" && dec.topTypeRecords == 2 && dec.totalRecords == 2) { "dec: $dec" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawMonthTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawMonthTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawMonthTopTypeLogic.monthTopTypeText(build, dates)!!
    check(text.contains("2026-12 sleep 2/2")) { "testo: $text" }
    println("GoogleHealthRawMonthTopTypeCheck OK: nov steps 3/4 solo finestra, dec sleep 2/2, vuoto dichiarato, date vuote null")
}
