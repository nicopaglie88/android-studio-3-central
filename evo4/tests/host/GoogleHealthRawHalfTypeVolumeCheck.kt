import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfTypeVolumeLogic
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
    // 8 giorni -> meta' 4/4. Prima: steps 3, distance 2, weight 1 (tot 6) -> steps. Seconda: sleep 2, steps 1 (tot 3) -> sleep.
    val dates = (14..21).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps", "distance_km"),
        "2026-12-15" to listOf("steps", "distance_km", "weight_kg"),
        "2026-12-18" to listOf("sleep_duration_min", "sleep_duration_min"),
        "2026-12-20" to listOf("steps"),
        "2026-12-25" to listOf("sleep_duration_min", "sleep_duration_min", "sleep_duration_min"),
    )
    val s = GoogleHealthRawHalfTypeVolumeLogic.analyze(build, dates)!!
    check(s.first.topType == "steps" && s.first.topTypeRecords == 3 && s.first.totalRecords == 6) { "prima: ${s.first}" }
    check(s.second.topType == "sleep" && s.second.topTypeRecords == 2 && s.second.totalRecords == 3) { "seconda solo finestra: ${s.second}" }
    // Parita' di volume in una meta': vince l'ordine di piano (steps prima di distance).
    val tieBuild = buildFor(
        "2026-12-14" to listOf("distance_km"),
        "2026-12-15" to listOf("steps"),
    )
    val dates4 = (14..17).map { "2026-12-$it" }
    val st = GoogleHealthRawHalfTypeVolumeLogic.analyze(tieBuild, dates4)!!
    check(st.first.topType == "steps" && st.first.topTypeRecords == 1) { "parita' piano: ${st.first}" }
    check(st.second.topType == null && st.second.totalRecords == 0) { "meta' vuota dichiarata: ${st.second}" }
    val text = GoogleHealthRawHalfTypeVolumeLogic.halfTypeVolumeText(tieBuild, dates4)!!
    check(text.contains("seconda meta' nessun record")) { "testo: $text" }
    // Finestra vuota di record: entrambe le meta' senza dominante.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s2 = GoogleHealthRawHalfTypeVolumeLogic.analyze(emptyBuild, dates)!!
    check(s2.first.topType == null && s2.second.topType == null) { "vuoto: $s2" }
    // Meno di 2 giorni: null.
    check(GoogleHealthRawHalfTypeVolumeLogic.analyze(build, dates.take(1)) == null) { "1 giorno = null" }
    println("GoogleHealthRawHalfTypeVolumeCheck OK: prima steps 3/6, seconda sleep 2/3 solo finestra, parita' -> ordine piano, meta' vuota dichiarata, vuoto null top, <2 giorni null")
}
