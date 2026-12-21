import it.evoluzione.evo4.data.googlehealth.GoogleHealthApiPlan
import it.evoluzione.evo4.data.googlehealth.GoogleHealthOAuth

/**
 * Verifica host preparazione consenso OAuth Google Health (passo 245):
 * configurazione per nomi, redirect validi solo HTTPS/loopback, URL di
 * autorizzazione con scope del piano + offline + prompt=consent + state,
 * state debole rifiutato, callback state, parsing risposta token
 * (presenze, mai valori), refresh assente dichiarato, scope mismatch,
 * stati consenso onesti con scadenza test-mode ~7 giorni.
 */
fun main() {
    // Configurazione: nomi dei mancanti, mai valori.
    check(GoogleHealthOAuth.missingConfig(null, "x", "https://e.example/cb") == listOf("GOOGLE_HEALTH_CLIENT_ID")) { "client id mancante" }
    check(GoogleHealthOAuth.missingConfig("id", "", null).size == 2) { "secret+redirect mancanti" }
    check(GoogleHealthOAuth.missingConfig("id", "s", "https://e.example/cb").isEmpty()) { "config completa" }

    // Redirect: HTTPS e loopback sì, altri schemi no.
    check(GoogleHealthOAuth.isValidRedirectUri("https://example.com/oauth")) { "https ok" }
    check(GoogleHealthOAuth.isValidRedirectUri("http://127.0.0.1:8765/cb")) { "loopback ip ok" }
    check(GoogleHealthOAuth.isValidRedirectUri("http://localhost:8765/cb")) { "loopback nome ok" }
    check(!GoogleHealthOAuth.isValidRedirectUri("http://example.com/cb")) { "http non loopback no" }
    check(!GoogleHealthOAuth.isValidRedirectUri("myapp://cb")) { "schema custom no" }
    check(!GoogleHealthOAuth.isValidRedirectUri("https://example.com/cb#frag")) { "fragment no" }

    // URL autorizzazione: parametri chiave presenti, scope = piano.
    val url = GoogleHealthOAuth.authorizationUrl("client-123", "http://127.0.0.1:8765/cb", "state-0123456789abcdef")
    check(url != null && url.startsWith(GoogleHealthOAuth.AUTH_ENDPOINT + "?")) { "url presente: $url" }
    check(url!!.contains("response_type=code")) { "response_type code" }
    check(url.contains("access_type=offline")) { "offline per refresh token" }
    check(url.contains("prompt=consent")) { "prompt consent" }
    check(url.contains("state=state-0123456789abcdef")) { "state presente" }
    for (scope in GoogleHealthApiPlan.SCOPES) {
        val encScope = scope.replace(":", "%3A").replace("/", "%2F")
        check(url.contains(encScope)) { "scope in url: $scope" }
    }
    // Rifiuti: client vuoto, redirect non valido, state debole.
    check(GoogleHealthOAuth.authorizationUrl("", "https://e.example/cb", "state-0123456789abcdef") == null) { "client vuoto -> null" }
    check(GoogleHealthOAuth.authorizationUrl("id", "http://example.com/cb", "state-0123456789abcdef") == null) { "redirect invalido -> null" }
    check(GoogleHealthOAuth.authorizationUrl("id", "https://e.example/cb", "corto") == null) { "state debole -> null" }

    // Callback state.
    check(GoogleHealthOAuth.isCallbackStateValid("state-0123456789abcdef", "state-0123456789abcdef")) { "state uguale ok" }
    check(!GoogleHealthOAuth.isCallbackStateValid("state-0123456789abcdef", "altro-state-0123456")) { "state diverso no" }
    check(!GoogleHealthOAuth.isCallbackStateValid(null, "state-0123456789abcdef")) { "state atteso nullo no" }

    // Risposta token completa: utilizzabile dal fetcher.
    val scopesJoined = GoogleHealthApiPlan.SCOPES.joinToString(" ")
    val full = GoogleHealthOAuth.parseTokenResponse(
        """{"access_token":"ya29.segreto","expires_in":3599,"refresh_token":"1//segreto","scope":"$scopesJoined","token_type":"Bearer"}"""
    )
    check(full.accessTokenPresent && full.refreshTokenPresent && full.expiresInSeconds == 3599L) { "token completo: $full" }
    check(full.grantedScopes == GoogleHealthApiPlan.SCOPES.sorted()) { "scope concessi = piano" }
    check(GoogleHealthOAuth.isUsableForFetcher(full)) { "utilizzabile dal fetcher" }
    check(!full.toString().contains("ya29") && !full.toString().contains("1//")) { "valori token mai nei testi" }

    // Refresh assente: dichiarato, non utilizzabile.
    val noRefresh = GoogleHealthOAuth.parseTokenResponse(
        """{"access_token":"ya29.x","expires_in":3600,"scope":"$scopesJoined","token_type":"Bearer"}"""
    )
    check(!noRefresh.refreshTokenPresent && !GoogleHealthOAuth.isUsableForFetcher(noRefresh)) { "senza refresh non utilizzabile" }

    // Scope parziali: mismatch dichiarato.
    val partial = GoogleHealthOAuth.parseTokenResponse(
        """{"access_token":"ya29.x","expires_in":3600,"refresh_token":"r","scope":"${GoogleHealthApiPlan.SCOPES[0]}","token_type":"Bearer"}"""
    )
    check(GoogleHealthOAuth.scopeMismatch(partial.grantedScopes).size == 2) { "mismatch 2 scope mancanti" }
    check(!GoogleHealthOAuth.isUsableForFetcher(partial)) { "scope parziali non utilizzabili" }

    // Errori dichiarati: error Google, niente access_token, non-Bearer, malformata.
    for (bad in listOf(
        """{"error":"invalid_grant","error_description":"x"}""",
        """{"expires_in":3600,"token_type":"Bearer"}""",
        """{"access_token":"a","expires_in":3600,"token_type":"Basic"}""",
        """{"access_token":"a","expires_in":0,"token_type":"Bearer"}""",
        "non-json",
    )) {
        var threw = false
        try { GoogleHealthOAuth.parseTokenResponse(bad) } catch (e: IllegalArgumentException) { threw = true }
        check(threw) { "rifiutata: $bad" }
    }

    // Stati consenso: configurazione, attesa, concesso, scaduto test-mode.
    val now = 1_800_000_000L
    check(GoogleHealthOAuth.evaluate(listOf("GOOGLE_HEALTH_CLIENT_ID"), false, null, now, true) ==
        GoogleHealthOAuth.ConsentState.NOT_CONFIGURED) { "non configurato" }
    check(GoogleHealthOAuth.evaluate(emptyList(), false, null, now, true) ==
        GoogleHealthOAuth.ConsentState.AWAITING_CONSENT) { "senza refresh = attesa" }
    check(GoogleHealthOAuth.evaluate(emptyList(), true, null, now, true) ==
        GoogleHealthOAuth.ConsentState.AWAITING_CONSENT) { "mai verificato = attesa onesta" }
    check(GoogleHealthOAuth.evaluate(emptyList(), true, now - 3600, now, true) ==
        GoogleHealthOAuth.ConsentState.GRANTED) { "verificato recente = concesso" }
    check(GoogleHealthOAuth.evaluate(emptyList(), true, now - GoogleHealthOAuth.TEST_MODE_REFRESH_TTL_SECONDS - 1, now, true) ==
        GoogleHealthOAuth.ConsentState.EXPIRED_DECLARED) { "oltre 7 giorni test-mode = scaduto dichiarato" }
    check(GoogleHealthOAuth.evaluate(emptyList(), true, now - GoogleHealthOAuth.TEST_MODE_REFRESH_TTL_SECONDS - 1, now, false) ==
        GoogleHealthOAuth.ConsentState.GRANTED) { "fuori test-mode la scadenza 7gg non si applica" }
    check(GoogleHealthOAuth.statusText(GoogleHealthOAuth.ConsentState.EXPIRED_DECLARED).contains("scaduto")) { "testo scaduto" }

    println("GoogleHealthOAuthCheck OK: config per nomi, redirect HTTPS/loopback, URL offline+consent+state con 3 scope del piano, callback state, token parsing (refresh assente/scope parziali dichiarati, valori mai esposti), stati consenso con scadenza test-mode")
}
