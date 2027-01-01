import it.evoluzione.evo4.data.remote.*

/** Lotto 836: Aggiorna DIRETTO via Worker evo-canale — costruzione richiesta, parsing stati, testi onesti, polling. */
fun main() {
    fun check(cond: Boolean, msg: () -> String) { if (!cond) throw AssertionError(msg()) }

    // Richiesta: senza JWT nessuna richiesta parte.
    check(DirectRefreshLogic.buildRequest("") == null) { "senza JWT nessuna richiesta" }
    check(DirectRefreshLogic.buildRequest("   ") == null) { "JWT vuoto nessuna richiesta" }
    val req = DirectRefreshLogic.buildRequest("JWT-TEST")!!
    check(req.method == "POST") { "metodo POST" }
    check(req.url == "https://evo-canale.nicopaglie.workers.dev/aggiorna-ora") { "URL Worker: ${req.url}" }
    check(req.headers["Authorization"] == "Bearer JWT-TEST") { "Bearer col JWT" }
    check(req.body == null) { "nessun corpo" }
    check(!req.url.contains("JWT")) { "token mai in URL" }

    // Parsing: in_corso con avanzamento.
    val corso = DirectRefreshLogic.parseResponse(200,
        """{"stato":"in_corso","fase":"google","tipi_fatti":3,"tipi_totali":18,"punti":5200,"durata_ms":9000}""")
    check(corso.state == DirectRefreshState.IN_CORSO) { "in_corso: $corso" }
    check(corso.fase == "google" && corso.tipiFatti == 3L && corso.tipiTotali == 18L) { "avanzamento tipi: $corso" }
    check(corso.punti == 5200L && corso.durataMs == 9000L) { "punti/durata: $corso" }
    check(DirectRefreshLogic.shouldPollAgain(corso.state)) { "in_corso si richiama" }

    // Finale: aggiornato.
    val ok = DirectRefreshLogic.parseResponse(200,
        """{"stato":"aggiornato","fase":"fatto","tipi_fatti":18,"tipi_totali":18,"punti":11831,"durata_ms":23000}""")
    check(ok.state == DirectRefreshState.AGGIORNATO) { "aggiornato: $ok" }
    check(!DirectRefreshLogic.shouldPollAgain(ok.state)) { "aggiornato terminale" }
    check(DirectRefreshLogic.statusText(ok).contains("11831")) { "testo aggiornato coi punti: ${DirectRefreshLogic.statusText(ok)}" }

    // Finale: parziale dichiarato, mai aggiornato pieno.
    val parz = DirectRefreshLogic.parseResponse(200,
        """{"stato":"aggiornato_parziale","fase":"fatto","tipi_fatti":15,"tipi_totali":18,"punti":9000,"durata_ms":25000}""")
    check(parz.state == DirectRefreshState.AGGIORNATO_PARZIALE) { "parziale: $parz" }
    check(DirectRefreshLogic.statusText(parz).contains("in parte")) { "testo parziale onesto: ${DirectRefreshLogic.statusText(parz)}" }

    // Auth: stato errore_auth nel corpo e HTTP 401 valgono lo stesso esito.
    val authBody = DirectRefreshLogic.parseResponse(200, """{"stato":"errore_auth"}""")
    check(authBody.state == DirectRefreshState.ERRORE_AUTH) { "errore_auth da corpo: $authBody" }
    val auth401 = DirectRefreshLogic.parseResponse(401, """{"errore":"jwt"}""")
    check(auth401.state == DirectRefreshState.ERRORE_AUTH) { "401 = ERRORE_AUTH: $auth401" }
    check(!DirectRefreshLogic.shouldPollAgain(auth401.state)) { "auth terminale" }

    // Sconosciuto/illeggibile: UNKNOWN, mai aggiornato presunto, polling fermo.
    val boh = DirectRefreshLogic.parseResponse(200, """{"stato":"boh"}""")
    check(boh.state == DirectRefreshState.UNKNOWN) { "stato ignoto = UNKNOWN: $boh" }
    val vuoto = DirectRefreshLogic.parseResponse(200, null)
    check(vuoto.state == DirectRefreshState.UNKNOWN) { "corpo vuoto = UNKNOWN: $vuoto" }
    // Lotto 1004 (E129): il 500 resta «mai aggiornato» ma si classifica
    // ERRORE_CANALE (errore del canale riconosciuto), non piu' UNKNOWN.
    val err500 = DirectRefreshLogic.parseResponse(500, """{"stato":"aggiornato"}""")
    check(err500.state == DirectRefreshState.ERRORE_CANALE) { "500 mai aggiornato, errore canale: $err500" }
    check(!DirectRefreshLogic.shouldPollAgain(DirectRefreshState.UNKNOWN)) { "UNKNOWN terminale" }

    // Client con poster falso: NO_SESSION senza JWT, NETWORK_ERROR a rete assente, OK con risposta vera.
    val noSession = DirectRefreshHttpClient({ NeonRestConfig() }, NeonHttpPoster { Triple(200, """{"stato":"aggiornato","punti":1}""", emptyMap()) })
    check(noSession.poll().outcome == DirectRefreshCallOutcome.NO_SESSION) { "client senza sessione" }
    val reteAssente = DirectRefreshHttpClient({ NeonRestConfig(bearerToken = "JWT-TEST") }, NeonHttpPoster { Triple(null, null, emptyMap()) })
    check(reteAssente.poll().outcome == DirectRefreshCallOutcome.NETWORK_ERROR) { "client rete assente" }
    val clientOk = DirectRefreshHttpClient({ NeonRestConfig(bearerToken = "JWT-TEST") }, NeonHttpPoster { Triple(200, """{"stato":"in_corso","fase":"zepp"}""", emptyMap()) })
    val callOk = clientOk.poll()
    check(callOk.outcome == DirectRefreshCallOutcome.OK && callOk.status?.state == DirectRefreshState.IN_CORSO) { "client OK in_corso: $callOk" }

    println("DirectRefresh836Check OK")
}
