package it.evoluzione.evo4.data.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Trasporto HTTP reale dell'accesso NEON AUTH (Better Auth) — lotto
 * 490. Stessa forma del client Supabase storico (esiti
 * [SupabaseSignInResult], sessione [SupabaseAuthSession]) cosi' la
 * logica di rinnovo automatico del passo 412 (AccountViewModel,
 * refresher dei giri grezzi in MainActivity) resta invariata:
 * cambia solo COME si ottiene e si rinnova il token.
 *
 * - signIn: POST /sign-in/email; se l'account non esiste ancora
 *   (primo accesso di Nicola su Neon), UNA registrazione
 *   /sign-up/email e poi lo stesso scambio; infine GET /token per
 *   il JWT Data API. La sessione salvata porta JWT (accessToken,
 *   scadenza dal suo claim exp) + token di sessione opaco
 *   (refreshToken).
 * - refreshSession: GET /token col token di sessione salvato; 401 =
 *   sessione scaduta/revocata (INVALID_CREDENTIALS: la logica 412
 *   cancella e chiede un nuovo accesso); rete/5xx = HTTP_ERROR
 *   (sessione conservata, ritentato al giro dopo).
 * - Senza base URL nessuna richiesta parte: NOT_ATTEMPTED.
 * - Password e token solo nei corpi/header delle richieste: mai in
 *   URL, testi o log.
 *
 * Stato di collaudo: logica pura provata su host (NeonAuth490Check);
 * endpoint vivi verificati senza credenziali (ok 200, token 401
 * senza sessione); l'accesso vero con le credenziali di Nicola e'
 * il suo primo login in app, non provabile da questa sandbox.
 */
fun interface NeonHttpPoster {
    /** Esegue la richiesta e ritorna (status, corpo, header con chiavi in minuscolo). */
    fun execute(request: NeonHttpRequest): Triple<Int?, String?, Map<String, String>>
}

object HttpUrlConnectionNeonPoster : NeonHttpPoster {
    override fun execute(request: NeonHttpRequest): Triple<Int?, String?, Map<String, String>> {
        var connection: HttpURLConnection? = null
        return try {
            @Suppress("DEPRECATION")
            connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                requestMethod = request.method
                connectTimeout = 15_000
                readTimeout = 30_000
                if (request.body != null) doOutput = true
                request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            if (request.body != null) {
                connection.outputStream.use { it.write(request.body.toByteArray(Charsets.UTF_8)) }
            }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            val headers = LinkedHashMap<String, String>()
            for ((key, values) in connection.headerFields) {
                if (key == null || values.isEmpty()) continue
                headers[key.lowercase()] = values.joinToString(", ")
            }
            Triple(status, body, headers)
        } catch (e: IOException) {
            Triple(null, null, emptyMap())
        } finally {
            connection?.disconnect()
        }
    }
}

class NeonAuthHttpClient(
    private val authBaseUrl: String = NEON_AUTH_BASE_URL,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    val isConfigured: Boolean get() = authBaseUrl.isNotBlank()

    /** Accesso completo: sign-in (o registrazione al primo accesso) + scambio JWT. */
    fun signIn(email: String, password: String, nowEpochMs: Long): SupabaseSignInResult {
        if (!isConfigured) {
            return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED, "endpoint Neon Auth assente: accesso non tentato")
        }
        val request = buildNeonSignInRequest(authBaseUrl, email, password)
            ?: return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "email o password rifiutate dal pre-controllo locale: accesso non tentato")
        val (status, body, headers) = poster.execute(request)
        val (sessionToken, failure) = parseNeonSignInResponse(status, body, headers)
        if (sessionToken != null) return exchangeJwt(sessionToken, email.trim(), nowEpochMs)
        // Primo accesso: account non ancora esistente su Neon Auth
        // (400/401/403/404) -> UNA registrazione, poi lo stesso
        // scambio. Se la registrazione viene tentata e fallisce,
        // vale il SUO fallimento (correzione 491: mai ingoiarlo —
        // sul guasto 810 il 400 MISSING_ORIGIN della registrazione
        // restava invisibile dietro il 401 del sign-in).
        if (failure != null && (status == 400 || status == 401 || status == 403 || status == 404)) {
            val signUpRequest = buildNeonSignUpRequest(authBaseUrl, email, password)
            if (signUpRequest != null) {
                val (upStatus, upBody, upHeaders) = poster.execute(signUpRequest)
                val (upToken, upFailure) = parseNeonSignInResponse(upStatus, upBody, upHeaders)
                if (upToken != null) return exchangeJwt(upToken, email.trim(), nowEpochMs)
                if (upFailure != null) return upFailure
            }
        }
        return failure ?: SupabaseSignInResult.Failure(
            SupabaseSignInFailure.HTTP_ERROR, "accesso Neon non riuscito senza dettaglio")
    }

    /** Rinnovo: nuovo JWT dallo scambio col token di sessione salvato. */
    fun refreshSession(session: SupabaseAuthSession, nowEpochMs: Long): SupabaseSignInResult {
        if (!isConfigured) {
            return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED, "endpoint Neon Auth assente: rinnovo non tentato")
        }
        val sessionToken = session.refreshToken?.trim().orEmpty()
        if (sessionToken.isEmpty()) {
            return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "token di sessione assente nella sessione salvata: rinnovo non tentato, serve un nuovo accesso")
        }
        return exchangeJwt(sessionToken, session.email, nowEpochMs)
    }

    private fun exchangeJwt(sessionToken: String, email: String, nowEpochMs: Long): SupabaseSignInResult {
        val request = buildNeonTokenRequest(authBaseUrl, sessionToken)
            ?: return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED, "token di sessione assente: scambio JWT non tentato")
        val (status, body, _) = poster.execute(request)
        return parseNeonTokenResponse(status, body, sessionToken, email, nowEpochMs)
    }
}
