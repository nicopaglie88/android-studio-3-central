package it.evoluzione.evo4.data.remote

/**
 * «Collega chat pasti» — lotto 838 (fronte E79, programma sei lotti
 * voce 2; dossier 2026-12-28 09:44/09:49/10:16).
 *
 * Contratto (alla fonte nel Worker evo-canale di Nicola, provato
 * sulle rotte vere dalle chat 1/2): POST
 * https://evo-canale.nicopaglie.workers.dev/diario/delega con corpo
 * JSON {"jwt": <JWT Neon dell'utente loggato>, "sessionToken":
 * <token di sessione Neon Auth>} (il JWT vale anche da header
 * Bearer). Il Worker verifica il JWT con una lettura Data API,
 * conserva SOLO il token di sessione (tabella canale_deleghe,
 * RLS owner-only) e conia JWT freschi al momento via Neon Auth
 * /token: mai impersonazione, mai ruolo admin per i pasti.
 * Risposte: 200 {"ok":true,"delega":"attiva"} | 400 dati mancanti |
 * 401 JWT non valido.
 *
 * Stati ONESTI: «collegata» solo su 200 con ok=true e
 * delega="attiva"; HTTP non-200 diversi da 400/401 = ERRORE_CANALE
 * (lotto 1005, E130: codice e causa dichiarati); risposte 2xx
 * illeggibili o fuori insieme = UNKNOWN; mai attiva presunta.
 * I token vivono solo nell'header e nel corpo di questa richiesta:
 * mai in URL, log o testi di stato. Logica pura; l'HTTP vero e'
 * nel client.
 */
enum class MealDelegateState { ATTIVA, JWT_NON_VALIDO, DATI_MANCANTI, ERRORE_CANALE, UNKNOWN }

/** Esito completo della delega: stato + codice/causa dell'errore del canale (lotto 1005, E130). */
data class MealDelegateStatus(
    val state: MealDelegateState,
    /** Codice HTTP della risposta di errore del canale (solo per ERRORE_CANALE). */
    val httpErrore: Int? = null,
    /** Causa dichiarata dal Worker nel corpo errore (`error`), se presente. */
    val erroreCanale: String? = null,
)

/** Credenziali di delega: JWT corrente + token di sessione salvato. */
data class MealDelegateCredentials(
    val jwt: String,
    val sessionToken: String,
)

object MealDelegateLogic {

    const val DELEGA_URL: String = "https://evo-canale.nicopaglie.workers.dev/diario/delega"

    /**
     * Richiesta POST di delega, o null se JWT o token di sessione
     * mancano (nessuna richiesta parte senza sessione completa:
     * NO_SESSION lato client).
     */
    fun buildRequest(credentials: MealDelegateCredentials): NeonHttpRequest? {
        val jwt = credentials.jwt.trim()
        val sessionToken = credentials.sessionToken.trim()
        if (jwt.isEmpty() || sessionToken.isEmpty()) return null
        val body = "{\"jwt\":\"" + jsonEscape(jwt) +
            "\",\"sessionToken\":\"" + jsonEscape(sessionToken) + "\"}"
        return NeonHttpRequest(
            method = "POST",
            url = DELEGA_URL,
            headers = linkedMapOf(
                "Authorization" to "Bearer $jwt",
                "Content-Type" to "application/json",
                "Accept" to "application/json",
            ),
            body = body,
        )
    }

    /** Parsa la risposta del Worker: attiva SOLO a 200+ok+delega attiva. */
    fun parseResponse(httpStatus: Int?, body: String?): MealDelegateState =
        parseStatus(httpStatus, body).state

