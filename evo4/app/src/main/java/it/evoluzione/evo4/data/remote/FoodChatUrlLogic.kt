package it.evoluzione.evo4.data.remote

/**
 * K8 forma primaria — lotto 881 (pacchetto K; decisione della principale
 * 2026-12-28 19:59, endpoint attivo ritorno chat 2 20:03).
 *
 * L'URL esatto della conversazione «Inserimento Alimenti» NON sta
 * nell'app e NON sta nel repository pubblico: vive solo lato server nel
 * Worker «evo-canale» di Nicola. Al tocco sulla scheda Diario l'app lo
 * chiede al Worker: POST
 * https://evo-canale.nicopaglie.workers.dev/diario/chat-url con header
 * Authorization: Bearer <JWT utente> e nessun corpo. Risposta vera
 * verificata sulla rotta: 200 {"url": "<URL esatto>"} (solo quel
 * campo); 401 senza JWT e con JWT fabbricato; l'URL non compare in
 * nessuna risposta di errore.
 *
 * Stati ONESTI: l'apertura avviene solo con un URL https ricevuto a
 * 200; ogni altro esito (401, errore di rete, corpo senza url) NON
 * apre nulla e dichiara il suo caso, mai un collegamento presunto.
 * Il JWT vive solo nell'header di questa richiesta: mai in URL, log
 * o testi di stato. Logica pura; l'HTTP vero e' nel client.
 */
object FoodChatUrlLogic {

    const val CHAT_URL_ENDPOINT: String =
        "https://evo-canale.nicopaglie.workers.dev/diario/chat-url"

    /**
     * Richiesta POST dell'URL chat, o null se il JWT manca (nessuna
     * richiesta parte senza sessione: NO_SESSION lato client).
     */
    fun buildRequest(jwt: String): NeonHttpRequest? {
        val token = jwt.trim()
        if (token.isEmpty()) return null
        return NeonHttpRequest(
            method = "POST",
            url = CHAT_URL_ENDPOINT,
            headers = linkedMapOf(
                "Authorization" to "Bearer $token",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /**
     * URL da aprire, solo a 200 con campo «url» https non vuoto;
     * null in ogni altro caso (401 compreso: sessione non accettata).
     */
    fun parseResponse(httpStatus: Int?, body: String?): String? {
        if (httpStatus == null || httpStatus !in 200..299) return null
        if (body.isNullOrBlank()) return null
        val url = jsonFieldString(body, "url")?.trim().orEmpty()
        return if (url.startsWith("https://")) url else null
    }

    /** Testo quando la richiesta non parte per sessione assente. */
    const val NO_SESSION_TEXT: String =
        "Chat pasti non aperta: nessuna sessione valida su questo dispositivo (serve l'accesso in Account)."

    /** Testo quando il Worker non restituisce un URL apribile. */
    const val NO_URL_TEXT: String =
        "Chat pasti non aperta: il canale non ha restituito l'indirizzo della chat (sessione scaduta o risposta non valida)."

    /** Testo quando la chiamata al canale non ha risposta di rete. */
    const val NETWORK_ERROR_TEXT: String =
        "Chat pasti non aperta: canale non raggiungibile. Riprova quando la rete risponde."

    // --- Lettura campi JSON minimale (stesso pattern di MealDelegateLogic) ---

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
}
