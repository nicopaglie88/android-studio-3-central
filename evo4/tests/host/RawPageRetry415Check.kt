import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHttpClient
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageRetry
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState

/**
 * Verifica host resilienza per-pagina della lettura grezzi (passo
 * 415): decisione pura (transitori = rete/5xx; mai 2xx/401/403/404;
 * tetto 3 tentativi; attese 1s/2s condivise col passo 365) e
 * integrazione nel client con fetcher falso: pagina che guarisce al
 * terzo tentativo = giro OK; 403 mai ritentato; rete persistente =
 * 3 tentativi e fallimento dichiarato alla pagina 1; guasto alla
 * pagina 2 = la pagina 1 NON viene riletta (progresso conservato).
 */
fun main() {
    // Decisione pura.
    check(GoogleHealthRawPageRetry.isTransient(null)) { "rete = transitorio" }
    check(GoogleHealthRawPageRetry.isTransient(500) && GoogleHealthRawPageRetry.isTransient(503)) { "5xx = transitorio" }
    check(!GoogleHealthRawPageRetry.isTransient(200) && !GoogleHealthRawPageRetry.isTransient(204)) { "2xx mai transitorio" }
    check(!GoogleHealthRawPageRetry.isTransient(401) && !GoogleHealthRawPageRetry.isTransient(403)) { "401/403 mai ritentati qui" }
    check(!GoogleHealthRawPageRetry.isTransient(404) && !GoogleHealthRawPageRetry.isTransient(400)) { "404/400 mai ritentati" }
    check(GoogleHealthRawPageRetry.shouldRetry(null, 1) && GoogleHealthRawPageRetry.shouldRetry(503, 2)) { "ritentativo entro il tetto" }
    check(!GoogleHealthRawPageRetry.shouldRetry(null, 3)) { "tetto 3 tentativi" }
    check(!GoogleHealthRawPageRetry.shouldRetry(null, 0)) { "tentativi usati da 1" }
    check(GoogleHealthRawPageRetry.MAX_ATTEMPTS == 3) { "MAX_ATTEMPTS condiviso col passo 365" }
    check(GoogleHealthRawPageRetry.retryDelayMs(1) == 1_000L && GoogleHealthRawPageRetry.retryDelayMs(2) == 2_000L) { "attese crescenti 1s/2s" }

    val rowS1 = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowS2 = """{"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val allRows = listOf(rowS1, rowS2)
    val dates = listOf("2026-12-18")
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")

    fun pageBody(request: it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRequest): GoogleHealthRawPageOutcome {
        val params = request.url.substringAfter('?').split("&").mapNotNull {
            val i = it.indexOf('='); if (i < 0) null else it.substring(0, i) to it.substring(i + 1)
        }.toMap()
        val offset = params["offset"]?.toInt() ?: 0
        val limit = params["limit"]?.toInt() ?: allRows.size
        return GoogleHealthRawPageOutcome(200, allRows.drop(offset).take(limit).joinToString(",", "[", "]"))
    }

    // Pagina 1: rete assente per 2 tentativi, poi guarisce -> giro OK in 2 pagine.
    run {
        var calls = 0
        val delays = mutableListOf<Long>()
        val flaky = GoogleHealthRawPageFetcher { request ->
            calls++
            if (calls <= 2) GoogleHealthRawPageOutcome(null, null) else pageBody(request)
        }
        val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = flaky, sleeper = { delays += it })
        val result = client.read(dates)
        check(result.state == GoogleHealthRawReadState.OK && result.build != null) { "giro guarito dai ritentativi: ${result.state}" }
        check(calls == 4) { "2 fallimenti + pagina 1 + pagina 2 vuota: $calls" }
        check(delays == listOf(1_000L, 2_000L)) { "attese registrate: $delays" }
    }

    // 403: mai ritentato, una sola richiesta, rifiuto dichiarato.
    run {
        var calls = 0
        val deny = GoogleHealthRawPageFetcher { calls++; GoogleHealthRawPageOutcome(403, """{"code":"42501"}""") }
        val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = deny, sleeper = { error("attesa su 403: mai") })
        val result = client.read(dates)
        check(result.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS) { "403 dichiarato: ${result.state}" }
        check(calls == 1) { "403 ritentato: $calls" }
    }

    // Rete persistente: 3 tentativi sulla pagina 1, fallimento dichiarato, nessuna pagina oltre.
    run {
        var calls = 0
        val down = GoogleHealthRawPageFetcher { calls++; GoogleHealthRawPageOutcome(null, null) }
        val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = down, sleeper = { })
        val result = client.read(dates)
        check(result.state == GoogleHealthRawReadState.NETWORK_ERROR && result.build == null) { "rete persistente dichiarata: ${result.state}" }
        check(calls == 3) { "tentativi pagina 1: $calls" }
        check(result.summary.contains("pagina 1")) { "pagina del fallimento dichiarata: ${result.summary}" }
    }

    // Guasto alla pagina 2: la pagina 1 non viene riletta (progresso conservato).
    run {
        var page1Calls = 0
        var page2Calls = 0
        val secondPageDown = GoogleHealthRawPageFetcher { request ->
            if (request.url.contains("offset=0")) { page1Calls++; pageBody(request) }
            else { page2Calls++; GoogleHealthRawPageOutcome(503, null) }
        }
        val client = GoogleHealthRawHttpClient(cfg, pageSize = 1, pageFetcher = secondPageDown, sleeper = { })
        val result = client.read(dates)
        check(result.state == GoogleHealthRawReadState.HTTP_ERROR && result.pagesUsed == 1) { "fallimento alla pagina 2 dichiarato: $result" }
        check(page1Calls == 1) { "pagina 1 riletta: $page1Calls" }
        check(page2Calls == 3) { "tentativi pagina 2 (5xx ritentato): $page2Calls" }
    }

    println("RawPageRetry415Check OK: transitori rete/5xx ritentati fino a 3 tentativi con attese 1s/2s, 401/403/404 mai ritentati, giro guarito dai ritentativi, progresso conservato (pagina buona mai riletta), fallimento persistente dichiarato alla sua pagina")
}
