package it.evoluzione.evo4.data.googlehealth

/**
 * Preparazione consenso OAuth 2.0 Google Health (passo 245, lato puro:
 * nessuna rete, nessun segreto in codice, nessun consenso concesso qui).
 *
 * Lotto di PREPARAZIONE del collegamento (canale 1, ARCHITETTURA DATI):
 * quando Nicola fara' l'intervento specifico UNA volta, il flusso sara':
 * URL di autorizzazione costruito da [authorizationUrl] con il client
 * del progetto Google Cloud «Sonda Fitbit» (gia' esistente, test-mode)
 * -> consenso di Nicola nel browser Google -> codice -> scambio lato
 * server (fetcher Supabase) -> refresh token salvato SOLO come Function
 * secret. Questo file rende quel flusso verificabile su host PRIMA:
 * parametri corretti, validazione della risposta token, stati onesti.
 *
 * Regole:
 * - clientId/clientSecret/redirectUri sono PARAMETRI: mai valori reali
 *   in codice, repo o chat (segreti solo Function secrets, passo 244);
 * - scope richiesti = SOLO [GoogleHealthApiPlan.SCOPES] (readonly,
 *   Restricted), access_type=offline e prompt=consent: senza, Google
 *   potrebbe non restituire un refresh token e il fetcher 24/7 non
 *   potrebbe lavorare a telefono spento;
 * - state obbligatorio e sostanziale (>=16 caratteri): il callback con
 *   state diverso va rifiutato (protezione CSRF del flusso);
 * - redirectUri accettati: HTTPS, oppure loopback http://127.0.0.1 /
 *   http://localhost (flusso desktop/loopback del progetto di test);
 *   altri schemi = null, mai URL inventate;
 * - risposta token: access_token obbligatorio, token_type Bearer,
 *   expires_in > 0; refresh_token ASSENTE e' un esito dichiarato
 *   (Google lo restituisce solo al primo consenso o con prompt=consent),
 *   mai un consenso «completo» presunto; scope restituiti diversi dai
 *   richiesti = mismatch dichiarato via [scopeMismatch];
 * - in test-mode il refresh token scade in ~7 giorni: [evaluate] con
 *   eta' oltre [TEST_MODE_REFRESH_TTL_SECONDS] dichiara SCADUTO, mai
 *   collegato; uno stato passato non prova il consenso di oggi.
 */
object GoogleHealthOAuth {
    const val AUTH_ENDPOINT: String = "https://accounts.google.com/o/oauth2/v2/auth"
    const val TOKEN_ENDPOINT: String = "https://oauth2.googleapis.com/token"
    const val TEST_MODE_REFRESH_TTL_SECONDS: Long = 7L * 24 * 3600

    enum class ConsentState { NOT_CONFIGURED, AWAITING_CONSENT, GRANTED, EXPIRED_DECLARED }

    /** Esito parsing risposta token: token mai loggati ne' inclusi nei testi. */
    data class TokenResponse(
        val accessTokenPresent: Boolean,
        val refreshTokenPresent: Boolean,
        val expiresInSeconds: Long,
        val grantedScopes: List<String>,
    )

    /** Campi di configurazione mancanti, per NOME (mai per valore). */
    fun missingConfig(clientId: String?, clientSecret: String?, redirectUri: String?): List<String> =
        listOfNotNull(
            if (clientId.isNullOrBlank()) "GOOGLE_HEALTH_CLIENT_ID" else null,
            if (clientSecret.isNullOrBlank()) "GOOGLE_HEALTH_CLIENT_SECRET" else null,
            if (redirectUri.isNullOrBlank()) "GOOGLE_HEALTH_REDIRECT_URI" else null,
        )

    fun isValidRedirectUri(uri: String?): Boolean {
        if (uri.isNullOrBlank() || uri.contains(' ') || uri.contains('#')) return false
        if (uri.startsWith("https://")) return uri.length > "https://".length
        if (uri.startsWith("http://127.0.0.1")) return true
        if (uri.startsWith("http://localhost")) return true
        return false
    }

