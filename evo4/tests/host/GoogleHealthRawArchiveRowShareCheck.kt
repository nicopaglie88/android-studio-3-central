import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawArchiveRowShareLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild

fun main() {
    fun buildWith(rows: Map<String, Int>): GoogleHealthRawImportBuild =
        GoogleHealthRawImportBuild(
            outcome = GoogleHealthFetchOutcome(GoogleHealthMappingResult(emptyList(), emptyList()), emptyList()),
            daysAssembled = 0, rawRowsUsed = rows.values.sum(),
            duplicatesDropped = 0, rejectedRows = emptyList(), archiveOnlyTypes = emptyList(),
            rowsByDataType = rows,
        )
    val build = buildWith(mapOf("steps" to 50, "distance" to 30, "weight" to 20, "total-calories" to 999))
    val s = GoogleHealthRawArchiveRowShareLogic.analyze(build)
    check(s.topType == "steps" && s.topRows == 50 && s.totalPlanRows == 100 && s.topSharePercent == 50) { "top/quota (solo-archivio escluso): $s" }
    check(s.zeroRowTypes.size == 5 && "floors" in s.zeroRowTypes) { "zero righe: $s" }
    val text = GoogleHealthRawArchiveRowShareLogic.shareText(build)
    check(text.contains("steps con 50 righe (50% delle 100 righe")) { "testo: $text" }
    // Parita': vince il primo in ordine di piano (steps prima di distance)
    val tie = GoogleHealthRawArchiveRowShareLogic.analyze(buildWith(mapOf("distance" to 10, "steps" to 10)))
    check(tie.topType == "steps") { "parita' ordine piano: $tie" }
    val empty = GoogleHealthRawArchiveRowShareLogic.analyze(GoogleHealthRawImport.build("[]", listOf("2026-12-14")))
    check(empty.topType == null && empty.totalPlanRows == 0 && empty.zeroRowTypes.size == 8) { "vuoto: $empty" }
    check(GoogleHealthRawArchiveRowShareLogic.shareText(GoogleHealthRawImport.build("[]", listOf("2026-12-14"))).contains("nessuna riga")) { "testo vuoto" }
    println("GoogleHealthRawArchiveRowShareCheck OK: top steps 50/100=50%, solo-archivio escluso, parita' piano, vuoto dichiarato")
}
