package it.evoluzione.evo4.data.remote

/**
 * Logica pura della SESSIONE DI ACCESSO Supabase Auth (passo 351,
 * fronte 1 dei collegamenti veri: e' l'anello «token utente» che il
 * cancello del giro reale grezzi [it.evoluzione.evo4.data.googlehealth.buildRawReadGate]
 * richiede in fase UTENTE_ASSENTE).
 *
 * Solo logica: costruzione della richiesta di accesso con password
 * (endpoint GoTrue `POST /auth/v1/token?grant_type=password`),
 * interpretazione onesta della risposta, validita' e persistenza
 * tollerante della sessione. NESSUNA rete e NESSUN trasporto qui:
 * il giro HTTP reale e la schermata di accesso restano da collegare
 * e NON sono dichiarati fatti da questo file.
 *
 * Regole oneste:
 * - email/password si validano in locale come pre-controllo (il
 *   server resta l'autorita'); input non valido = nessuna richiesta;
 * - i token NON compaiono mai in URL, testi di stato o log: vivono
 *   solo nei campi della sessione e nell'header Authorization che
 *   il trasporto costruira' a partire da qui;
 * - una risposta 200 senza access_token o senza scadenza valida e'
 *   MALFORMATA dichiarata, mai una sessione presunta;
 * - un errore del server (credenziali non valide, HTTP diverso) e'
 *   un fallimento dichiarato col suo tipo, mai «sessione vuota».
 */

data class SupabaseAuthSession(
    val accessToken: String,
    val refreshToken: String?,
    val email: String,
    val expiresAtEpochMs: Long,
) {
    /** Valida solo con margine: a 30 s dalla scadenza e' gia' da rinnovare. */
    fun isValidAt(nowEpochMs: Long): Boolean = accessToken.isNotBlank() && expiresAtEpochMs - nowEpochMs > 30_000L
}

data class SupabaseSignInRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    /** Corpo JSON: contiene la password, mai da scrivere in log o stato. */
    val body: String,
)

private fun authEmailValid(raw: String): String? {
    val email = raw.trim()
    if (email.isEmpty() || email.any { it.isWhitespace() }) return null
    val parts = email.split("@")
    if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null
    if (!parts[1].contains(".") || parts[1].startsWith(".") || parts[1].endsWith(".")) return null
    return email
}

private fun jsonEscape(value: String): String {
    val sb = StringBuilder()
    for (c in value) {
        when (c) {
            '"' -> sb.append("\\\"")
            '\\' -> sb.append("\\\\")
            '\n' -> sb.append("\\n")
            '\r' -> sb.append("\\r")
            '\t' -> sb.append("\\t")
            else -> if (c.code < 0x20) sb.append(String.format("\\u%04x", c.code)) else sb.append(c)
        }
    }
    return sb.toString()
}

/**
 * Richiesta di accesso con password, o null se il pre-controllo
 * locale rifiuta email/password/baseUrl/chiave. La chiave va solo
 * nell'header apikey; nessun token esiste ancora a questo punto.
 */
fun buildPasswordSignInRequest(
    baseUrl: String,
    apiKey: String,
    email: String,
    password: String,
): SupabaseSignInRequest? {
    val base = baseUrl.trim().trimEnd('/')
    val key = apiKey.trim()
    val validEmail = authEmailValid(email) ?: return null
    if (base.isEmpty() || key.isEmpty() || password.isEmpty()) return null
    val body = "{\"email\":\"" + jsonEscape(validEmail) + "\",\"password\":\"" + jsonEscape(password) + "\"}"
    return SupabaseSignInRequest(
        method = "POST",
        url = "$base/auth/v1/token?grant_type=password",
        headers = mapOf(
            "apikey" to key,
            "Content-Type" to "application/json",
        ),
        body = body,
    )
}

/**
 * Richiesta di RINNOVO della sessione (passo 412, guasto provato sul
 * campo il 2026-12-23 22:27 sulla EVO4-723: login delle 21:07 valido,
 * alle 22:27 sessione «scaduta» senza rinnovo — il refresh token era
 * salvato ma nessun codice lo usava). Endpoint GoTrue
 * `POST /auth/v1/token?grant_type=refresh_token`; il refresh token
 * vive solo nel corpo, mai in URL/log/stato. Null se mancano
 * base/chiave/refresh token: rinnovo non tentato, dichiarato.
 */
