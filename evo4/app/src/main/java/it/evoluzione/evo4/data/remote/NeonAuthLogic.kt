package it.evoluzione.evo4.data.remote

import java.util.Base64

/**
 * Logica pura dell'accesso NEON AUTH (Better Auth gestito da Neon) —
 * lotto 490 (migrazione diretta su Neon, decisione di Nicola
 * 2026-12-24 13:15; endpoint dichiarati dalla linea Migrazione in
 * ~/workspace/migrazione/STATO.md il 2026-12-24 ~15:00 e verificati
 * vivi in questo lotto: GET /ok = 200, GET /token senza sessione =
 * 401, GET /get-session senza sessione = 200 null).
 *
 * Flusso Better Auth per client nativi (documentazione Neon/Better
 * Auth, verificata il 2026-12-24):
 * 1. POST {auth}/sign-in/email {email,password} -> corpo con token di
 *    sessione (campo `token`) e/o header `set-auth-token` e/o cookie
 *    di sessione `__Secure-neon-auth.session_token` in Set-Cookie.
 *    Il token di sessione e' OPACO e longevo: nell'app vive nel campo
 *    refreshToken della sessione salvata (stesso store del passo 412).
 * 2. GET {auth}/token con il COOKIE di sessione FIRMATO COMPLETO
 *    (valore intero letto dal Set-Cookie, token+firma) -> {"token":
 *    "<JWT>"}: il JWT firmato (EdDSA, JWKS pubblica) e' la
 *    credenziale per la Data API Neon (ruolo `authenticated`, RLS).
 *    La scadenza si legge dal claim `exp` del JWT, mai presunta.
 *    (Correzione 491, guasto da collaudo 810 provato dal vivo: col
 *    token grezzo via Bearer lo scambio risponde 401; la
 *    registrazione senza header Origin risponde 400 MISSING_ORIGIN.)
 * 3. RINNOVO = ripetere il passo 2 col token di sessione salvato:
 *    finche' la sessione e' viva il JWT si rinnova senza nuovo login;
 *    un 401 al passo 2 = sessione scaduta/revocata (serve un nuovo
 *    accesso, dichiarato); un errore di rete conserva la sessione.
 *
 * Primo accesso di Nicola: se l'account non esiste ancora su Neon
 * Auth, il client tenta UNA registrazione (POST /sign-up/email) e
 * poi prosegue col passo 2 — un solo accesso da parte sua, come da
 * decisione. Se la registrazione fallisce (es. account gia' esistente
 * con password diversa), vale il fallimento dell'accesso originale.
 *
 * I token non compaiono mai in URL, testi di stato o log.
 */
const val NEON_AUTH_BASE_URL: String =
    "https://ep-young-resonance-bgnh6t1s.neonauth.c-9.eu-central-1.aws.neon.tech/neondb/auth"

const val NEON_DATA_API_URL: String =
    "https://ep-young-resonance-bgnh6t1s.apirest.c-9.eu-central-1.aws.neon.tech/neondb/rest/v1"

data class NeonHttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    /** Corpo JSON (solo POST di accesso/registrazione): contiene la password, mai da scrivere in log o stato. */
    val body: String? = null,
)

private fun neonEmailValid(raw: String): String? {
    val email = raw.trim()
    if (email.isEmpty() || email.any { it.isWhitespace() }) return null
    val parts = email.split("@")
    if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null
    if (!parts[1].contains(".") || parts[1].startsWith(".") || parts[1].endsWith(".")) return null
    return email
}