    private fun enc(value: String): String {
        val sb = StringBuilder()
        for (b in value.toByteArray(Charsets.UTF_8)) {
            val c = b.toInt().toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c in "-._~") sb.append(c)
            else sb.append('%').append("%02X".format(b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    /**
     * URL di autorizzazione per il consenso UNA volta di Nicola.
     * Null se clientId vuoto, redirectUri non valido o state debole:
     * meglio nessun URL che un URL di consenso sbagliato.
     */
    fun authorizationUrl(clientId: String?, redirectUri: String?, state: String?): String? {
        if (clientId.isNullOrBlank()) return null
        if (!isValidRedirectUri(redirectUri)) return null
        if (state.isNullOrBlank() || state.length < 16) return null
        val scope = GoogleHealthApiPlan.SCOPES.joinToString(" ")
        return AUTH_ENDPOINT +
            "?client_id=" + enc(clientId) +
            "&redirect_uri=" + enc(redirectUri!!) +
            "&response_type=code" +
            "&scope=" + enc(scope) +
            "&access_type=offline" +
            "&prompt=consent" +
            "&include_granted_scopes=false" +
            "&state=" + enc(state)
    }

    /** Il callback si accetta solo se lo state coincide con quello emesso. */
    fun isCallbackStateValid(expectedState: String?, callbackState: String?): Boolean =
        !expectedState.isNullOrBlank() && expectedState.length >= 16 &&
            !callbackState.isNullOrBlank() && expectedState == callbackState

    private fun stringField(json: String, key: String): String? {
        val m = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"").find(json) ?: return null
        return m.groupValues[1].replace("\\\"", "\"").replace("\\\\", "\\")
    }

    private fun longField(json: String, key: String): Long? =
        Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"?(\\d+)\"?").find(json)?.groupValues?.get(1)?.toLongOrNull()

    /**
     * Parsing della risposta dello scambio codice->token (oggetto JSON
     * piatto di Google). Malformata, con error, senza access_token o con
     * token_type non Bearer = eccezione dichiarata, mai token presunti.
     * I VALORI dei token non vengono mai restituiti nei testi: solo
     * presenza, scadenza e scope concessi.
     */
    fun parseTokenResponse(json: String): TokenResponse {
        val trimmed = json.trim()
        require(trimmed.startsWith("{") && trimmed.endsWith("}")) { "Risposta token Google non e' un oggetto JSON" }
        val error = stringField(trimmed, "error")
        require(error == null) { "Scambio token rifiutato da Google: $error" }
        val accessToken = stringField(trimmed, "access_token")
        require(!accessToken.isNullOrBlank()) { "Risposta token senza access_token" }
        val tokenType = stringField(trimmed, "token_type")
        require(tokenType.equals("Bearer", ignoreCase = true)) { "token_type non Bearer: $tokenType" }
        val expires = longField(trimmed, "expires_in")
        require(expires != null && expires > 0) { "expires_in assente o non positivo" }
        val scopeRaw = stringField(trimmed, "scope").orEmpty()
        return TokenResponse(
            accessTokenPresent = true,
            refreshTokenPresent = !stringField(trimmed, "refresh_token").isNullOrBlank(),
            expiresInSeconds = expires,
            grantedScopes = scopeRaw.split(' ').filter { it.isNotBlank() }.sorted(),
        )
    }

    /** Scope concessi diversi dai richiesti (mancanti o extra) = dichiarati, mai silenziosi. */
    fun scopeMismatch(grantedScopes: List<String>): List<String> {
        val granted = grantedScopes.toSet()
        val planned = GoogleHealthApiPlan.SCOPES.toSet()
        return ((planned - granted) + (granted - planned)).sorted()
    }

    /** Un consenso e' utilizzabile dal fetcher solo con refresh token presente e scope completi. */
    fun isUsableForFetcher(token: TokenResponse): Boolean =
        token.accessTokenPresent && token.refreshTokenPresent && scopeMismatch(token.grantedScopes).isEmpty()

    /**
     * Stato consenso onesto. [lastVerifiedEpochSec] null = mai verificato
     * dal fetcher: resta AWAITING_CONSENT anche con refresh token presente,
     * perche' in test-mode potrebbe essere gia' scaduto.
     */
    fun evaluate(
        missing: List<String>,
        refreshTokenPresent: Boolean,
        lastVerifiedEpochSec: Long?,
        nowEpochSec: Long,
        testMode: Boolean,
    ): ConsentState = when {
        missing.isNotEmpty() -> ConsentState.NOT_CONFIGURED
        !refreshTokenPresent -> ConsentState.AWAITING_CONSENT
        lastVerifiedEpochSec == null -> ConsentState.AWAITING_CONSENT
        testMode && nowEpochSec - lastVerifiedEpochSec > TEST_MODE_REFRESH_TTL_SECONDS ->
            ConsentState.EXPIRED_DECLARED
        nowEpochSec < lastVerifiedEpochSec -> ConsentState.AWAITING_CONSENT
        else -> ConsentState.GRANTED
    }

    fun statusText(state: ConsentState): String = when (state) {
        ConsentState.NOT_CONFIGURED ->
            "Consenso Google Health non configurato: mancano segreti del fetcher (intervento specifico)"
        ConsentState.AWAITING_CONSENT ->
            "Consenso OAuth Google Health non ancora concesso o non verificato: import non eseguito"
        ConsentState.EXPIRED_DECLARED ->
            "Consenso Google Health scaduto (modalita' test, ~7 giorni): va rinnovato da Nicola"
        ConsentState.GRANTED -> "Consenso Google Health concesso e verificato dal fetcher"
    }
}