    /**
     * Lotto 1005 (E130, fratello di E129/lotto 1004 — metodo K): un
     * non-2xx diverso da 400/401 e' un ERRORE DEL CANALE riconosciuto
     * (codice HTTP + causa `error` del corpo se presente), NON una
     * «risposta non riconosciuta»: UNKNOWN resta solo per status
     * nullo (nessuna risposta), 2xx illeggibile o fuori insieme.
     */
    fun parseStatus(httpStatus: Int?, body: String?): MealDelegateStatus {
        if (httpStatus == 401) return MealDelegateStatus(MealDelegateState.JWT_NON_VALIDO)
        if (httpStatus == 400) return MealDelegateStatus(MealDelegateState.DATI_MANCANTI)
        if (httpStatus == null) return MealDelegateStatus(MealDelegateState.UNKNOWN)
        if (httpStatus !in 200..299) {
            return MealDelegateStatus(
                state = MealDelegateState.ERRORE_CANALE,
                httpErrore = httpStatus,
                erroreCanale = body?.takeIf { it.isNotBlank() }
                    ?.let { jsonFieldString(it, "error") }?.trim()?.take(200),
            )
        }
        if (body.isNullOrBlank()) return MealDelegateStatus(MealDelegateState.UNKNOWN)
        val ok = jsonFieldBoolean(body, "ok") ?: return MealDelegateStatus(MealDelegateState.UNKNOWN)
        val delega = jsonFieldString(body, "delega")
        return if (ok && delega?.trim()?.lowercase() == "attiva") {
            MealDelegateStatus(MealDelegateState.ATTIVA)
        } else {
            MealDelegateStatus(MealDelegateState.UNKNOWN)
        }
    }

    /** Testo di stato in app per l'esito REALE della delega. */
    fun statusText(state: MealDelegateState): String = when (state) {
        MealDelegateState.ATTIVA ->
            "Chat pasti collegata: la delega è attiva sul canale di Nicola. I pasti dettati nella chat collegata arrivano nel Diario alla riapertura."
        MealDelegateState.JWT_NON_VALIDO ->
            "Chat pasti NON collegata: la sessione non è stata accettata dal canale (accesso scaduto). Rifai l'accesso in Account e riprova."
        MealDelegateState.DATI_MANCANTI ->
            "Chat pasti NON collegata: il canale ha rifiutato la richiesta per dati di sessione mancanti. Rifai l'accesso in Account e riprova."
        MealDelegateState.ERRORE_CANALE ->
            "Chat pasti NON collegata: il canale ha risposto con un errore, nessun collegamento dichiarato. Riprova più tardi."
        MealDelegateState.UNKNOWN ->
            "Chat pasti: risposta del canale non riconosciuta, nessun collegamento dichiarato. Riprova più tardi."
    }

    /** Testo di stato con codice e causa dell'errore del canale (lotto 1005, E130). */
    fun statusText(status: MealDelegateStatus): String {
        if (status.state != MealDelegateState.ERRORE_CANALE) return statusText(status.state)
        val codice = status.httpErrore?.let { " (HTTP $it)" } ?: ""
        val causa = when {
            status.erroreCanale == null -> ""
            status.erroreCanale.contains("subrequests", ignoreCase = true) ->
                ": limite di sottorichieste del canale raggiunto"
            else -> ": ${status.erroreCanale}"
        }
        return "Chat pasti NON collegata: il canale ha risposto con un errore$codice$causa. Nessun collegamento dichiarato. Riprova più tardi."
    }

    /** Testo quando la delega non parte per sessione assente/incompleta. */
    const val NO_SESSION_TEXT: String =
        "Chat pasti NON collegata: nessuna sessione valida su questo dispositivo (serve l'accesso in Account)."

    /** Testo quando la chiamata al canale non ha risposta di rete. */
    const val NETWORK_ERROR_TEXT: String =
        "Chat pasti non collegata (rete/canale non raggiungibile): la delega non è partita. Riprova quando la rete risponde."

    // --- Lettura campi JSON minimale (stesso pattern di DirectRefreshLogic) ---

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

    private fun jsonFieldString(json: String, field: String): String? {
        val key = "\"$field\""
        var idx = json.indexOf(key)
        while (idx >= 0) {
            var i = idx + key.length
            while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
            if (i < json.length && json[i] == '"') {
                val sb = StringBuilder()
                i++
                while (i < json.length) {
                    val c = json[i]
                    if (c == '\\' && i + 1 < json.length) { sb.append(json[i + 1]); i += 2 }
                    else if (c == '"') return sb.toString()
                    else { sb.append(c); i++ }
                }
                return null
            }
            idx = json.indexOf(key, idx + key.length)
        }
        return null
    }

    private fun jsonFieldBoolean(json: String, field: String): Boolean? {
        val key = "\"$field\""
        var idx = json.indexOf(key)
        while (idx >= 0) {
            var i = idx + key.length
            while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
            if (json.startsWith("true", i)) return true
            if (json.startsWith("false", i)) return false
            idx = json.indexOf(key, idx + key.length)
        }
        return null
    }
}
