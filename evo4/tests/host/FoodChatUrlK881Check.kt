import it.evoluzione.evo4.data.remote.FoodChatUrlHttpClient
import it.evoluzione.evo4.data.remote.FoodChatUrlLogic
import it.evoluzione.evo4.data.remote.FoodChatUrlOutcome
import it.evoluzione.evo4.data.remote.NeonHttpPoster
import it.evoluzione.evo4.data.remote.NeonHttpRequest

/** Lotto 881 (K8 forma primaria): URL chat pasti SOLO via Worker.
 * Il bersaglio nei casi di prova e' un URL fittizio di forma valida:
 * quello vero vive solo lato server e non compare in questo repo. */
fun main() {
    // Richiesta: senza JWT nessuna richiesta; con JWT endpoint+Bearer, nessun corpo.
    check(FoodChatUrlLogic.buildRequest("") == null) { "senza JWT nessuna richiesta" }
    check(FoodChatUrlLogic.buildRequest("   ") == null) { "JWT vuoto nessuna richiesta" }
    val req = FoodChatUrlLogic.buildRequest("JWT-TEST")!!
    check(req.method == "POST") { req.method }
    check(req.url == "https://evo-canale.nicopaglie.workers.dev/diario/chat-url") { req.url }
    check(req.headers["Authorization"] == "Bearer JWT-TEST") { req.headers.toString() }
    check(req.body == null) { "nessun corpo: ${req.body}" }
    check(!req.url.contains("JWT")) { "JWT mai in URL" }

    // Parse: URL solo a 200 con url https; ogni altro esito null.
    val fake = "https://chatgpt.com/c/FAKE"
    check(FoodChatUrlLogic.parseResponse(200, """{"url":"$fake"}""") == fake) { "200 con url" }
    check(FoodChatUrlLogic.parseResponse(401, """{"error":"jwt_non_valido"}""") == null) { "401 null" }
    check(FoodChatUrlLogic.parseResponse(500, """{"url":"$fake"}""") == null) { "500 mai URL" }
    check(FoodChatUrlLogic.parseResponse(200, """{"ok":true}""") == null) { "200 senza url null" }
    check(FoodChatUrlLogic.parseResponse(200, """{"url":"http://chatgpt.com/x"}""") == null) { "non-https null" }
    check(FoodChatUrlLogic.parseResponse(200, null) == null) { "corpo nullo null" }
    check(FoodChatUrlLogic.parseResponse(null, """{"url":"$fake"}""") == null) { "status nullo null" }

    // Client: NO_SESSION senza JWT (nessuna chiamata al poster), OK con URL, rete assente onesta.
    var posterCalls = 0
    val noSession = FoodChatUrlHttpClient({ null }, NeonHttpPoster { posterCalls++; Triple(200, """{"url":"$fake"}""", emptyMap()) })
    check(noSession.fetchUrl().outcome == FoodChatUrlOutcome.NO_SESSION) { "NO_SESSION" }
    check(posterCalls == 0) { "poster non chiamato senza JWT: $posterCalls" }
    val ok = FoodChatUrlHttpClient({ "JWT-TEST" }, NeonHttpPoster { Triple(200, """{"url":"$fake"}""", emptyMap()) })
    val okCall = ok.fetchUrl()
    check(okCall.outcome == FoodChatUrlOutcome.OK && okCall.url == fake) { "OK: $okCall" }
    val rete = FoodChatUrlHttpClient({ "JWT-TEST" }, NeonHttpPoster { Triple(null, null, emptyMap()) })
    check(rete.fetchUrl().outcome == FoodChatUrlOutcome.NETWORK_ERROR) { "NETWORK_ERROR" }
    val rifiutato = FoodChatUrlHttpClient({ "JWT-TEST" }, NeonHttpPoster { Triple(401, """{"error":"x"}""", emptyMap()) })
    check(rifiutato.fetchUrl().outcome == FoodChatUrlOutcome.NO_URL) { "401 = NO_URL onesto" }

    println("FoodChatUrlK881Check OK: richiesta/parse/client del flusso via Worker")
}
