package it.yoghi.control.core

import java.util.Base64
import org.json.JSONObject

// L1 · Client Worker + sessione — pattern raccolto ALLA FONTE al giro 10:31
// (non inventato):
// - Base Worker verificata: https://evo-canale.nicopaglie.workers.dev
//   (migrazione/STATO.md: GET / HTTP 200, configured:true, verificato a curl;
//   stessa costante in produzione in EVO UpdateChannelLogic.kt).
// - Auth = JWT di sessione di Nicola (Better Auth su Neon Auth), come EVO:
//   header «Authorization: Bearer <JWT>», MAI in URL/log/testi (SPECIFICHE §3;
//   analisi chat 7 §Presidi; EVO UpdateChannelLogic.buildRequest).
// - Come si ottiene il JWT (pattern EVO NeonAuthLogic.kt, in produzione):
//   1) POST {auth}/sign-in/email {email,password} → token di sessione
//      (header set-auth-token, campo token del corpo, o cookie di sessione);
//   2) GET {auth}/token col cookie di sessione firmato completo
//      «__Secure-neon-auth.session_token» → JWT per gli endpoint Worker.
//   Base auth EVO: ep-young-resonance-bgnh6t1s.neonauth.c-9... (costante sotto).
// - YOGHI è un'app separata: NON può leggere la sessione salvata da EVO
//   (sandbox Android per-app) → avrà la PROPRIA schermata di accesso con lo
//   stesso account e lo stesso pattern; la sessione vive solo in YOGHI.
// Logica pura: il trasporto HTTP vero (HttpURLConnection) si collega sopra
// queste richieste, come in EVO (Logic/HttpClient separati).

/** Richiesta HTTP già pronta per il trasporto. Il JWT sta SOLO nell'header. */
data class RichiestaWorker(
    val method: String,
    val url: String,
    val headers: Map<String, String>,
    val body: String?,
)

object WorkerClient {

    const val WORKER_BASE_URL: String = "https://evo-canale.nicopaglie.workers.dev"

    const val NEON_AUTH_BASE_URL: String =
        "https://ep-young-resonance-bgnh6t1s.neonauth.c-9.eu-central-1.aws.neon.tech/neondb/auth"

    const val SESSION_COOKIE_NAME: String = "__Secure-neon-auth.session_token"

    // --- Endpoint Worker (L-EXT1/L-EXT2, attivi lato canale dal 2026-12-30) ---

    /** GET /aggiornamenti — null se il JWT manca: nessuna richiesta senza sessione. */
    fun richiestaAggiornamenti(jwt: String): RichiestaWorker? =
        getAutenticata("$WORKER_BASE_URL/aggiornamenti", jwt)

    /** GET /presidi — null se il JWT manca: nessuna richiesta senza sessione. */
    fun richiestaPresidi(jwt: String): RichiestaWorker? =
        getAutenticata("$WORKER_BASE_URL/presidi", jwt)

    /** L-LINEE (S12) · GET /stato-linee — null se il JWT manca. */
    fun richiestaStatoLinee(jwt: String): RichiestaWorker? =
        getAutenticata("$WORKER_BASE_URL/stato-linee", jwt)

    /** Tappa 2 · GET /approvazioni — null se il JWT manca. */
    fun richiestaApprovazioni(jwt: String): RichiestaWorker? =
        getAutenticata("$WORKER_BASE_URL/approvazioni", jwt)

    /** Tappa 2 · POST /approvazioni/decisione — SOLO JWT dell'app
     *  (contratto chat 2: la decisione e un atto di Nicola). Corpo chiuso:
     *  {id, esito}; l'identita la deriva il Worker dalla sessione. */
    fun richiestaDecisioneApprovazione(jwt: String, id: String, esito: String): RichiestaWorker? {
        val token = jwt.trim()
        if (token.isEmpty() || id.isBlank()) return null
        if (esito != "accolta" && esito != "respinta") return null
        val body = JSONObject().put("id", id).put("esito", esito).toString()
        return RichiestaWorker(
            method = "POST",
            url = "$WORKER_BASE_URL/approvazioni/decisione",
            headers = linkedMapOf(
                "Authorization" to "Bearer $token",
                "Content-Type" to "application/json",
                "Accept" to "application/json",
            ),
            body = body,
        )
    }

