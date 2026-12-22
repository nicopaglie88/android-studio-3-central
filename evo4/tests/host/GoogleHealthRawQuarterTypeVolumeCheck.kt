import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawQuarterTypeVolumeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    val dates = (14..21).map { "2026-12-$it" } // quarti 2/2/2/2: Q1 14-15, Q2 16-17, Q3 18-19, Q4 20-21
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-18" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-12-21" to listOf("weight_kg", "weight_kg", "weight_kg"),
        "2026-12-25" to listOf("steps", "steps", "steps", "steps"),
    )
    val s = GoogleHealthRawQuarterTypeVolumeLogic.analyze(build, dates)!!
    check(s.quarters[0].topType == "steps" && s.quarters[0].topTypeRecords == 3 && s.quarters[0].totalRecords == 4) { "Q1: ${s.quarters[0]}" }
    check(s.quarters[1].topType == null && s.quarters[1].totalRecords == 0) { "Q2 vuoto dichiarato: ${s.quarters[1]}" }
    check(s.quarters[2].topType == "sleep" && s.quarters[2].topTypeRecords == 2) { "Q3: ${s.quarters[2]}" }
    check(s.quarters[3].topType == "weight" && s.quarters[3].topTypeRecords == 3 && s.quarters[3].totalRecords == 3) { "Q4 solo finestra: ${s.quarters[3]}" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawQuarterTypeVolumeLogic.analyze(emptyBuild, dates)!!
    check(s2.quarters.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawQuarterTypeVolumeLogic.analyze(build, dates.take(3)) == null) { "<4 giorni = null" }
    val text = GoogleHealthRawQuarterTypeVolumeLogic.quarterTypeVolumeText(build, dates)!!
    check(text.contains("Q2 nessun record")) { "testo: $text" }
    println("GoogleHealthRawQuarterTypeVolumeCheck OK: Q1 steps 3/4, Q2 vuoto dichiarato, Q3 sleep 2, Q4 weight 3/3 solo finestra, vuoto null top, <4 giorni null")
}
