import it.evoluzione.evo4.data.remote.*

/** Lotto 838 (E79): delega «Collega chat pasti» — costruzione richiesta, parsing esiti, testi onesti, client. */
fun main() {
    fun check(cond: Boolean, msg: () -> String) { if (!cond) throw AssertionError(msg()) }

    // Richiesta: senza JWT o senza token di sessione nessuna richiesta parte.
    check(MealDelegateLogic.buildRequest(MealDelegateCredentials("", "SESS")) == null) { "senza JWT nessuna richiesta" }
    check(MealDelegateLogic.buildRequest(MealDelegateCredentials("JWT", "")) == null) { "senza sessionToken nessuna richiesta" }
    check(MealDelegateLogic.buildRequest(MealDelegateCredentials("  ", "  ")) == null) { "vuoti nessuna richiesta" }
    val req = MealDelegateLogic.buildRequest(MealDelegateCredentials("JWT-TEST", "SESS-TEST"))!!
    check(req.method == "POST") { "metodo POST" }
    check(req.url == "https://evo-canale.nicopaglie.workers.dev/diario/delega") { "URL Worker delega: ${req.url}" }
    check(req.headers["Authorization"] == "Bearer JWT-TEST") { "Bearer col JWT" }
    check(req.body!!.contains("\"jwt\":\"JWT-TEST\"")) { "corpo con jwt: ${req.body}" }
    check(req.body!!.contains("\"sessionToken\":\"SESS-TEST\"")) { "corpo con sessionToken: ${req.body}" }
    check(!req.url.contains("JWT") && !req.url.contains("SESS")) { "token mai in URL" }
    // Escape JSON dei valori: virgolette nel token non rompono il corpo.
    val esc = MealDelegateLogic.buildRequest(MealDelegateCredentials("J\"WT", "S\\S"))!!
    check(esc.body!!.contains("\"jwt\":\"J\\\"WT\"")) { "escape virgolette: ${esc.body}" }
    check(esc.body!!.contains("\"sessionToken\":\"S\\\\S\"")) { "escape backslash: ${esc.body}" }

    // Parsing: attiva solo con 200 + ok:true + delega attiva.
    val attiva = MealDelegateLogic.parseResponse(200, """{"ok":true,"delega":"attiva"}""")
    check(attiva == MealDelegateState.ATTIVA) { "attiva: $attiva" }
    check(MealDelegateLogic.statusText(attiva).contains("collegata")) { "testo attiva: ${MealDelegateLogic.statusText(attiva)}" }
    val okFalso = MealDelegateLogic.parseResponse(200, """{"ok":false,"delega":"attiva"}""")
    check(okFalso == MealDelegateState.UNKNOWN) { "ok:false mai attiva: $okFalso" }
    val altroStato = MealDelegateLogic.parseResponse(200, """{"ok":true,"delega":"in_attesa"}""")
    check(altroStato == MealDelegateState.UNKNOWN) { "delega non attiva = UNKNOWN: $altroStato" }
    // 401 = JWT non valido; 400 = dati mancanti; 500/illeggibile = UNKNOWN.
    check(MealDelegateLogic.parseResponse(401, """{"ok":false,"error":"jwt_non_valido"}""") == MealDelegateState.JWT_NON_VALIDO) { "401" }
    check(MealDelegateLogic.parseResponse(400, """{"ok":false,"error":"jwt_e_sessione_obbligatori"}""") == MealDelegateState.DATI_MANCANTI) { "400" }
    check(MealDelegateLogic.parseResponse(500, """{"ok":true,"delega":"attiva"}""") == MealDelegateState.ERRORE_CANALE) { "500 mai attiva: errore del canale (lotto 1005, E130)" }
    check(MealDelegateLogic.parseResponse(200, null) == MealDelegateState.UNKNOWN) { "corpo nullo UNKNOWN" }
    check(MealDelegateLogic.parseResponse(null, """{"ok":true,"delega":"attiva"}""") == MealDelegateState.UNKNOWN) { "status nullo UNKNOWN" }
    check(MealDelegateLogic.statusText(MealDelegateState.UNKNOWN).contains("non riconosciuta")) { "testo UNKNOWN onesto" }

    // Client con poster falso: NO_SESSION, NETWORK_ERROR, OK.
    val noCreds = MealDelegateHttpClient({ null }, NeonHttpPoster { Triple(200, """{"ok":true,"delega":"attiva"}""", emptyMap()) })
    check(noCreds.delegate().outcome == MealDelegateCallOutcome.NO_SESSION) { "client senza credenziali" }
    val vuote = MealDelegateHttpClient({ MealDelegateCredentials("", "") }, NeonHttpPoster { Triple(200, "{}", emptyMap()) })
    check(vuote.delegate().outcome == MealDelegateCallOutcome.NO_SESSION) { "client credenziali vuote" }
    val rete = MealDelegateHttpClient({ MealDelegateCredentials("J", "S") }, NeonHttpPoster { Triple(null, null, emptyMap()) })
    check(rete.delegate().outcome == MealDelegateCallOutcome.NETWORK_ERROR) { "client rete assente" }
    val okClient = MealDelegateHttpClient({ MealDelegateCredentials("J", "S") }, NeonHttpPoster { Triple(200, """{"ok":true,"delega":"attiva"}""", emptyMap()) })
    val call = okClient.delegate()
    check(call.outcome == MealDelegateCallOutcome.OK && call.state == MealDelegateState.ATTIVA) { "client OK attiva: $call" }

    println("MealDelegate838Check OK")
}