    private fun getAutenticata(url: String, jwt: String): RichiestaWorker? {
        val token = jwt.trim()
        if (token.isEmpty()) return null
        return RichiestaWorker(
            method = "GET",
            url = url,
            headers = linkedMapOf(
                "Authorization" to "Bearer $token",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    // --- Sessione (pattern EVO NeonAuthLogic) ---

    /** POST {auth}/sign-in/email — null se email/password non sono plausibili. */
    fun richiestaSignIn(email: String, password: String): RichiestaWorker? {
        val e = email.trim()
        if (e.isEmpty() || !e.contains("@") || password.isEmpty()) return null
        val body = JSONObject()
            .put("email", e)
            .put("password", password)
            .toString()
        return RichiestaWorker(
            method = "POST",
            url = "$NEON_AUTH_BASE_URL/sign-in/email",
            headers = linkedMapOf(
                "Content-Type" to "application/json",
                "Accept" to "application/json",
                "Origin" to "https://ep-young-resonance-bgnh6t1s.neonauth.c-9.eu-central-1.aws.neon.tech",
            ),
            body = body,
        )
    }

    /**
     * Token di sessione dalla risposta di sign-in: PRIMA l'header
     * set-auth-token, poi il campo «token» del corpo (ordine EVO).
     * Il cookie firmato completo, se presente, resta la via per /token.
     */
    fun tokenSessioneDaRisposta(body: String?, headers: Map<String, String>): String? {
        headers.entries.firstOrNull { it.key.equals("set-auth-token", ignoreCase = true) }
            ?.value?.trim()?.takeIf { it.isNotEmpty() }?.let { return it }
        if (!body.isNullOrBlank()) {
            val t = runCatching { JSONObject(body).optString("token") }.getOrNull()
            if (!t.isNullOrBlank()) return t.trim()
        }
        return null
    }

    /** Valore COMPLETO del cookie di sessione firmato dagli header Set-Cookie. */
    fun cookieSessioneDaRisposta(headers: Map<String, String>): String? {
        for ((name, value) in headers) {
            if (!name.equals("set-cookie", ignoreCase = true)) continue
            val marker = "$SESSION_COOKIE_NAME="
            val start = value.indexOf(marker)
            if (start < 0) continue
            val rest = value.substring(start + marker.length)
            val end = rest.indexOf(';').let { if (it < 0) rest.length else it }
            return rest.substring(0, end).trim().takeIf { it.isNotEmpty() }
        }
        return null
    }

    /** GET {auth}/token col cookie di sessione → JWT. Null senza cookie. */
    fun richiestaTokenJwt(cookieSessione: String): RichiestaWorker? {
        val c = cookieSessione.trim()
        if (c.isEmpty()) return null
        return RichiestaWorker(
            method = "GET",
            url = "$NEON_AUTH_BASE_URL/token",
            headers = linkedMapOf(
                "Cookie" to "$SESSION_COOKIE_NAME=$c",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /** JWT dal corpo della risposta di /token (campo «token»). */
    fun jwtDaRispostaToken(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val t = runCatching { JSONObject(body).optString("token") }.getOrNull()
        return t?.trim()?.takeIf { it.isNotEmpty() }
    }

    /**
     * Scadenza del JWT (claim «exp», secondi) letta dal payload base64url —
     * stessa idea di EVO neonJwtExpiryEpochMs: serve a dichiarare la sessione
     * scaduta SENZA chiamate di rete. Null = JWT non leggibile, mai presunto valido.
     */
    fun jwtScadenzaEpochMs(jwt: String): Long? {
        val parts = jwt.trim().split(".")
        if (parts.size != 3) return null
        val payload = runCatching {
            String(Base64.getUrlDecoder().decode(parts[1]), Charsets.UTF_8)
        }.getOrNull() ?: return null
        val exp = runCatching { JSONObject(payload).optLong("exp", -1L) }.getOrNull() ?: return null
        return if (exp > 0) exp * 1000L else null
    }

    /** Sessione valida a [nowEpochMs] solo con JWT leggibile e non scaduto. */
    fun jwtValidoA(jwt: String, nowEpochMs: Long): Boolean {
        val exp = jwtScadenzaEpochMs(jwt) ?: return false
        return nowEpochMs < exp
    }
}
