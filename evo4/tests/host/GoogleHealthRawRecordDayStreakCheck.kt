import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordDayStreakLogic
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
    // Serie: 14-15 (2), vuoto 16, 17-19 (3), vuoto 20 -> lunga 3 fino al 19, corrente 0.
    val build = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps"),
        "2026-12-17" to listOf("steps"),
        "2026-12-18" to listOf("weight_kg"),
        "2026-12-19" to listOf("steps"),
        "2026-12-25" to listOf("steps"),
    )
    val s = GoogleHealthRawRecordDayStreakLogic.analyze(build, dates)!!
    check(s.longestStreak == 3 && s.longestEndDate == "2026-12-19") { "lunga: $s" }
    check(s.currentStreak == 0) { "corrente chiusa da vuoto: $s" }
    check(s.daysWithRecords == 5 && s.daysWithoutRecords == 2) { "conteggi: $s" }
    // Parita' di lunghezza: vince la serie piu' recente; corrente attiva a fine finestra.
    val build2 = buildFor(
        "2026-12-14" to listOf("steps"),
        "2026-12-15" to listOf("steps"),
        "2026-12-19" to listOf("steps"),
        "2026-12-20" to listOf("steps"),
    )
    val s2 = GoogleHealthRawRecordDayStreakLogic.analyze(build2, dates)!!
    check(s2.longestStreak == 2 && s2.longestEndDate == "2026-12-20") { "parita' recente: $s2" }
    check(s2.currentStreak == 2) { "corrente attiva: $s2" }
    val text = GoogleHealthRawRecordDayStreakLogic.recordStreakText(build2, dates)!!
    check(text.contains("corrente 2 giorni")) { "testo: $text" }
    // Finestra vuota di record: serie 0 dichiarate, non null.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val s3 = GoogleHealthRawRecordDayStreakLogic.analyze(emptyBuild, dates)!!
    check(s3.longestStreak == 0 && s3.longestEndDate == null && s3.currentStreak == 0 && s3.daysWithRecords == 0) { "vuoto: $s3" }
    check(GoogleHealthRawRecordDayStreakLogic.analyze(build, emptyList()) == null) { "date vuote = null" }
    println("GoogleHealthRawRecordDayStreakCheck OK: lunga 3 fino al 19, corrente 0 con vuoto finale, parita' vince recente con corrente 2, fuori finestra escluso, vuoto serie 0 dichiarate, date vuote null")
}
