import it.evoluzione.evo4.data.remote.*

/** Lotto 497: segnalino «Aggiorna» on-demand su Neon (refresh_requests) — costruzione richiesta, parsing, stati onesti. */
fun main() {
    fun check(cond: Boolean, msg: () -> String) { if (!cond) throw AssertionError(msg()) }

    val cfg = SupabaseRestConfig(bearerToken = "JWT-TEST")
    val noSession = SupabaseRestConfig()

    // Famiglie ammesse dal CHECK lato server.
    check(RefreshRequestLogic.isFamilyAllowed("google")) { "google ammessa" }
    check(RefreshRequestLogic.isFamilyAllowed("zepp")) { "zepp ammessa" }
    check(RefreshRequestLogic.isFamilyAllowed("both")) { "both ammessa" }
    check(!RefreshRequestLogic.isFamilyAllowed("all")) { "all rifiutata" }
    check(RefreshRequestLogic.requestBody(RefreshRequestFamily.BOTH) == "{\"family\":\"both\"}") { "corpo both esatto" }

    // POST: senza JWT nessuna richiesta parte (NO_SESSION a monte).
    check(RefreshRequestLogic.buildCreateRequest(noSession, RefreshRequestFamily.BOTH) == null) { "senza JWT nessuna POST" }
    val post = RefreshRequestLogic.buildCreateRequest(cfg, RefreshRequestFamily.BOTH)!!
    check(post.method == "POST") { "metodo POST" }
    check(post.url == "$NEON_DATA_API_URL/refresh_requests") { "URL tabella: ${post.url}" }
    check(post.headers["Authorization"] == "Bearer JWT-TEST") { "Bearer col JWT" }
    check(post.headers["Accept-Profile"] == "evoluzione" && post.headers["Content-Profile"] == "evoluzione") { "profili evoluzione" }
    check(post.headers["Prefer"] == "return=representation") { "Prefer representation" }
    check(post.body == "{\"family\":\"both\"}") { "corpo POST" }
    check(!post.url.contains("JWT")) { "token mai in URL" }

    // GET di stato: id invalido o senza JWT = null.
    check(RefreshRequestLogic.buildStatusRequest(cfg, 0) == null) { "id 0 rifiutato" }
    check(RefreshRequestLogic.buildStatusRequest(noSession, 3) == null) { "GET senza JWT nulla" }
    val get = RefreshRequestLogic.buildStatusRequest(cfg, 7)!!
    check(get.method == "GET" && get.url.contains("id=eq.7")) { "GET per id: ${get.url}" }

    // Parsing della riga creata (return=representation).
    val created = RefreshRequestLogic.parseRecord(
        "[{\"id\":7,\"family\":\"both\",\"status\":\"pending\",\"requested_at\":\"2026-12-24T17:30:00Z\",\"handled_at\":null}]")
    check(created != null && created.id == 7L && created.family == "both") { "record creato: $created" }
    check(created!!.status == RefreshRequestStatus.PENDING && created.handledAt == null) { "pending senza handled_at" }
    val done = RefreshRequestLogic.parseRecord(
        "[{\"id\":7,\"family\":\"both\",\"status\":\"done\",\"requested_at\":\"2026-12-24T17:30:00Z\",\"handled_at\":\"2026-12-24T17:36:00Z\"}]")
    check(done!!.status == RefreshRequestStatus.DONE && done.handledAt == "2026-12-24T17:36:00Z") { "done con handled_at" }
    check(RefreshRequestLogic.parseRecord("") == null) { "vuoto = null" }
    check(RefreshRequestLogic.parseRecord("[{\"family\":\"both\"}]") == null) { "senza id = null, mai inventato" }
    check(RefreshRequestLogic.statusFromWire("boh") == RefreshRequestStatus.UNKNOWN) { "stato ignoto = UNKNOWN" }

    // Esiti di invio: solo 2xx con record = REGISTERED.
    val ok = RefreshRequestLogic.sendResult(201, "[{\"id\":9,\"family\":\"both\",\"status\":\"pending\",\"requested_at\":\"2026-12-24T17:30:00Z\"}]")
    check(ok.outcome == RefreshSignalSendOutcome.REGISTERED && ok.request?.id == 9L) { "201 con record = REGISTERED" }
    check(RefreshRequestLogic.sendResult(500, "err").outcome == RefreshSignalSendOutcome.NETWORK_ERROR) { "500 = NETWORK_ERROR" }
    check(RefreshRequestLogic.sendResult(null, null).outcome == RefreshSignalSendOutcome.NETWORK_ERROR) { "rete assente = NETWORK_ERROR" }
    check(RefreshRequestLogic.sendResult(201, "").outcome == RefreshSignalSendOutcome.NETWORK_ERROR) { "201 senza record = NETWORK_ERROR, mai REGISTERED presunto" }

    // Client con poster falso: NO_SESSION senza JWT, REGISTERED con JWT.
    var calls = 0
    val poster = NeonHttpPoster { _ ->
        calls++
        Triple(201, "[{\"id\":11,\"family\":\"both\",\"status\":\"pending\",\"requested_at\":\"2026-12-24T17:30:00Z\"}]", emptyMap())
    }
    val clientNo = RefreshRequestHttpClient({ noSession }, poster)
    check(clientNo.send(RefreshRequestFamily.BOTH).outcome == RefreshSignalSendOutcome.NO_SESSION && calls == 0) { "client senza sessione: nessuna chiamata" }
    val clientOk = RefreshRequestHttpClient({ cfg }, poster)
    val sent = clientOk.send(RefreshRequestFamily.BOTH)
    check(sent.outcome == RefreshSignalSendOutcome.REGISTERED && sent.request?.id == 11L && calls == 1) { "client con sessione: REGISTERED" }
    check(clientOk.status(11)?.status == RefreshRequestStatus.PENDING) { "rilettura stato pending" }

    // Testi onesti: pending non dice «aggiornato»; done dice «quando letti in app».
    val pendingText = RefreshRequestLogic.statusText(created)
    check(pendingText.contains("Non ancora aggiornato")) { "pending onesto: $pendingText" }
    val doneText = RefreshRequestLogic.statusText(done)
    check(doneText.contains("quando vengono letti in app")) { "done onesto: $doneText" }
    check(RefreshRequestLogic.NO_SESSION_TEXT.contains("NON registrata")) { "testo NO_SESSION dichiara il non-invio" }

    println("RefreshRequest497Check OK: POST/GET refresh_requests con JWT e profili evoluzione, senza JWT nessuna richiesta, parsing pending/done/failed/unknown, solo 2xx+record = REGISTERED, client NO_SESSION senza chiamate, testi mai «aggiornato» presunto")
}
