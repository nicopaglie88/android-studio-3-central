import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPresenceTrendDirection
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPresenceTrendLogic

/**
 * Verifica host trend presenza grezzi (passo 258): confronto quote
 * prima/seconda meta' finestra; <2 giorni = null; direzione su
 * soglia dichiarata +/-10 punti.
 */
fun main() {
    val dates = listOf("2026-12-16", "2026-12-17", "2026-12-18", "2026-12-19")
    // steps solo negli ultimi 2 giorni: prima meta' 1/16 slot (solo steps su 1 giorno? no:
    // prima meta' 0%), seconda meta' steps presente 2 giorni.
    val stepsLate = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"10000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-19T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":19},"time":{"hours":8}}},"count":"11000"}},"fetched_at":"2026-12-19T22:00:00Z"}
    ]"""
    val build = GoogleHealthRawImport.build(stepsLate, dates)
    val trend = GoogleHealthRawPresenceTrendLogic.analyze(build, dates)!!
    check(trend.firstHalfPercent == 0) { "prima meta' 0%: $trend" }
    check(trend.secondHalfPercent == 13) { "seconda meta' 13% (2 slot su 16, arrotondato): $trend" }
    check(trend.direction == GoogleHealthRawPresenceTrendDirection.IMPROVING) { "direzione: $trend" }
    val text = GoogleHealthRawPresenceTrendLogic.trendText(build, dates)!!
    check(text.contains("in crescita") && text.contains("non dei valori")) { "testo: $text" }
    // Finestra di 1 giorno: nessun trend.
    check(GoogleHealthRawPresenceTrendLogic.analyze(build, listOf(dates.first())) == null) { "1 giorno = null" }
    check(GoogleHealthRawPresenceTrendLogic.trendText(build, emptyList()) == null) { "vuota = null" }
    // Archivio vuoto: quote 0/0 = stabile dichiarato, non inventato.
    val emptyBuild = GoogleHealthRawImport.build("[]", dates)
    val emptyTrend = GoogleHealthRawPresenceTrendLogic.analyze(emptyBuild, dates)!!
    check(emptyTrend.direction == GoogleHealthRawPresenceTrendDirection.STABLE && emptyTrend.deltaPoints == 0) { "vuoto stabile: $emptyTrend" }
    println("GoogleHealthRawPresenceTrendCheck OK: 0% -> 13% in crescita, 1 giorno null, vuoto stabile")
}
