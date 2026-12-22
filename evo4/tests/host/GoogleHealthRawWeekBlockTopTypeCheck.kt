import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekBlockTopTypeLogic
import it.evoluzione.evo4.data.model.DailyValueRecord

fun main() {
    fun buildFor(vararg dayCodes: Pair<String, List<String>>): GoogleHealthRawImportBuild {
        val records = dayCodes.flatMap { (date, codes) -> codes.map { DailyValueRecord(it, date, 1.0, null, "google_health") } }
        return GoogleHealthRawImportBuild(outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(records, emptyList()), emptyList()), daysAssembled = dayCodes.size, rawRowsUsed = records.size, duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(), rowsByDataType = emptyMap())
    }
    // finestra 14..23 (10 giorni): B1 = 14..20, B2 = 21..23 parziale
    val dates = (14..23).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps", "distance_km"),
        "2026-12-16" to listOf("steps"),
        "2026-12-22" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-12-25" to listOf("weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawWeekBlockTopTypeLogic.analyze(build, dates)!!
    check(s.blocks.size == 2) { "blocchi: ${s.blocks.size}" }
    val b1 = s.blocks[0]
    check(b1.days == 7 && b1.topType == "steps" && b1.topTypeRecords == 3 && b1.totalRecords == 4) { "B1 solo finestra: $b1" }
    val b2 = s.blocks[1]
    check(b2.days == 3 && b2.topType == "sleep" && b2.topTypeRecords == 2 && b2.totalRecords == 2) { "B2 parziale: $b2" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawWeekBlockTopTypeLogic.analyze(emptyBuild, dates)!!
    check(s2.blocks.all { it.topType == null }) { "vuoto: $s2" }
    check(GoogleHealthRawWeekBlockTopTypeLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    val text = GoogleHealthRawWeekBlockTopTypeLogic.weekBlockTopTypeText(build, dates)!!
    check(text.contains("B2 sleep 2/2")) { "testo: $text" }
    println("GoogleHealthRawWeekBlockTopTypeCheck OK: B1 steps 3/4 su 7 giorni solo finestra, B2 parziale sleep 2/2, vuoto dichiarato, date vuote null")
}
