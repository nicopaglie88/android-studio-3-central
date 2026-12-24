package it.evoluzione.evo4.data.remote

/**
 * Segnalino «Aggiorna» on-demand su Neon — lotto 497 (canale costruito e
 * provato end-to-end dalla linea Migrazione il 2026-12-24 ~18:05,
 * richiesta both n. 1 evasa: Google +1.684 punti, Zepp applicato).
 *
 * Contratto (verificato in ~/workspace/migrazione/STATO.md):
 * - scrittura: POST {Data API}/refresh_requests col JWT della sessione,
 *   header Accept-Profile: evoluzione e Content-Profile: evoluzione,
 *   Prefer: return=representation, corpo {"family":"both"}
 *   (valori ammessi dal CHECK lato server: google | zepp | both);
 * - rilettura: GET /refresh_requests?id=eq.<id>&select=id,family,status,
 *   requested_at,handled_at — RLS owner-only: solo le proprie richieste;
 * - il poller VM scansiona le pending ogni 300 s e marca done/failed
 *   con handled_at: attesa in regime ~5 min + giri.
 *
 * Stati ONESTI: senza sessione valida nessuna richiesta parte e
 * l'esito e' NO_SESSION (mai REGISTERED presunto); rete/HTTP non 2xx
 * = NETWORK_ERROR distinto; «aggiornato» non si dichiara da qui:
 * la richiesta done dice solo che i fetcher hanno girato, i dati
 * nuovi si dichiarano arrivati solo quando letti in app (regola del
 * passo 479, ManualRefreshLogic.isUpdated).
 * Logica pura, verificabile su host; l'HTTP vero e' nel client.
 */
enum class RefreshRequestFamily(val wire: String) {
    GOOGLE("google"), ZEPP("zepp"), BOTH("both"),
}

/** Stato della richiesta come lo scrive il poller lato server. */
enum class RefreshRequestStatus { PENDING, DONE, FAILED, UNKNOWN }

data class RefreshRequestRecord(
    val id: Long,
    val family: String,
    val status: RefreshRequestStatus,
    val requestedAt: String?,
    val handledAt: String?,
)

/** Esito della registrazione della richiesta (mai presunto). */
enum class RefreshSignalSendOutcome { REGISTERED, NO_SESSION, NETWORK_ERROR }

data class RefreshSignalSendResult(
    val outcome: RefreshSignalSendOutcome,
    val request: RefreshRequestRecord? = null,
)

object RefreshRequestLogic {

    const val TABLE: String = "refresh_requests"

    /** Famiglie ammesse dal CHECK lato server: rifiuto locale fuori insieme. */
    fun isFamilyAllowed(family: String): Boolean =
        RefreshRequestFamily.values().any { it.wire == family }

    /** Corpo della POST: solo la famiglia, nessun dato sanitario. */
    fun requestBody(family: RefreshRequestFamily): String = "{\"family\":\"${family.wire}\"}"

