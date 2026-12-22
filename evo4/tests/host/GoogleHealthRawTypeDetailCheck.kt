import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeDetailLogic

/**
 * Verifica host dettaglio grezzi per tipo (passo 257): giorni
 * presenti e prima/ultima data dai record; tipo solo in archivio
 * fuori finestra dichiarato; assenti distinti; nessuna data = null.
 */
fun main() {
    val d1 = "2026-12-18"
    val d2 = "2026-12-19"
    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(stepsOnly, listOf(d1, d2))
    val entries = GoogleHealthRawTypeDetailLogic.entries(build, listOf(d1, d2))
    check(entries.size == 8) { "8 tipi piano: $entries" }
    val steps = entries.first { it.dataType == "steps" }
    check(steps.archiveRows == 1 && steps.daysPresent == 1 && steps.firstDate == d1 && steps.lastDate == d1) { "steps dettaglio: $steps" }
    val weight = entries.first { it.dataType == "weight" }
    check(weight.archiveRows == 0 && weight.daysPresent == 0 && weight.firstDate == null) { "weight assente: $weight" }
    val text = GoogleHealthRawTypeDetailLogic.typeDetailText(build, listOf(d1, d2))!!
    check(text.contains("presenti 1/8")) { "testo presenti: $text" }
    check(text.contains("steps 1/2 giorni ($d1..$d1)")) { "testo steps: $text" }
    check(text.contains("assenti:")) { "testo assenti: $text" }
    // Tipo con righe ma fuori finestra: dichiarato solo-archivio.
    val outOfWindow = build.copy(rowsByDataType = build.rowsByDataType + ("weight" to 3))
    val oowText = GoogleHealthRawTypeDetailLogic.typeDetailText(outOfWindow, listOf(d1, d2))!!
    check(oowText.contains("solo in archivio fuori finestra: weight (3 righe)")) { "fuori finestra: $oowText" }
    check(GoogleHealthRawTypeDetailLogic.typeDetailText(build, emptyList()) == null) { "nessuna data = null" }
    println("GoogleHealthRawTypeDetailCheck OK: steps 1/2 giorni con date, fuori finestra e assenti distinti")
}
