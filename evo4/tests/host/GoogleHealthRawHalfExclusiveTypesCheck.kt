import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfExclusiveTypesLogic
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
    val dates = (14..19).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "distance_km"),
        "2026-12-15" to listOf("steps"),
        "2026-12-16" to listOf("steps", "weight_kg"),
        "2026-12-18" to listOf("weight_kg", "sleep_duration_min"),
        "2026-12-19" to listOf("steps"),
    )
    val s = GoogleHealthRawHalfExclusiveTypesLogic.analyze(build, dates)!!
    check(s.firstHalfDays == 3 && s.secondHalfDays == 3) { "meta': $s" }
    check(s.onlyFirst == listOf("distance")) { "solo prima: $s" }
    check(s.onlySecond == listOf("sleep")) { "solo seconda: $s" }
    check(s.inBoth == listOf("steps", "weight")) { "entrambe ordine piano: $s" }
    check(s.inNeither == 4) { "nessuna: $s" }
    val text = GoogleHealthRawHalfExclusiveTypesLogic.halfExclusiveText(build, dates)!!
    check(text.contains("solo prima meta' 1 (distance)")) { "testo: $text" }
    check(text.contains("in nessuna meta' 4")) { "testo nessuna: $text" }
    // Finestra vuota di record: nessun tipo in nessuna meta'.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawHalfExclusiveTypesLogic.analyze(emptyBuild, dates)!!
    check(s2.onlyFirst.isEmpty() && s2.onlySecond.isEmpty() && s2.inBoth.isEmpty() && s2.inNeither == 8) { "vuoto: $s2" }
    check(GoogleHealthRawHalfExclusiveTypesLogic.halfExclusiveText(emptyBuild, dates)!!.contains("solo prima meta' 0 (nessuno)")) { "testo vuoto" }
    // Meno di 2 giorni: due meta' non esistono.
    check(GoogleHealthRawHalfExclusiveTypesLogic.analyze(build, listOf("2026-12-14")) == null) { "1 giorno = null" }
    println("GoogleHealthRawHalfExclusiveTypesCheck OK: solo prima distance, solo seconda sleep, entrambe steps+weight ordine piano, nessuna 4, vuoto 8, 1 giorno null")
}
