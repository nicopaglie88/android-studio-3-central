import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadSession
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState

/**
 * Passo 416 (fronte 1): progresso parziale conservato nella lettura
 * grezzi — fallimento dopo pagine valide = build delle pagine lette
 * + esito PARZIALE dichiarato (stato del fallimento, mai OK);
 * fallimento alla prima pagina = nessun progresso (build nulla);
 * pagina malformata dopo pagine valide = parziale dichiarato.
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val dates = listOf("2026-12-18")
    val page1 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    // Rete alla pagina 2: parziale con la build della pagina 1.
    val partial = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(null, null)), dates)
    check(partial.partial && partial.failedPage == 2) { "parziale flag/pagina: $partial" }
    check(partial.state == GoogleHealthRawReadState.NETWORK_ERROR) { "parziale stato reale: ${partial.state}" }
    check(partial.build != null && partial.pagesUsed == 1) { "parziale build/pagine: $partial" }
    val steps = partial.build!!.outcome.mapping.records.first { it.parameterCode == "steps" }
    check(steps.valueNumeric == 24110.0) { "parziale steps pagina 1: $steps" }
    check(partial.summary.contains("PARZIALE") && partial.summary.contains("pagina 2")) { "parziale testo: ${partial.summary}" }
    check(!partial.sourceConnectedDeclared) { "parziale fonte mai collegata" }

    // 403 alla pagina 2: parziale dichiarato, stato RLS conservato.
    val denied = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(403, """{"code":"42501"}""")), dates)
    check(denied.partial && denied.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS && denied.build != null) { "403 parziale: $denied" }

    // Fallimento alla PRIMA pagina: nessun progresso, comportamento storico.
    val first = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(null, null)), dates)
    check(!first.partial && first.build == null && first.failedPage == null) { "prima pagina: $first" }
    check(!first.summary.contains("PARZIALE")) { "prima pagina testo: ${first.summary}" }

    // Malformata alla pagina 2: parziale con stato HTTP_ERROR.
    val malformed = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(200, """{"non":"array"}""")), dates)
    check(malformed.partial && malformed.state == GoogleHealthRawReadState.HTTP_ERROR && malformed.build != null) { "malformata parziale: $malformed" }

    // Giro completo invariato: mai parziale.
    val ok = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1)), dates)
    check(ok.state == GoogleHealthRawReadState.OK && !ok.partial && ok.failedPage == null) { "giro ok invariato: $ok" }

    println("RawPartial416Check OK")
}
