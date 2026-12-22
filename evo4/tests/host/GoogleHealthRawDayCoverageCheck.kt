import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayCoverageLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host copertura grezzi per giorno (passo 256): tipi
 * presenti/mancanti per data dai record elaborati; giorno senza
 * record dichiarato come esito, mai come perdita; date non ISO
 * scartate; nessuna data inventata fuori finestra.
 */
fun main() {
    val d1 = "2026-12-18"
    val d2 = "2026-12-19"
    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(stepsOnly, listOf(d1, d2))
    val entries = GoogleHealthRawDayCoverageLogic.entries(build, listOf(d2, d1, d1, "non-data"))
    check(entries.size == 2 && entries[0].date == d1 && entries[1].date == d2) { "date distinte ordinate, non ISO scartata: $entries" }
    check(entries[0].presentTypes == listOf("steps")) { "giorno 1 solo steps: ${entries[0]}" }
    check(entries[0].missingTypes.size == 7 && !entries[0].isComplete && !entries[0].isEmpty) { "giorno 1 parziale" }
    check(entries[1].isEmpty && entries[1].missingTypes.size == 8) { "giorno 2 senza record elaborati" }
    val text = GoogleHealthRawDayCoverageLogic.dayCoverageText(build, listOf(d1, d2))!!
    check(text.contains("giorni completi 0/2")) { "testo completi: $text" }
    check(text.contains("giorni senza record elaborati 1")) { "testo vuoti: $text" }
    check(text.contains("primo giorno parziale $d1: 1/8 tipi")) { "testo primo parziale: $text" }
    check(text.contains("non dati persi")) { "onesta' perdita: $text" }
    check(GoogleHealthRawDayCoverageLogic.dayCoverageText(build, emptyList()) == null) { "nessuna data = null" }
    check(GoogleHealthRawDayCoverageLogic.dayCoverageText(build, listOf("xx")) == null) { "solo date invalide = null" }
    println("GoogleHealthRawDayCoverageCheck OK: per-giorno steps 1/8, giorno vuoto dichiarato, date invalide scartate")
}
