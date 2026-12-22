import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDailyTopTypeLogic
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
    val dates = (14..20).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps", "steps", "weight_kg"),
        "2026-12-15" to listOf("weight_kg", "weight_kg", "steps"),
        "2026-12-16" to listOf("steps"),
        // record fuori finestra: ignorato
        "2026-12-25" to listOf("weight_kg", "weight_kg", "weight_kg"),
    )
    val s = GoogleHealthRawDailyTopTypeLogic.analyze(build, dates)!!
    check(s.topByDate["2026-12-14"] == "steps" && s.topByDate["2026-12-15"] == "weight" && s.topByDate["2026-12-16"] == "steps") { "top per giorno: $s" }
    check(s.championType == "steps" && s.championDays == 2) { "campione: $s" }
    check(s.daysWithRecords == 3 && s.daysWithoutRecords == 4) { "giorni: $s" }
    val text = GoogleHealthRawDailyTopTypeLogic.dailyTopText(build, dates)!!
    check(text.contains("campione steps dominante in 2 giorni su 3 con record")) { "testo: $text" }
    // Parita' nello stesso giorno: vince il primo in ordine di piano (steps prima di weight).
    val tie = buildFor("2026-12-14" to listOf("weight_kg", "steps"))
    check(GoogleHealthRawDailyTopTypeLogic.analyze(tie, dates)!!.topByDate["2026-12-14"] == "steps") { "parita' piano" }
    // Nessun record: campione null dichiarato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val se = GoogleHealthRawDailyTopTypeLogic.analyze(emptyBuild, dates)!!
    check(se.championType == null && se.daysWithRecords == 0) { "vuoto: $se" }
    check(GoogleHealthRawDailyTopTypeLogic.dailyTopText(emptyBuild, dates)!!.contains("nessun giorno con record")) { "testo vuoto" }
    println("GoogleHealthRawDailyTopTypeCheck OK: campione steps 2/3 giorni, parita' piano, fuori finestra escluso, vuoto null dichiarato")
}
