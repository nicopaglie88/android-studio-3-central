package it.evoluzione.evo4.data.remote

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Trasporto HTTP reale dell'accesso Supabase Auth (passo 352, fronte 1:
 * cablaggio UI+trasporto del login iniziato al passo 351 con la sola
 * logica pura [SupabaseAuthLogic]).
 *
 * - L'esecutore POST e' iniettabile ([SupabaseAuthPoster]): su Android
 *   e' [HttpUrlConnectionAuthPoster] (HttpURLConnection, nessuna
 *   dipendenza nuova); nei test host un falso con risposte reali.
 * - Senza chiave per-progetto nessuna richiesta parte: l'esito e'
 *   NOT_ATTEMPTED dichiarato, mai una sessione presunta.
 * - Errori HTTP: status + corpo errore viaggiano nell'esito grezzo e
 *   la classificazione resta a [parsePasswordSignInResponse]; un
 *   errore di rete diventa status nullo (HTTP_ERROR dichiarato).
 * - Password e token non finiscono mai in URL, testi o log: la
 *   password vive solo nel corpo della richiesta costruita dalla
 *   logica pura, i token solo nella sessione restituita.
 *
 * Stato di collaudo: logica del client provata su host con poster
 * falso; l'HTTP vero dall'app NON e' provabile in questa sandbox
 * (TCP diretto bloccato) e resta da provare sul dispositivo reale.
 */
fun interface SupabaseAuthPoster {
    fun post(request: SupabaseSignInRequest): Pair<Int?, String?>
}

object HttpUrlConnectionAuthPoster : SupabaseAuthPoster {
    override fun post(request: SupabaseSignInRequest): Pair<Int?, String?> {
        var connection: HttpURLConnection? = null
        return try {
            @Suppress("DEPRECATION")
            connection = (URL(request.url).openConnection() as HttpURLConnection).apply {
                requestMethod = request.method
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                request.headers.forEach { (name, value) -> setRequestProperty(name, value) }
            }
            connection.outputStream.use { it.write(request.body.toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            status to body
        } catch (e: IOException) {
            null to null
        } finally {
            connection?.disconnect()
        }
    }
}

/** Base Auth (root del progetto) dalla base PostgREST: rimuove il suffisso /rest/v1 se presente. */
fun supabaseAuthBaseUrl(restBaseUrl: String): String {
    val base = restBaseUrl.trim().trimEnd('/')
    return if (base.endsWith("/rest/v1")) base.removeSuffix("/rest/v1") else base
}

class SupabaseAuthHttpClient(
    private val baseUrl: String,
    private val apiKey: String,
    private val poster: SupabaseAuthPoster = HttpUrlConnectionAuthPoster,
) {
    val isConfigured: Boolean get() = baseUrl.isNotBlank() && apiKey.isNotBlank()

    /**
     * Un giro di accesso: pre-controllo locale (logica pura), POST
     * reale via [poster], interpretazione onesta della risposta.
     * Input rifiutato dal pre-controllo = NOT_ATTEMPTED dichiarato e
     * nessuna richiesta eseguita.
     */
    fun signIn(email: String, password: String, nowEpochMs: Long): SupabaseSignInResult {
        if (!isConfigured) {
            return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "chiave per-progetto assente: accesso non tentato",
            )
        }
        val request = buildPasswordSignInRequest(baseUrl, apiKey, email, password)
            ?: return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "email o password rifiutate dal pre-controllo locale: accesso non tentato",
            )
        val (status, body) = poster.post(request)
        return parsePasswordSignInResponse(status, body, email, nowEpochMs)
    }

    /**
     * Rinnovo automatico della sessione col refresh token salvato
     * (passo 412). Senza configurazione o senza refresh token =
     * NOT_ATTEMPTED dichiarato, nessuna richiesta. La risposta GoTrue
     * del rinnovo ha la stessa forma del login (stesso parser, email
     * della sessione salvata); se la risposta non porta un nuovo
     * refresh token, si conserva quello salvato (mai perderlo in
     * silenzio: senza, il rinnovo successivo sarebbe impossibile).
     */
    fun refreshSession(session: SupabaseAuthSession, nowEpochMs: Long): SupabaseSignInResult {
        if (!isConfigured) {
            return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "chiave per-progetto assente: rinnovo non tentato",
            )
        }
        val request = buildRefreshTokenRequest(baseUrl, apiKey, session.refreshToken)
            ?: return SupabaseSignInResult.Failure(
                SupabaseSignInFailure.NOT_ATTEMPTED,
                "refresh token assente nella sessione salvata: rinnovo non tentato, serve un nuovo accesso",
            )
        val (status, body) = poster.post(request)
        val result = parsePasswordSignInResponse(status, body, session.email, nowEpochMs)
        return if (result is SupabaseSignInResult.Success && result.session.refreshToken.isNullOrBlank()) {
            SupabaseSignInResult.Success(result.session.copy(refreshToken = session.refreshToken))
        } else {
            result
        }
    }
}
