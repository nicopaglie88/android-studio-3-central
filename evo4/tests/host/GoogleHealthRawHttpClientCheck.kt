import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHttpClient
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageFetcher
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPageOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState

/**
 * Verifica host client lettura grezzi (passo 249): paginazione del
 * client guidata dagli URL REALI costruiti da GoogleHealthRawTransport
 * (offset/limit letti dalla query), servita da un fetcher falso che
 * risponde come PostgREST sulle stesse righe reali 2026-12-18 dei
 * passi 246-248: 2 pagine (pageSize=2, 3 righe), steps 24110 senza
 * raddoppio, peso 82,4; 403 dichiarato RLS senza build; gate chiave
 * con ZERO richieste al fetcher.
 *
 * Limite dichiarato: l'esecuzione HTTP vera (HttpURLConnection) NON
 * e' provabile nella sandbox di sviluppo — connessioni TCP dirette
 * bloccate dall'ambiente (verificato il 2026-12-22: anche un server
 * HTTP locale nella stessa JVM riceve la risposta di blocco del
 * proxy, «Invalid Http response»). Qui si prova la logica di
 * paginazione/integrazione; il trasporto socket resta da collaudare
 * su Android/dispositivo, come dichiarato nel client.
 */
fun main() {
    val rowS1 = """{"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowS2 = """{"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val rowW1 = """{"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}"""
    val allRows = listOf(rowS1, rowS2, rowW1)
    var requests = 0
    var deny = false
    val seenUrls = mutableListOf<String>()

    // Fetcher falso «PostgREST»: legge offset/limit dall'URL costruito dal trasporto.
    val fake = GoogleHealthRawPageFetcher { request ->
        requests++
        seenUrls += request.url
        check(request.headers["apikey"] == "CHIAVE-DI-PROVA") { "header apikey: ${request.headers}" }
        if (deny) {
            GoogleHealthRawPageOutcome(403, """{"code":"42501","message":"permission denied"}""")
        } else {
            val params = request.url.substringAfter('?').split("&").mapNotNull {
                val i = it.indexOf('='); if (i < 0) null else it.substring(0, i) to it.substring(i + 1)
            }.toMap()
            val offset = params["offset"]?.toInt() ?: 0
            val limit = params["limit"]?.toInt() ?: allRows.size
            val page = allRows.drop(offset).take(limit)
            GoogleHealthRawPageOutcome(200, page.joinToString(",", "[", "]"))
        }
    }

    val dates = listOf("2026-12-18")
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")

    // Giro paginato: 2 pagine, end-to-end come passi 246-248.
    val client = GoogleHealthRawHttpClient(cfg, pageSize = 2, pageFetcher = fake)
    val ok = client.read(dates)
    check(ok.state == GoogleHealthRawReadState.OK && ok.pagesUsed == 2 && !ok.truncated) { "giro client: $ok" }
    check(requests == 2) { "richieste paginazione: $requests" }
    check(seenUrls[0].contains("offset=0") && seenUrls[1].contains("offset=2")) { "URL paginazione: $seenUrls" }
    check(seenUrls.all { it.contains("/google_health_raw?select=data_type,point_key,payload,fetched_at") }) { "URL tabella: $seenUrls" }
    val byCode = ok.build!!.outcome.mapping.records.associateBy { it.parameterCode }
    check(byCode.getValue("steps").valueNumeric == 24110.0) { "steps client: ${byCode["steps"]}" }
    check(byCode.getValue("weight_kg").valueNumeric == 82.4) { "peso client: ${byCode["weight_kg"]}" }
    check(!ok.sourceConnectedDeclared) { "fonte mai dichiarata collegata da un giro" }

    // 403: rifiuto RLS dichiarato, nessuna build, paginazione ferma alla prima pagina.
    deny = true
    val beforeDeny = requests
    val denied = client.read(dates)
    check(denied.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS && denied.build == null) { "403 client: $denied" }
    check(requests == beforeDeny + 1) { "paginazione fermata al 403: $requests" }
    deny = false

    // Gate chiave: nessuna richiesta parte, stato NOT_CONFIGURED.
    val before = requests
    val noKey = GoogleHealthRawHttpClient(GoogleHealthRawReadConfig(), pageSize = 2, pageFetcher = fake).read(dates)
    check(noKey.state == GoogleHealthRawReadState.NOT_CONFIGURED) { "gate chiave client: $noKey" }
    check(requests == before) { "richieste senza chiave: $requests vs $before" }

    println("GoogleHealthRawHttpClientCheck OK: paginazione guidata da URL reali (offset 0->2, 2 pagine), steps 24110/peso 82,4, 403 RLS dichiarato con stop paginazione, gate chiave con zero richieste; HTTP vero non provabile in sandbox (TCP bloccato), dichiarato")
}