fun buildRefreshTokenRequest(
    baseUrl: String,
    apiKey: String,
    refreshToken: String?,
): SupabaseSignInRequest? {
    val base = baseUrl.trim().trimEnd('/')
    val key = apiKey.trim()
    val refresh = refreshToken?.trim().orEmpty()
    if (base.isEmpty() || key.isEmpty() || refresh.isEmpty()) return null
    return SupabaseSignInRequest(
        method = "POST",
        url = "$base/auth/v1/token?grant_type=refresh_token",
        headers = mapOf(
            "apikey" to key,
            "Content-Type" to "application/json",
        ),
        body = "{\"refresh_token\":\"" + jsonEscape(refresh) + "\"}",
    )
}

/**
 * Serve il rinnovo SOLO con sessione presente, access token non piu'
 * valido (margine incluso) e refresh token salvato. Sessione valida o
 * senza refresh token = nessun rinnovo (nel secondo caso serve un
 * nuovo accesso, dichiarato dagli stati).
 */
fun sessionNeedsRefresh(session: SupabaseAuthSession?, nowEpochMs: Long): Boolean =
    session != null && !session.isValidAt(nowEpochMs) && !session.refreshToken.isNullOrBlank()

/**
 * Dopo un rinnovo fallito la sessione salvata si cancella SOLO se il
 * server ha rifiutato il refresh token (400/401: scaduto o revocato —
 * tenerla replicherebbe il rifiuto a ogni avvio). Errori di rete o di
 * server conservano la sessione: il rinnovo si ritenta al giro dopo.
 */
fun shouldClearSessionAfterRefreshFailure(kind: SupabaseSignInFailure): Boolean =
    kind == SupabaseSignInFailure.INVALID_CREDENTIALS

/**
 * Passo 413 — rinnovo in risposta a un 401 (requisito gestione login
 * 2026-12-23: rinnovo «in risposta a una scadenza/401»): una lettura
 * autenticata rifiutata con 401 dichiara che il server non accetta
 * piu' l'access token, anche se l'orologio locale lo crede valido.
 * Il rinnovo col refresh token salvato si tenta UNA sola volta per
 * giro ([alreadyAttempted]): un secondo 401 dopo il rinnovo e' un
 * fallimento dichiarato, mai un ciclo di rinnovi. Un 403 e' un rifiuto
 * di policy/RLS, non una scadenza: rinnovare non cambierebbe nulla e
 * non si tenta. Altri stati (rete, 5xx) non sono scadenza. Senza
 * refresh token salvato non c'e' nulla da rinnovare: serve un nuovo
 * accesso, dichiarato dagli stati.
 */
fun shouldRefreshAfterHttpFailure(
    httpStatus: Int?,
    session: SupabaseAuthSession?,
    alreadyAttempted: Boolean,
): Boolean =
    httpStatus == 401 && !alreadyAttempted && !session?.refreshToken.isNullOrBlank()

enum class SupabaseSignInFailure { INVALID_CREDENTIALS, HTTP_ERROR, MALFORMED, NOT_ATTEMPTED }

sealed class SupabaseSignInResult {
    data class Success(val session: SupabaseAuthSession) : SupabaseSignInResult()
    data class Failure(val kind: SupabaseSignInFailure, val detail: String) : SupabaseSignInResult()
}

private fun jsonStringField(body: String, field: String): String? {
    val key = "\"$field\""
    val keyIdx = body.indexOf(key)
    if (keyIdx < 0) return null
    val colon = body.indexOf(':', keyIdx + key.length)
    if (colon < 0) return null
    var i = colon + 1
    while (i < body.length && body[i].isWhitespace()) i++
    if (i >= body.length || body[i] != '"') return null
    val sb = StringBuilder()
    i++
    while (i < body.length) {
        val c = body[i]
        if (c == '\\' && i + 1 < body.length) {
            when (body[i + 1]) {
                'n' -> sb.append('\n')
                't' -> sb.append('\t')
                'r' -> sb.append('\r')
                '"' -> sb.append('"')
                '\\' -> sb.append('\\')
                '/' -> sb.append('/')
                else -> sb.append(body[i + 1])
            }
            i += 2
        } else if (c == '"') {
            return sb.toString()
        } else {
            sb.append(c)
            i++
        }
    }
    return null
}

private fun jsonLongField(body: String, field: String): Long? {
    val key = "\"$field\""
    val keyIdx = body.indexOf(key)
    if (keyIdx < 0) return null
    val colon = body.indexOf(':', keyIdx + key.length)
    if (colon < 0) return null
    var i = colon + 1
    while (i < body.length && body[i].isWhitespace()) i++
    val start = i
    if (i < body.length && body[i] == '-') i++
    while (i < body.length && body[i].isDigit()) i++
    if (i == start) return null
    return body.substring(start, i).toLongOrNull()
}