    /**
     * Richiesta di scrittura PostgREST sulla Data API Neon, o null
     * senza JWT (nessuna richiesta parte senza sessione: NO_SESSION).
     */
    fun buildCreateRequest(config: SupabaseRestConfig, family: RefreshRequestFamily): NeonHttpRequest? {
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "POST",
            url = "$base/$TABLE",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Content-Profile" to config.schema,
                "Content-Type" to "application/json",
                "Prefer" to "return=representation",
            ),
            body = requestBody(family),
        )
    }

    /** Richiesta di rilettura della propria richiesta per id, o null senza JWT/id valido. */
    fun buildStatusRequest(config: SupabaseRestConfig, requestId: Long): NeonHttpRequest? {
        if (config.bearerToken.isBlank() || requestId <= 0) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = "$base/$TABLE?select=id,family,status,requested_at,handled_at&id=eq.$requestId",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /** Stato dal testo del server: valori fuori insieme = UNKNOWN, mai done presunto. */
    fun statusFromWire(raw: String?): RefreshRequestStatus = when (raw?.trim()?.lowercase()) {
        "pending" -> RefreshRequestStatus.PENDING
        "done" -> RefreshRequestStatus.DONE
        "failed" -> RefreshRequestStatus.FAILED
        else -> RefreshRequestStatus.UNKNOWN
    }

    /**
     * Parsa la risposta PostgREST (array con la riga creata/letta).
     * Formati guasti o vuoti = null dichiarato, mai un record inventato.
     */
    fun parseRecord(json: String?): RefreshRequestRecord? {
        if (json.isNullOrBlank()) return null
        val id = jsonFieldLong(json, "id") ?: return null
        val family = jsonFieldString(json, "family") ?: return null
        return RefreshRequestRecord(
            id = id,
            family = family,
            status = statusFromWire(jsonFieldString(json, "status")),
            requestedAt = jsonFieldString(json, "requested_at"),
            handledAt = jsonFieldString(json, "handled_at"),
        )
    }

    /** Esito della POST: 2xx con record leggibile = REGISTERED; tutto il resto NETWORK_ERROR. */
    fun sendResult(status: Int?, body: String?): RefreshSignalSendResult {
        if (status == null || status !in 200..299) {
            return RefreshSignalSendResult(RefreshSignalSendOutcome.NETWORK_ERROR)
        }
        val record = parseRecord(body)
            ?: return RefreshSignalSendResult(RefreshSignalSendOutcome.NETWORK_ERROR)
        return RefreshSignalSendResult(RefreshSignalSendOutcome.REGISTERED, record)
    }

    /**
     * Testo di stato in app dopo la registrazione e a ogni rilettura:
     * pending = in lavorazione; done = fetcher hanno girato (i dati si
     * dichiarano solo quando letti in app); failed = dichiarato.
     */
    fun statusText(record: RefreshRequestRecord): String = when (record.status) {
        RefreshRequestStatus.PENDING ->
            "Richiesta di aggiornamento n. ${record.id} registrata: i fetcher (Google Health e Zepp) la raccolgono entro pochi minuti. Non ancora aggiornato."
        RefreshRequestStatus.DONE ->
            "Richiesta n. ${record.id} completata dai fetcher (evasa ${record.handledAt ?: "—"}): i dati nuovi si dichiarano arrivati quando vengono letti in app."
        RefreshRequestStatus.FAILED ->
            "Richiesta n. ${record.id} NON riuscita lato server (evasa ${record.handledAt ?: "—"}): aggiornamento non avvenuto, resta la cadenza automatica."
        RefreshRequestStatus.UNKNOWN ->
            "Richiesta n. ${record.id}: stato lato server non riconosciuto, nessun aggiornamento dichiarato."
    }

    /** Testo quando la richiesta non e' partita per sessione assente/scaduta. */
    const val NO_SESSION_TEXT: String =
        "Richiesta server NON registrata: nessuna sessione Neon valida su questo dispositivo (serve l'accesso in Account). Resta la rilettura Health Connect locale e la cadenza automatica."

    /** Testo quando la registrazione e' stata tentata ma la rete/server non ha risposto a dovere. */
    const val NETWORK_ERROR_TEXT: String =
        "Registrazione della richiesta non riuscita (rete/server): la richiesta ai fetcher non e' partita. Riprova quando la rete risponde."

    // --- Lettura campi JSON minimale (stesso pattern di NeonAuthLogic) ---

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

    private fun jsonFieldLong(json: String, field: String): Long? {
        val key = "\"$field\""
        var idx = json.indexOf(key)
        while (idx >= 0) {
            var i = idx + key.length
            while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
            val start = i
            if (i < json.length && json[i] == '-') i++
            while (i < json.length && json[i].isDigit()) i++
            if (i > start && (i - start) > if (json.getOrNull(start) == '-') 1 else 0) {
                return json.substring(start, i).toLongOrNull()
            }
            idx = json.indexOf(key, idx + key.length)
        }
        return null
    }
}
