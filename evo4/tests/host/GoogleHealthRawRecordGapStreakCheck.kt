import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordGapStreakLogic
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
    // 8 giorni 14..21: record il 14,15,18,21 -> vuoti 16-17 (2) e 19-20 (2): parita' vince recente (fine 20); corrente 0 (21 ha record).
    val dates = (14..21).map { "2026-12-$it" }
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps"),
        "2026-12-18" to listOf("steps"),
        "2026-12-21" to listOf("steps"),
        "2026-12-25" to listOf("steps"),
    )
    val s = GoogleHealthRawRecordGapStreakLogic.analyze(build, dates)!!
    check(s.longestGap == 2 && s.longestEndDate == "2026-12-20") { "lunga recente: $s" }
    check(s.currentGap == 0) { "corrente: $s" }
    check(s.daysWithRecords == 4 && s.daysWithoutRecords == 4) { "conteggi solo finestra: $s" }
    // Vuoto finale: corrente = 3.
    val build2 = buildFor("2026-12-14" to listOf("steps"))
    val s2 = GoogleHealthRawRecordGapStreakLogic.analyze(build2, dates)!!
    check(s2.longestGap == 7 && s2.currentGap == 7 && s2.longestEndDate == "2026-12-21") { "vuoto finale: $s2" }
    // Tutti con record: serie 0 dichiarate.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s3 = GoogleHealthRawRecordGapStreakLogic.analyze(emptyBuild, dates)!!
    check(s3.longestGap == 8 && s3.daysWithRecords == 0) { "tutto vuoto: $s3" }
    val fullBuild = buildFor(*dates.map { it to listOf("steps") }.toTypedArray())
    val s4 = GoogleHealthRawRecordGapStreakLogic.analyze(fullBuild, dates)!!
    check(s4.longestGap == 0 && s4.longestEndDate == null && s4.currentGap == 0) { "tutto pieno: $s4" }
    val text = GoogleHealthRawRecordGapStreakLogic.recordGapText(fullBuild, dates)!!
    check(text.contains("nessun giorno senza record")) { "testo: $text" }
    // Nessuna data valida: null.
    check(GoogleHealthRawRecordGapStreakLogic.analyze(build, listOf("non-data")) == null) { "date vuote = null" }
    println("GoogleHealthRawRecordGapStreakCheck OK: lunga 2 fino al 20 a parita' recente, corrente 0/7, tutto vuoto 8, tutto pieno 0 dichiarato, date vuote null")
}
