import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecoveryCategory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecoveryPriorityLogic

/**
 * Verifica host priorita' recupero grezzi (passo 258): ordine per
 * giorni mancanti decrescente, categorie oneste (archivio fuori
 * finestra vs nessuna riga), completi esclusi, nessuna data = null.
 */
fun main() {
    val d1 = "2026-12-18"
    val d2 = "2026-12-19"
    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(stepsOnly, listOf(d1, d2))
    val entries = GoogleHealthRawRecoveryPriorityLogic.entries(build, listOf(d1, d2))
    // steps manca 1 giorno (parziale, nessuna riga extra); gli altri 7 mancano 2 giorni.
    check(entries.size == 8) { "tutti non completi: $entries" }
    check(entries.first().missingDays == 2) { "ordine decrescente: $entries" }
    check(entries.last().dataType == "steps" && entries.last().missingDays == 1) { "steps ultimo: ${entries.last()}" }
    check(entries.last().category == GoogleHealthRawRecoveryCategory.PARTIAL_PRESENT) { "steps categoria: ${entries.last()}" }
    check(entries.filter { it.missingDays == 2 }.all { it.category == GoogleHealthRawRecoveryCategory.ABSENT_NO_ROWS }) { "assenti senza righe" }
    // weight con righe fuori finestra: categoria archivio, prima tra i pari-mancanti.
    val withArchive = build.copy(rowsByDataType = build.rowsByDataType + ("weight" to 3))
    val archEntries = GoogleHealthRawRecoveryPriorityLogic.entries(withArchive, listOf(d1, d2))
    val weight = archEntries.first { it.dataType == "weight" }
    check(weight.category == GoogleHealthRawRecoveryCategory.ABSENT_WITH_ARCHIVE_ROWS) { "weight categoria: $weight" }
    check(archEntries.first().dataType == "weight") { "weight primo per categoria: ${archEntries.first()}" }
    val text = GoogleHealthRawRecoveryPriorityLogic.priorityText(withArchive, listOf(d1, d2))!!
    check(text.contains("piano dichiarato, non eseguito")) { "testo piano: $text" }
    check(text.contains("weight manca 2/2 giorni")) { "testo weight: $text" }
    check(GoogleHealthRawRecoveryPriorityLogic.priorityText(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawRecoveryPriorityCheck OK: ordine per giorni mancanti, categorie archivio/assente distinte")
}
