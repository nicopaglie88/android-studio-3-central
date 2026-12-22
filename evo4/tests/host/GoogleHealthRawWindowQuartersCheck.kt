import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWindowQuartersLogic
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
    // 8 giorni -> quarti da 2 giorni esatti.
    val dates = (14..21).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-16" to listOf("steps", "distance_km"),
        "2026-12-17" to listOf("steps", "distance_km", "weight_kg"),
        "2026-12-18" to listOf("steps", "distance_km", "weight_kg", "sleep_duration_min"),
        "2026-12-20" to listOf("steps", "distance_km"),
    )
    val s = GoogleHealthRawWindowQuartersLogic.analyze(build, dates)!!
    check(s.quarters.size == 4 && s.quarters.all { it.days == 2 }) { "taglie: $s" }
    check(s.quarters[0].coveredDays == 1 && s.quarters[1].coveredDays == 2) { "coperti: $s" }
    check(s.bestQuarterIndex == 2) { "migliore Q2 (medie 0,5/2,5/2,0/1,0): $s" }
    val text = GoogleHealthRawWindowQuartersLogic.quartersText(build, dates)!!
    check(text.contains("quarto con media piu' alta Q2")) { "testo: $text" }
    // 7 giorni -> resto ai primi quarti: taglie 2/2/2/1.
    val dates7 = (14..20).map { "2026-12-$it" }
    val s7 = GoogleHealthRawWindowQuartersLogic.analyze(build, dates7)!!
    check(s7.quarters.map { it.days } == listOf(2, 2, 2, 1)) { "resto: $s7" }
    // Meno di 4 giorni validi = null.
    check(GoogleHealthRawWindowQuartersLogic.analyze(build, dates.take(3)) == null) { "3 giorni = null" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    check(GoogleHealthRawWindowQuartersLogic.analyze(emptyBuild, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawWindowQuartersCheck OK: quarti 2/2/2/2 migliore Q2, resto 2/2/2/1, <4 giorni null, date vuote null")
}
