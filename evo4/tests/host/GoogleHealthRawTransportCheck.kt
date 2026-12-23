import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport

/**
 * Verifica host trasporto lettura grezzi google_health_raw (passo 247):
 * costruzione richiesta PostgREST su schema public (niente
 * Accept-Profile evoluzione), gate chiave assente, validazione tipi/
 * finestra/pagina, paginazione con tetto dichiarato, fusione pagine
 * validata, classificazione onesta degli esiti (403 RLS atteso finche'
 * manca il percorso di lettura dedicato), e giro completo pagine ->
 * fusione -> ponte grezzi con gli stessi valori reali 2026-12-18 del
 * passo 246 (steps 24110 senza raddoppio).
 */
fun main() {
    val cfg = GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA")

    // Gate: senza chiave nessuna richiesta, stato dichiarato non leggibile.
    check(!GoogleHealthRawReadConfig().isConfigured) { "config vuota non configurata" }
    check(!GoogleHealthRawTransport.declaredReadable()) { "lettura mai dichiarata senza percorso dedicato" }
    check(GoogleHealthRawTransport.readinessText(GoogleHealthRawReadConfig()).contains("chiave per-progetto assente")) {
        "readiness senza chiave" }
    check(GoogleHealthRawTransport.readinessText(cfg).contains("nessun utente autenticato")) { "readiness con chiave senza utente onesta" }
    check(GoogleHealthRawTransport.readinessText(GoogleHealthRawReadConfig(apiKey = "CHIAVE-DI-PROVA", accessToken = "TOKEN-UTENTE")).contains("applicata e verificata")) { "readiness con utente: policy applicata e verificata, giro reale mancante (passo 353)" }
    val noKey = runCatching { GoogleHealthRawTransport.rawRowsRequest(GoogleHealthRawReadConfig()) }
    check(noKey.isFailure) { "richiesta senza chiave rifiutata" }

    // Richiesta base: tabella public, ordine stabile, pagina di default.
    val base = GoogleHealthRawTransport.rawRowsRequest(cfg)
    check(base.url.startsWith("https://vpbifqqenekvhgbdeaow.supabase.co/rest/v1/google_health_raw?select=data_type,point_key,payload,fetched_at")) {
        "url base: ${base.url}" }
    check(base.url.contains("&order=fetched_at.asc,point_key.asc") && base.url.contains("&limit=1000&offset=0")) {
        "ordine+paginazione: ${base.url}" }
    check(base.headers["apikey"] == "CHIAVE-DI-PROVA" && base.headers["Authorization"] == "Bearer CHIAVE-DI-PROVA") {
        "header chiave" }
    check("Accept-Profile" !in base.headers) { "schema public: niente Accept-Profile evoluzione" }

    // Filtri: tipi noti (incluso solo-archivio) e finestra fetched_at.
    val filtered = GoogleHealthRawTransport.rawRowsRequest(
        cfg, dataTypes = listOf("steps", "total-calories"),
        fetchedAfterIso = "2026-12-18T00:00:00Z", offset = 2000, limit = 500)
    check(filtered.url.contains("&data_type=in.(steps,total-calories)")) { "filtro tipi: ${filtered.url}" }
    check(filtered.url.contains("&fetched_at=gte.2026-12-18T00:00:00Z")) { "filtro finestra: ${filtered.url}" }
    check(filtered.url.contains("&limit=500&offset=2000")) { "pagina richiesta: ${filtered.url}" }

    // Input fuori dominio: dichiarati, mai query inventate.
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, dataTypes = listOf("passi")) }.isFailure) {
        "tipo sconosciuto rifiutato" }
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, dataTypes = emptyList()) }.isFailure) {
        "filtro vuoto rifiutato" }
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, fetchedAfterIso = "18/12/2026") }.isFailure) {
        "finestra non ISO rifiutata" }
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, limit = 0) }.isFailure) { "limite 0 rifiutato" }
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, limit = 1001) }.isFailure) { "limite > pagina rifiutato" }
    check(runCatching { GoogleHealthRawTransport.rawRowsRequest(cfg, offset = -1) }.isFailure) { "offset negativo rifiutato" }

    // Paginazione: pagina piena -> avanti; pagina corta -> fine; tetto -> troncata dichiarata.
    check(GoogleHealthRawTransport.nextOffset(1000, 0, 1000) == 1000) { "pagina piena avanza" }
    check(GoogleHealthRawTransport.nextOffset(37, 1000, 1000) == null) { "pagina corta chiude" }
    val lastOffset = (GoogleHealthRawTransport.MAX_PAGES - 1) * 1000
    check(GoogleHealthRawTransport.nextOffset(1000, lastOffset, 1000) == null) { "tetto pagine ferma" }
    check(GoogleHealthRawTransport.isTruncated(1000, lastOffset, 1000)) { "troncata al tetto dichiarata" }
    check(!GoogleHealthRawTransport.isTruncated(37, lastOffset, 1000)) { "pagina corta al tetto non troncata" }

    // Classificazione esiti: 2xx ok (null), 403 = RLS atteso, 404 tabella, rete distinta.
    check(GoogleHealthRawTransport.classifyHttp(200, "[]") == null) { "200 nessun fallimento" }
    val denied = GoogleHealthRawTransport.classifyHttp(403, "{\"code\":\"42501\"}")
    check(denied?.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS && denied.detail.contains("service role")) {
        "403 classificato RLS: $denied" }
    check(GoogleHealthRawTransport.classifyHttp(401, null)?.state == GoogleHealthRawReadState.ACCESS_DENIED_RLS) {
        "401 classificato RLS" }
    check(GoogleHealthRawTransport.classifyHttp(404, null)?.state == GoogleHealthRawReadState.TABLE_MISSING) {
        "404 tabella mancante" }
    check(GoogleHealthRawTransport.classifyHttp(null, null)?.state == GoogleHealthRawReadState.NETWORK_ERROR) {
        "rete distinta da archivio vuoto" }
    check(GoogleHealthRawTransport.classifyHttp(500, "boom")?.state == GoogleHealthRawReadState.HTTP_ERROR) {
        "500 errore http" }

    // Fusione pagine: vuote ignorate, malformata = fallimento dichiarato.
    check(GoogleHealthRawTransport.mergePages(listOf("[]", "[]")) == "[]") { "pagine vuote" }
    check(runCatching { GoogleHealthRawTransport.mergePages(listOf("{\"non\":\"array\"}")) }.isFailure) {
        "pagina non-array rifiutata" }

    // Giro completo: due pagine (steps duplicato incluso) -> fusione -> ponte -> stessi record del passo 246.
    val page1 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T22:00:00Z"},
      {"data_type":"steps","point_key":"id:s2","payload":{"steps":{"interval":{"startTime":"2026-12-18T15:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":16}}},"count":"10110"}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val page2 = """[
      {"data_type":"steps","point_key":"id:s1","payload":{"steps":{"interval":{"startTime":"2026-12-18T07:00:00Z","startUtcOffset":"3600s","civilStartTime":{"date":{"year":2026,"month":12,"day":18},"time":{"hours":8}}},"count":"14000"}},"fetched_at":"2026-12-18T23:00:00Z"},
      {"data_type":"weight","point_key":"id:w1","payload":{"weight":{"sampleTime":{"physicalTime":"2026-12-18T06:30:00Z","utcOffset":"3600s","civilTime":{"date":{"year":2026,"month":12,"day":18}}},"weightGrams":82400}},"fetched_at":"2026-12-18T22:00:00Z"}
    ]"""
    val merged = GoogleHealthRawTransport.mergePages(listOf(page1, page2))
    val build = GoogleHealthRawImport.build(merged, listOf("2026-12-18"))
    val byCode = build.outcome.mapping.records.associateBy { it.parameterCode }
    check(byCode.getValue("steps").valueNumeric == 24110.0) { "steps da pagine fuse senza raddoppio: ${byCode["steps"]}" }
    check(byCode.getValue("weight_kg").valueNumeric == 82.4) { "peso da pagine fuse: ${byCode["weight_kg"]}" }
    check(build.duplicatesDropped == 1) { "duplicato tra pagine contato: ${build.duplicatesDropped}" }

    println("GoogleHealthRawTransportCheck OK: richiesta public senza Accept-Profile, gate chiave, validazioni dichiarate, paginazione con tetto, 403 RLS classificato, fusione pagine validata, end-to-end pagine->record (steps 24110, peso 82,4)")
}
