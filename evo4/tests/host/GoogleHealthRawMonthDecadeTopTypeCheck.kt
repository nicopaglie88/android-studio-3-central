import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawMonthDecadeTopTypeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // D1: 05 e 08; D2: 15; D3: 25 (fuori finestra il 28 escluso dai conteggi per data)
    val dates = listOf("2026-12-05", "2026-12-08", "2026-12-15", "2026-12-25")
    val build = buildFor(
        "2026-12-05" to listOf("steps", "steps"),
        "2026-12-08" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("sleep_duration_min"),
        "2026-12-25" to listOf("weight_kg", "weight_kg"),
        "2026-12-28" to listOf("steps", "steps", "steps"),
    )
    val s = GoogleHealthRawMonthDecadeTopTypeLogic.analyze(build, dates)!!
    check(s.rows.size == 3) { "decadi: ${s.rows.size}" }
    val d1 = s.rows[0]
    check(d1.decade == 1 && d1.days == 2 && d1.topType == "steps" && d1.topTypeRecords == 3 && d1.totalRecords == 4) { "D1: $d1" }
    val d3 = s.rows[2]
    check(d3.decade == 3 && d3.days == 1 && d3.topType == "weight" && d3.topTypeRecords == 2 && d3.totalRecords == 2) { "D3 solo finestra: $d3" }
    // solo D2 presente: le altre decadi sono assenti (righe assenti)
    val onlyD2 = GoogleHealthRawMonthDecadeTopTypeLogic.analyze(build, listOf("2026-12-15"))!!
    check(onlyD2.rows.size == 1 && onlyD2.rows[0].decade == 2) { "solo D2: $onlyD2" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawMonthDecadeTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.rows.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawMonthDecadeTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawMonthDecadeTopTypeLogic.monthDecadeTopTypeText(build, dates)!!
    check(text.contains("D1 steps 3/4")) { "testo: $text" }
    println("GoogleHealthRawMonthDecadeTopTypeCheck OK: D1 steps 3/4 aggregata, D3 weight 2/2 solo finestra, solo-D2 dichiarato, vuoto dichiarato, date vuote null")
}
