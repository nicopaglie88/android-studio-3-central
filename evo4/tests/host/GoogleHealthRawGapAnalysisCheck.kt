import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawGapAnalysisLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport

/**
 * Verifica host analisi vuoti grezzi (passo 257): sequenze vuote e
 * parziali consecutive, coda vuota; vuoto dichiarato come esito,
 * mai come perdita; nessuna data valida = null.
 */
fun main() {
    val dates = listOf("2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19")
    val stepsOnly = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"24110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(stepsOnly, dates)
    // Finestra: vuoto, vuoto, parziale (solo steps), vuoto -> longestEmpty=2, partial=1, trailing=1
    val a = GoogleHealthRawGapAnalysisLogic.analyze(build, dates)!!
    check(a.totalDays == 4 && a.longestEmptyStreak == 2 && a.longestPartialStreak == 1 && a.trailingEmptyStreak == 1) { "analisi: $a" }
    val text = GoogleHealthRawGapAnalysisLogic.gapText(build, dates)!!
    check(text.contains("senza record elaborati 2 giorni su 4")) { "testo vuoti: $text" }
    check(text.contains("non dati persi")) { "onesta': $text" }
    check(text.contains("giorni finali consecutivi senza record: 1")) { "testo coda: $text" }
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val ea = GoogleHealthRawGapAnalysisLogic.analyze(emptyBuild, dates)!!
    check(ea.longestEmptyStreak == 4 && ea.trailingEmptyStreak == 4 && ea.longestPartialStreak == 0) { "tutto vuoto: $ea" }
    check(GoogleHealthRawGapAnalysisLogic.analyze(build, emptyList()) == null) { "nessuna data = null" }
    check(GoogleHealthRawGapAnalysisLogic.gapText(build, listOf("xx")) == null) { "date invalide = null" }
    println("GoogleHealthRawGapAnalysisCheck OK: streak vuoto 2, parziale 1, coda 1; tutto-vuoto 4")
}
