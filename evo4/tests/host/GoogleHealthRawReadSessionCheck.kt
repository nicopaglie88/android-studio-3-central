import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadSession
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState

/**
 * Verifica host sessione lettura grezzi (passo 248): gate chiave,
 * fallimento HTTP su pagina successiva dichiarato (mai archivio
 * vuoto), pagina malformata dichiarata, giro riuscito end-to-end
 * con gli stessi valori reali 2026-12-18 dei passi 246-247
 * (steps 24110 senza raddoppio, peso 82,4), fonte mai dichiarata
 * collegata da un giro di lettura.
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")
    val dates = listOf("2026-12-18")
    val page1 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val page2 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T23:00:00Z"},
      {"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""

    // Gate: senza chiave il giro non parte, pagine ignorate.
    val noKey = GoogleHealthRawReadSession.evaluate(
        GoogleHealthRawReadConfig(), listOf(GoogleHealthRawPageOutcome(200, page1)), dates)
    check(noKey.state == GoogleHealthRawReadState.NOT_CONFIGURED && noKey.build == null) { "gate chiave: $noKey" }
    check(noKey.summary.contains("chiave per-progetto assente")) { "gate testo: ${noKey.summary}" }

    // Nessuna pagina: rete dichiarata, non archivio vuoto.
    val noPages = GoogleHealthRawReadSession.evaluate(cfg, emptyList(), dates)
    check(noPages.state == GoogleHealthRawReadState.NETWORK_ERROR && noPages.build == null) { "zero pagine: $noPages" }

    // 403 sulla seconda pagina: giro fallito RLS, pagina dichiarata.
    // Passo 416: la pagina 1 valida resta come progresso PARZIALE
    // (build presente, stato resta il fallimento, mai OK).
    val denied = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(403, """{"code":"42501"}""")), dates)
    check(denied.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS && denied.partial && denied.build != null) { "403 pagina 2: $denied" }
    check(denied.summary.contains("pagina 2") && denied.summary.contains("service role")) { "403 testo: ${denied.summary}" }
    check(denied.pagesUsed == 1) { "pagine prima del fallimento: ${denied.pagesUsed}" }

    // Pagina malformata: fallimento dichiarato.
    val malformed = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, """{"non":"array"}""")), dates)
    check(malformed.state == GoogleHealthRawReadState.HTTP_ERROR && malformed.build == null) { "malformata: $malformed" }
    check(malformed.summary.contains("malformata")) { "malformata testo: ${malformed.summary}" }

    // Giro riuscito: stessi record dei passi 246-247, persistenza non eseguita dichiarata.
    val ok = GoogleHealthRawReadSession.evaluate(cfg, listOf(
        GoogleHealthRawPageOutcome(200, page1),
        GoogleHealthRawPageOutcome(200, page2)), dates)
    check(ok.state == GoogleHealthRawReadState.OK && ok.failure == null && !ok.truncated) { "giro ok: $ok" }
    check(ok.pagesUsed == 2 && !ok.sourceConnectedDeclared) { "pagine/fonte non collegata: $ok" }
    val byCode = ok.build!!.outcome.mapping.records.associateBy { it.parameterCode }
    check(byCode.getValue("steps").valueNumeric == 24110.0) { "steps sessione: ${byCode["steps"]}" }
    check(byCode.getValue("weight_kg").valueNumeric == 82.4) { "peso sessione: ${byCode["weight_kg"]}" }
    check(ok.build.duplicatesDropped == 1) { "duplicato sessione: ${ok.build.duplicatesDropped}" }
    check(ok.summary.contains("persistenza non eseguita")) { "riepilogo sessione: ${ok.summary}" }

    // Archivio vuoto riuscito: dichiarato vuoto, stato OK distinto dai fallimenti.
    val empty = GoogleHealthRawReadSession.evaluate(cfg, listOf(GoogleHealthRawPageOutcome(200, "[]")), dates)
    check(empty.state == GoogleHealthRawReadState.OK && empty.build!!.rawRowsUsed == 0) { "vuoto ok: $empty" }
    check(empty.summary.contains("archivio grezzi vuoto")) { "vuoto testo: ${empty.summary}" }

    println("GoogleHealthRawReadSessionCheck OK: gate chiave, zero pagine=rete, 403 pagina 2 RLS dichiarato, malformata dichiarata, end-to-end steps 24110/peso 82,4, fonte mai dichiarata collegata")
}
