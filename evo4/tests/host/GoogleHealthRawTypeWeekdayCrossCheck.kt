import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeWeekdayCrossLogic
import it.evoluzione.evo4.data.model.DailyValueRecord
import java.time.DayOfWeek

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
    val dates = (0 until 14).map { java.time.LocalDate.of(2026, 12, 7).plusDays(it.toLong()).toString() }
    val build = buildFor(
        "2026-12-13" to listOf("steps"),
        "2026-12-20" to listOf("steps", "distance_km"),
        "2026-12-07" to listOf("distance_km"),
        "2026-12-14" to listOf("steps"),
    )
    val c = GoogleHealthRawTypeWeekdayCrossLogic.analyze(build, dates)!!
    check(c.topType == "steps" && c.topWeekday == DayOfWeek.SUNDAY && c.topDays == 2) { "top: $c" }
    check(c.pairsTotal == 56) { "coppie totali 8x7: $c" }
    check(c.pairsPresent == 4) { "coppie presenti steps-dom, steps-lun, distance-lun, distance-dom: $c" }
    val text = GoogleHealthRawTypeWeekdayCrossLogic.crossText(build, dates)!!
    check(text.contains("steps il domenica in 2 giorni")) { "testo: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val e = GoogleHealthRawTypeWeekdayCrossLogic.analyze(emptyBuild, dates)!!
    check(e.topType == null && e.pairsPresent == 0) { "vuoto: $e" }
    check(GoogleHealthRawTypeWeekdayCrossLogic.crossText(emptyBuild, dates)!!.contains("nessuna coppia")) { "testo vuoto" }
    check(GoogleHealthRawTypeWeekdayCrossLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawTypeWeekdayCrossCheck OK: top steps/domenica 2, vuoto dichiarato")
}