/**
 * Interpreta la risposta GoTrue. Successo solo con HTTP 200,
 * access_token non vuoto ed expires_in > 0: la scadenza assoluta si
 * calcola da [nowEpochMs] dichiarato dal chiamante.
 */
fun parsePasswordSignInResponse(
    httpStatus: Int?,
    body: String?,
    email: String,
    nowEpochMs: Long,
): SupabaseSignInResult {
    if (httpStatus == null) {
        return SupabaseSignInResult.Failure(SupabaseSignInFailure.HTTP_ERROR, "nessuna risposta dal server di accesso")
    }
    if (httpStatus != 200) {
        val serverDetail = body?.let {
            jsonStringField(it, "error_description") ?: jsonStringField(it, "msg") ?: jsonStringField(it, "error")
        }
        val kind = if (httpStatus == 400 || httpStatus == 401) {
            SupabaseSignInFailure.INVALID_CREDENTIALS
        } else {
            SupabaseSignInFailure.HTTP_ERROR
        }
        return SupabaseSignInResult.Failure(
            kind,
            "HTTP $httpStatus" + (serverDetail?.let { ": $it" } ?: ""),
        )
    }
    if (body.isNullOrBlank()) {
        return SupabaseSignInResult.Failure(SupabaseSignInFailure.MALFORMED, "risposta 200 senza corpo")
    }
    val accessToken = jsonStringField(body, "access_token")
    val expiresInSec = jsonLongField(body, "expires_in")
    if (accessToken.isNullOrBlank() || expiresInSec == null || expiresInSec <= 0L) {
        return SupabaseSignInResult.Failure(
            SupabaseSignInFailure.MALFORMED,
            "risposta 200 senza access_token o scadenza valida: sessione non presunta",
        )
    }
    val validEmail = authEmailValid(email)
        ?: return SupabaseSignInResult.Failure(SupabaseSignInFailure.MALFORMED, "email di sessione non valida")
    return SupabaseSignInResult.Success(
        SupabaseAuthSession(
            accessToken = accessToken,
            refreshToken = jsonStringField(body, "refresh_token"),
            email = validEmail,
            expiresAtEpochMs = nowEpochMs + expiresInSec * 1000L,
        ),
    )
}

/**
 * Persistenza tollerante della sessione: righe chiave=valore in
 * ordine fisso. Contiene i token: va salvata solo nello storage
 * privato dell'app, mai in log/stato/messaggi.
 */
fun serializeAuthSession(session: SupabaseAuthSession?): String {
    if (session == null || session.accessToken.isBlank()) return ""
    return buildString {
        append("v1\n")
        append("access=").append(session.accessToken).append('\n')
        append("refresh=").append(session.refreshToken ?: "").append('\n')
        append("email=").append(session.email).append('\n')
        append("expires=").append(session.expiresAtEpochMs)
    }
}

fun deserializeAuthSession(raw: String?): SupabaseAuthSession? {
    if (raw.isNullOrBlank()) return null
    val lines = raw.split("\n")
    if (lines.size != 5 || lines[0] != "v1") return null
    fun field(idx: Int, prefix: String): String? =
        if (lines[idx].startsWith(prefix)) lines[idx].removePrefix(prefix) else null
    val access = field(1, "access=")?.takeIf { it.isNotBlank() } ?: return null
    val refresh = field(2, "refresh=") ?: return null
    val email = field(3, "email=")?.let { authEmailValid(it) } ?: return null
    val expires = field(4, "expires=")?.toLongOrNull() ?: return null
    return SupabaseAuthSession(access, refresh.ifBlank { null }, email, expires)
}

/**
 * Fatto per il cancello del giro reale grezzi: il token utente e'
 * presente SOLO con una sessione valida a [nowEpochMs] (scaduta o
 * assente = utente assente, dichiarato).
 */
fun authUserTokenPresent(session: SupabaseAuthSession?, nowEpochMs: Long): Boolean =
    session?.isValidAt(nowEpochMs) == true

/** Testo onesto sullo stato sessione: mai token, mai successi presunti. (Dal lotto 490 la sessione e' Neon Auth: etichetta Neon, correzione 491.) */
fun authSessionStatusText(session: SupabaseAuthSession?, nowEpochMs: Long): String = when {
    session == null -> "Accesso Neon: nessuna sessione in app; login non ancora eseguito"
    session.isValidAt(nowEpochMs) -> "Accesso Neon: sessione attiva per ${session.email}"
    !session.refreshToken.isNullOrBlank() ->
        "Accesso Neon: sessione scaduta per ${session.email}; rinnovo automatico con il token salvato"
    else -> "Accesso Neon: sessione scaduta per ${session.email}; serve un nuovo accesso"
}