private fun neonJsonEscape(value: String): String {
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

private fun neonJsonStringField(body: String, field: String): String? {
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

/** Richiesta di accesso email/password Better Auth, o null se il pre-controllo locale rifiuta l'input. */
fun buildNeonSignInRequest(authBaseUrl: String, email: String, password: String): NeonHttpRequest? {
    val base = authBaseUrl.trim().trimEnd('/')
    val validEmail = neonEmailValid(email) ?: return null
    if (base.isEmpty() || password.isEmpty()) return null
    val body = "{\"email\":\"" + neonJsonEscape(validEmail) + "\",\"password\":\"" + neonJsonEscape(password) + "\"}"
    return NeonHttpRequest(
        method = "POST",
        url = "$base/sign-in/email",
        headers = mapOf("Content-Type" to "application/json"),
        body = body,
    )
}

/** Origine (schema://host[:porta]) della base URL auth, per l'header Origin. Null se la base non e' un URL http(s) leggibile. */
fun neonOriginOf(authBaseUrl: String): String? {
    val base = authBaseUrl.trim().trimEnd('/')
    val schemeIdx = base.indexOf("://")
    if (schemeIdx <= 0) return null
    val host = base.substring(schemeIdx + 3).substringBefore('/')
    if (host.isEmpty()) return null
    return base.substring(0, schemeIdx + 3) + host
}

/**
 * Richiesta di REGISTRAZIONE (primo accesso): Better Auth richiede
 * anche `name`; si usa la parte locale dell'email (nome account gia'
 * noto di Nicola sulle sue registrazioni), mai un nome inventato.
 * Header `Origin` OBBLIGATORIO (correzione 491): senza, il server
 * risponde 400 MISSING_ORIGIN e l'account non viene creato (provato
 * dal vivo il 2026-12-24 sul guasto da collaudo 810).
 */
fun buildNeonSignUpRequest(authBaseUrl: String, email: String, password: String): NeonHttpRequest? {
    val base = authBaseUrl.trim().trimEnd('/')
    val validEmail = neonEmailValid(email) ?: return null
    if (base.isEmpty() || password.isEmpty()) return null
    val origin = neonOriginOf(base) ?: return null
    val name = validEmail.substringBefore('@')
    val body = "{\"name\":\"" + neonJsonEscape(name) + "\",\"email\":\"" + neonJsonEscape(validEmail) +
        "\",\"password\":\"" + neonJsonEscape(password) + "\"}"
    return NeonHttpRequest(
        method = "POST",
        url = "$base/sign-up/email",
        headers = mapOf("Content-Type" to "application/json", "Origin" to origin),
        body = body,
    )
}

/**
 * Valore COMPLETO del cookie di sessione firmato dal Set-Cookie:
 * tutto cio' che segue `nome=` fino al primo `;` (inizio degli
 * attributi) — token + firma, senza tagli su virgole o punti.
 * Null se il cookie di sessione non e' presente.
 */
fun neonSessionCookieValue(headers: Map<String, String>): String? {
    val cookie = headers["set-cookie"] ?: return null
    for (name in listOf("__Secure-neon-auth.session_token=", "neon-auth.session_token=", "__Secure-better-auth.session_token=", "better-auth.session_token=")) {
        val idx = cookie.indexOf(name)
        if (idx < 0) continue
        val start = idx + name.length
        val semi = cookie.indexOf(';', start)
        val value = cookie.substring(start, if (semi < 0) cookie.length else semi).trim()
        if (value.isNotEmpty()) return value
    }
    return null
}

/**
 * Token di sessione dalla risposta di sign-in/sign-up: PRIMA il
 * cookie di sessione FIRMATO COMPLETO da Set-Cookie (correzione
 * 491: e' l'unica credenziale che GET /token accetta — provato dal
 * vivo; il token grezzo da header/corpo da' 401), poi l'header
 * `set-auth-token`, poi il campo `token` del corpo. Null = risposta
 * senza sessione utilizzabile (mai una sessione presunta).
 * [headers] con chiavi in minuscolo (il client HTTP le normalizza).
 */
fun neonSessionTokenFromResponse(body: String?, headers: Map<String, String>): String? {
    neonSessionCookieValue(headers)?.let { return it }
    headers["set-auth-token"]?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
    if (!body.isNullOrBlank()) {
        neonJsonStringField(body, "token")?.takeIf { it.isNotBlank() }?.let { return it }
    }
    return null
}

/**
 * Richiesta di scambio sessione -> JWT per la Data API (GET /token).
 * Autenticazione SOLO col Cookie di sessione firmato completo
 * (correzione 491, provato dal vivo: il Bearer col token grezzo
 * risponde 401). Il valore salvato nella sessione (refreshToken) e'
 * quindi il valore cookie completo. Mai in URL.
 */
fun buildNeonTokenRequest(authBaseUrl: String, sessionToken: String?): NeonHttpRequest? {
    val base = authBaseUrl.trim().trimEnd('/')
    val token = sessionToken?.trim().orEmpty()
    if (base.isEmpty() || token.isEmpty()) return null
    return NeonHttpRequest(
        method = "GET",
        url = "$base/token",
        headers = mapOf(
            "Cookie" to "__Secure-neon-auth.session_token=$token",
        ),
        body = null,
    )
}

/** Scadenza (epoch ms) dal claim `exp` del JWT; null se il JWT non e' leggibile o senza exp valido. */
fun neonJwtExpiryEpochMs(jwt: String): Long? {
    val parts = jwt.trim().split(".")
    if (parts.size != 3) return null
    val payloadJson = try {
        String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
    } catch (e: Exception) {
        return null
    }
    val key = "\"exp\""
    val keyIdx = payloadJson.indexOf(key)
    if (keyIdx < 0) return null
    val colon = payloadJson.indexOf(':', keyIdx + key.length)
    if (colon < 0) return null
    var i = colon + 1
    while (i < payloadJson.length && payloadJson[i].isWhitespace()) i++
    val start = i
    if (i < payloadJson.length && payloadJson[i] == '-') i++
    while (i < payloadJson.length && payloadJson[i].isDigit()) i++
    if (i == start) return null
    val expSec = payloadJson.substring(start, i).toLongOrNull() ?: return null
    if (expSec <= 0L) return null
    return expSec * 1000L
}

/**
 * Interpreta la risposta di sign-in/sign-up SENZA lo scambio JWT:
 * esito intermedio usato dal client per decidere il passo 2.
 * Restituisce il token di sessione o un fallimento dichiarato.
 */
fun parseNeonSignInResponse(
    httpStatus: Int?,
    body: String?,
    headers: Map<String, String>,
): Pair<String?, SupabaseSignInResult.Failure?> {
    if (httpStatus == null) {
        return null to SupabaseSignInResult.Failure(
            SupabaseSignInFailure.HTTP_ERROR, "nessuna risposta dal server di accesso Neon")
    }
    if (httpStatus != 200) {
        val serverDetail = body?.let {
            neonJsonStringField(it, "message") ?: neonJsonStringField(it, "error")
        }
        val kind = if (httpStatus in 400..403) SupabaseSignInFailure.INVALID_CREDENTIALS
            else SupabaseSignInFailure.HTTP_ERROR
        return null to SupabaseSignInResult.Failure(kind, "HTTP $httpStatus" + (serverDetail?.let { ": $it" } ?: ""))
    }
    val token = neonSessionTokenFromResponse(body, headers)
        ?: return null to SupabaseSignInResult.Failure(
            SupabaseSignInFailure.MALFORMED, "risposta 200 senza token di sessione Neon: sessione non presunta")
    return token to null
}

/**
 * Interpreta la risposta GET /token: successo solo con HTTP 200 e
 * JWT con scadenza leggibile. La sessione risultante riusa il
 * modello esistente: accessToken = JWT Neon, refreshToken = token
 * di sessione opaco (il «refresh» di Better Auth e' lo scambio
 * stesso), email = quella dell'accesso/sessione salvata.
 */
fun parseNeonTokenResponse(
    httpStatus: Int?,
    body: String?,
    sessionToken: String,
    email: String,
    nowEpochMs: Long,
): SupabaseSignInResult {
    if (httpStatus == null) {
        return SupabaseSignInResult.Failure(
            SupabaseSignInFailure.HTTP_ERROR, "nessuna risposta dal server di accesso Neon (scambio token)")
    }
    if (httpStatus != 200) {
        val serverDetail = body?.let { neonJsonStringField(it, "message") ?: neonJsonStringField(it, "error") }
        val kind = if (httpStatus == 401 || httpStatus == 403) SupabaseSignInFailure.INVALID_CREDENTIALS
            else SupabaseSignInFailure.HTTP_ERROR
        return SupabaseSignInResult.Failure(
            kind, "HTTP $httpStatus allo scambio token" + (serverDetail?.let { ": $it" } ?: ""))
    }
    if (body.isNullOrBlank()) {
        return SupabaseSignInResult.Failure(SupabaseSignInFailure.MALFORMED, "risposta 200 senza corpo allo scambio token")
    }
    val jwt = neonJsonStringField(body, "token")
    if (jwt.isNullOrBlank()) {
        return SupabaseSignInResult.Failure(
            SupabaseSignInFailure.MALFORMED, "risposta 200 senza JWT allo scambio token: sessione non presunta")
    }
    val expiresAt = neonJwtExpiryEpochMs(jwt)
        ?: return SupabaseSignInResult.Failure(
            SupabaseSignInFailure.MALFORMED, "JWT Neon senza scadenza leggibile: sessione non presunta")
    val validEmail = neonEmailValid(email)
        ?: return SupabaseSignInResult.Failure(SupabaseSignInFailure.MALFORMED, "email di sessione non valida")
    // nowEpochMs non allunga mai la scadenza: vale solo il claim exp del JWT.
    if (expiresAt <= nowEpochMs) {
        return SupabaseSignInResult.Failure(
            SupabaseSignInFailure.MALFORMED, "JWT Neon gia' scaduto alla ricezione: sessione non presunta")
    }
    return SupabaseSignInResult.Success(
        SupabaseAuthSession(
            accessToken = jwt,
            refreshToken = sessionToken,
            email = validEmail,
            expiresAtEpochMs = expiresAt,
        ),
    )
}

/** Testo onesto sullo stato sessione Neon: mai token, mai successi presunti. */
fun neonSessionStatusText(session: SupabaseAuthSession?, nowEpochMs: Long): String = when {
    session == null -> "Accesso Neon: nessuna sessione in app; login non ancora eseguito"
    session.isValidAt(nowEpochMs) -> "Accesso Neon: sessione attiva per ${session.email}"
    !session.refreshToken.isNullOrBlank() ->
        "Accesso Neon: JWT scaduto per ${session.email}; rinnovo automatico con la sessione salvata"
    else -> "Accesso Neon: sessione scaduta per ${session.email}; serve un nuovo accesso"
}
