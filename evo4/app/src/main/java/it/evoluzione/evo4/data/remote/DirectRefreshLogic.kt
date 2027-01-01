package it.evoluzione.evo4.data.remote

/**
 * Aggiorna DIRETTO via Worker «evo-canale» — lotto 836 (decisione di
 * Nicola 2026-12-28 10:23, interfaccia della chat 2 del 10:30,
 * priorita' 1 del programma a sei lotti del 10:54).
 *
 * Contratto (provato dalla chat 2 sulle rotte vere, giro completo
 * 25 s): POST https://evo-canale.nicopaglie.workers.dev/aggiorna-ora
 * con header Authorization: Bearer <JWT Neon dell'utente loggato>,
 * nessun corpo. L'operazione composita lato Worker scarica Google
 * Health (finestra fresca 48 h SOLO su questa via manuale), elabora
 * e gira il ponte Zepp, saltando richiesta/attesa poller/claim/VM.
 * L'app richiama finche' la risposta dice stato="in_corso" (attese
 * tipiche 1-3 chiamate; campi fase, tipi_fatti/tipi_totali, punti,
 * durata_ms). Finali: "aggiornato" | "aggiornato_parziale" (dettagli
 * negli errori/note lato Worker) | "errore_auth" (consenso Google
 * caduto); HTTP 401 = JWT invalido/scaduto.
 *
 * Stati ONESTI: «aggiornato» si dichiara solo sullo stato finale del
 * Worker E i dati si dichiarano arrivati quando letti in app (il
 * flusso manualRefresh rilegge in locale dopo il giro, come sempre);
 * risposte illeggibili o stati fuori insieme = UNKNOWN, mai un
 * aggiornato presunto. Logica pura; l'HTTP vero e' nel client.
 */
enum class DirectRefreshState { IN_CORSO, AGGIORNATO, AGGIORNATO_PARZIALE, ERRORE_AUTH, ERRORE_CANALE, UNKNOWN }

data class DirectRefreshStatus(
    val state: DirectRefreshState,
    val fase: String? = null,
    val tipiFatti: Long? = null,
    val tipiTotali: Long? = null,
    val punti: Long? = null,
    val durataMs: Long? = null,
    /** Lotto 893 (E82): istanti per tipo dell'ultimo punto che Google aveva a quel giro (`ultimi_punti`). */
    val ultimiPunti: Map<String, String> = emptyMap(),
    /** Lotto 893 (E82): istante della pesata piu' recente nella nuvola Zepp (`zepp.ultima_pesata`). */
    val zeppUltimaPesata: String? = null,
    /** Lotto 893 (E82, B5 lato Worker): marca ISO dell'ultima elaborazione riuscita (`freschezza_elaborazione`). */
    val freschezzaElaborazione: String? = null,
    /** Lotto 1004 (E129): codice HTTP della risposta di errore del canale (solo per ERRORE_CANALE). */
    val httpErrore: Int? = null,
    /** Lotto 1004 (E129): causa dichiarata dal Worker nel corpo errore (`error`), se presente. */
    val erroreCanale: String? = null,
)

object DirectRefreshLogic {

    const val WORKER_URL: String = "https://evo-canale.nicopaglie.workers.dev/aggiorna-ora"

    /** Attesa tra una richiamata e l'altra mentre il giro e' in_corso. */
    const val POLL_INTERVAL_MS: Long = 3_000L

    /** Tetto richiamate: il giro provato dura ~25 s; oltre ~3 minuti si dichiara il tetto, mai un successo. */
    const val MAX_POLLS: Int = 60

    /**
     * Richiesta POST al Worker col JWT della sessione, o null senza
     * JWT (nessuna richiesta parte senza sessione: NO_SESSION).
     * Token solo nell'header, mai in URL.
     */
    fun buildRequest(jwt: String): NeonHttpRequest? {
        if (jwt.isBlank()) return null
        return NeonHttpRequest(
            method = "POST",
            url = WORKER_URL,
            headers = linkedMapOf(
                "Authorization" to "Bearer $jwt",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /** Si richiama solo mentre il Worker dichiara il giro in corso. */
    fun shouldPollAgain(state: DirectRefreshState): Boolean = state == DirectRefreshState.IN_CORSO

    /**
     * Parsa la risposta del Worker. HTTP 401 = ERRORE_AUTH qualunque
     * sia il corpo; non-2xx diversi = ERRORE_CANALE (lotto 1004:
     * codice e causa dichiarati); corpo illeggibile o stato fuori
     * insieme su 2xx = UNKNOWN (mai aggiornato presunto).
     */
    fun parseResponse(httpStatus: Int?, body: String?): DirectRefreshStatus {
        if (httpStatus == 401) return DirectRefreshStatus(DirectRefreshState.ERRORE_AUTH)
        // Lotto 1004 (E129, fuga riprova 1206): un non-2xx e' un ERRORE
        // DEL CANALE riconosciuto (codice HTTP + causa `error` del corpo
        // se presente: es. 502 «Too many subrequests» della fetta di
        // elaborazione), NON una «risposta non riconosciuta»: UNKNOWN
        // resta solo per 2xx con stato fuori insieme o corpo illeggibile.
        if (httpStatus == null || httpStatus !in 200..299) {
            return DirectRefreshStatus(
                state = DirectRefreshState.ERRORE_CANALE,
                httpErrore = httpStatus,
                erroreCanale = body?.takeIf { it.isNotBlank() }
                    ?.let { jsonFieldString(it, "error") }?.trim()?.take(200),
            )
        }
        val stato = if (body.isNullOrBlank()) null else jsonFieldString(body, "stato")
        val state = when (stato?.trim()?.lowercase()) {
            "in_corso" -> DirectRefreshState.IN_CORSO
            "aggiornato" -> DirectRefreshState.AGGIORNATO
            "aggiornato_parziale" -> DirectRefreshState.AGGIORNATO_PARZIALE
            "errore_auth" -> DirectRefreshState.ERRORE_AUTH
            else -> DirectRefreshState.UNKNOWN
        }
        if (body.isNullOrBlank()) return DirectRefreshStatus(state)
        return DirectRefreshStatus(
            state = state,
            fase = jsonFieldString(body, "fase"),
            tipiFatti = jsonFieldLong(body, "tipi_fatti"),
            tipiTotali = jsonFieldLong(body, "tipi_totali"),
            punti = jsonFieldLong(body, "punti"),
            durataMs = jsonFieldLong(body, "durata_ms"),
            ultimiPunti = parseUltimiPunti(body),
            zeppUltimaPesata = jsonObjectText(body, "zepp")?.let { jsonFieldString(it, "ultima_pesata") },
            // Lotto 1000 (E129): il Worker manda freschezza_elaborazione
            // come OGGETTO {at, fonte, giorni} (readElabFresh): la forma
            // stringa resta il primo tentativo, poi si legge `at`
            // dall'oggetto; oggetto senza at leggibile = null.
            freschezzaElaborazione = jsonFieldString(body, "freschezza_elaborazione")
                ?: jsonObjectText(body, "freschezza_elaborazione")?.let { jsonFieldString(it, "at") },
        )
    }

    /** Oggetto `ultimi_punti` {tipo: istante ISO}: coppie leggibili; malformato = mappa vuota, mai inventata. */
    fun parseUltimiPunti(body: String): Map<String, String> {
        val obj = jsonObjectText(body, "ultimi_punti") ?: return emptyMap()
        val out = linkedMapOf<String, String>()
        var i = 0
        while (i < obj.length) {
            val q1 = obj.indexOf('"', i)
            if (q1 < 0) break
            val q2 = obj.indexOf('"', q1 + 1)
            if (q2 < 0) break
            val key = obj.substring(q1 + 1, q2)
            var j = q2 + 1
            while (j < obj.length && (obj[j].isWhitespace() || obj[j] == ':')) j++
            if (j < obj.length && obj[j] == '"') {
                val q3 = obj.indexOf('"', j + 1)
                if (q3 < 0) break
                out[key] = obj.substring(j + 1, q3)
                i = q3 + 1
            } else {
                i = q2 + 1
            }
        }
        return out
    }

    /** Istante piu' recente tra gli ultimi punti per tipo; null se nessuno e' un istante leggibile. */
    fun latestSourceInstant(ultimiPunti: Map<String, String>): java.time.Instant? =
        ultimiPunti.values.mapNotNull { runCatching { java.time.Instant.parse(it) }.getOrNull() }.maxOrNull()

    private val SOURCE_FORMAT: java.time.format.DateTimeFormatter =
        java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm")

    /** Istante ISO → «dd/MM HH:mm» Europe/Rome; illeggibile = null (mai un'ora inventata). */
    fun formatSourceInstant(iso: String?): String? {
        val instant = iso?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() } ?: return null
        return SOURCE_FORMAT.format(instant.atZone(java.time.ZoneId.of("Europe/Rome")))
    }

    /**
     * Riga «ultimo dato alla fonte» (E82): dice FINO A QUANDO la fonte
     * aveva dati a quel giro, distinguendo un ritardo della fonte da
     * un ritardo nostro. Null se la risposta non porta nessun dato di
     * freschezza leggibile.
     */
    fun sourceFreshnessLine(status: DirectRefreshStatus): String? {
        val parti = mutableListOf<String>()
        latestSourceInstant(status.ultimiPunti)?.let { latest ->
            formatSourceInstant(latest.toString())?.let { parti += "ultimo dato alla fonte Google: $it" }
        }
        formatSourceInstant(status.zeppUltimaPesata)?.let { parti += "ultima pesata nella nuvola Zepp: $it" }
        formatSourceInstant(status.freschezzaElaborazione)?.let { parti += "elaborazione aggiornata alle $it" }
        if (parti.isEmpty()) return null
        return "Freschezza alla fonte — " + parti.joinToString(" · ") +
            ". Se l'ora è indietro, la fonte non aveva ancora sincronizzato: non è l'app ferma."
    }

    private val SOURCE_TIME_FORMAT: java.time.format.DateTimeFormatter =
        java.time.format.DateTimeFormatter.ofPattern("HH:mm")

    /**
     * Orario breve «HH:mm» (Europe/Rome) dell'ultimo aggiornamento
     * dati esposto dal canale (lotto 911, E99/scheda n. 21): l'istante
     * piu' recente tra ultimo punto Google per tipo, freschezza
     * dell'elaborazione e ultima pesata Zepp. Nessun istante leggibile
     * -> null: mai un'ora inventata.
     */
    fun lastSourceTimeText(status: DirectRefreshStatus): String? {
        val candidates = listOfNotNull(
            latestSourceInstant(status.ultimiPunti),
            status.freschezzaElaborazione?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() },
            status.zeppUltimaPesata?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() },
        )
        val latest = candidates.maxOrNull() ?: return null
        return SOURCE_TIME_FORMAT.format(latest.atZone(java.time.ZoneId.of("Europe/Rome")))
    }

    /**
     * Orario «HH:mm» del SOLO canale Google Health (lotto 977, scheda
     * n. 32/E115): istante piu' recente tra ultimo punto per tipo
     * (`ultimi_punti`) e freschezza dell'elaborazione Worker
     * (`freschezza_elaborazione`). Nessun istante leggibile -> null:
     * la card Google Health non mostra orario, mai inventato.
     */
    fun googleSourceTimeText(status: DirectRefreshStatus): String? {
        val candidates = listOfNotNull(
            latestSourceInstant(status.ultimiPunti),
            status.freschezzaElaborazione?.let { runCatching { java.time.Instant.parse(it) }.getOrNull() },
        )
        val latest = candidates.maxOrNull() ?: return null
        return SOURCE_TIME_FORMAT.format(latest.atZone(java.time.ZoneId.of("Europe/Rome")))
    }

    /**
     * Orario «HH:mm» del SOLO canale Zepp (lotto 977, scheda n. 32):
     * istante della pesata piu' recente nella nuvola Zepp
     * (`zepp.ultima_pesata`) dell'ultimo giro. Assente/illeggibile ->
     * null: la card Zepp non mostra orario, mai inventato.
     */
    fun zeppSourceTimeText(status: DirectRefreshStatus): String? {
        val instant = status.zeppUltimaPesata?.let {
            runCatching { java.time.Instant.parse(it) }.getOrNull()
        } ?: return null
        return SOURCE_TIME_FORMAT.format(instant.atZone(java.time.ZoneId.of("Europe/Rome")))
    }

    /**
     * Lotto 1000 (E129): record persistente delle marche orarie
     * (combinata 911 · Google 977 · Zepp 977) per sopravvivere al
     * riavvio del processo. Formato a una riga «combinata|google|zepp»,
     * campo vuoto = marca assente. Serializzazione onesta: nessuna
     * marca = nessun record; record con campi non «HH:mm» validi o
     * con numero di campi diverso = scartato (null), mai mostrato.
     */
    data class SourceMarks(val combined: String?, val google: String?, val zepp: String?)

    private fun isMarkText(text: String?): Boolean {
        if (text == null || text.length != 5 || text[2] != ':') return false
        val hh = text.substring(0, 2).toIntOrNull() ?: return false
        val mm = text.substring(3, 5).toIntOrNull() ?: return false
        return hh in 0..23 && mm in 0..59
    }

    fun marksRecord(combined: String?, google: String?, zepp: String?): String? {
        if (!isMarkText(combined) && combined != null) return null
        if (!isMarkText(google) && google != null) return null
        if (!isMarkText(zepp) && zepp != null) return null
        if (combined == null && google == null && zepp == null) return null
        return listOf(combined ?: "", google ?: "", zepp ?: "").joinToString("|")
    }

    fun parseMarksRecord(record: String?): SourceMarks? {
        if (record.isNullOrBlank()) return null
        val parts = record.trim().split("|")
        if (parts.size != 3) return null
        val values = parts.map { it.ifEmpty { null } }
        if (values.any { it != null && !isMarkText(it) }) return null
        if (values.all { it == null }) return null
        return SourceMarks(values[0], values[1], values[2])
    }

    /** Testo di stato in app per l'esito REALE del giro diretto. */
    fun statusText(status: DirectRefreshStatus): String = when (status.state) {
        DirectRefreshState.IN_CORSO -> {
            val avanzamento = if (status.tipiFatti != null && status.tipiTotali != null) {
                " (fase ${status.fase ?: "in corso"}: tipi ${status.tipiFatti}/${status.tipiTotali}" +
                    (status.punti?.let { ", $it punti finora" } ?: "") + ")"
            } else ""
            "Aggiornamento diretto in corso$avanzamento: il giro sul canale di Nicola sta scaricando ed elaborando. Non ancora aggiornato."
        }
        DirectRefreshState.AGGIORNATO -> {
            val punti = status.punti?.let { "$it punti Google scaricati" } ?: "scarico Google completato"
            val durata = status.durataMs?.let { ", giro in ${it / 1000} s" } ?: ""
            val freschezza = sourceFreshnessLine(status)?.let { " $it" } ?: ""
            "Aggiornamento diretto completato: $punti$durata, elaborazione e bilancia Zepp nel giro. I dati nuovi si dichiarano arrivati quando vengono letti in app.$freschezza"
        }
        DirectRefreshState.AGGIORNATO_PARZIALE -> {
            val freschezza = sourceFreshnessLine(status)?.let { " $it" } ?: ""
            "Aggiornamento diretto completato solo in parte: alcuni tipi o una gamba del giro (Google/elaborazione/Zepp) non sono andati a segno. Vale ciò che è stato letto in app; il resto lo rimette a posto la cadenza automatica.$freschezza"
        }
        DirectRefreshState.ERRORE_AUTH ->
            "Aggiornamento diretto NON riuscito: sessione o consenso Google da rinnovare (errore di autenticazione lato canale). Nessun dato nuovo dichiarato; resta la cadenza automatica."
        DirectRefreshState.ERRORE_CANALE -> {
            val codice = status.httpErrore?.let { " (HTTP $it)" } ?: ""
            val causa = when {
                status.erroreCanale == null -> ""
                status.erroreCanale.contains("subrequests", ignoreCase = true) ->
                    ": limite di sottorichieste del canale raggiunto a giro in corso"
                else -> ": ${status.erroreCanale}"
            }
            "Aggiornamento diretto NON riuscito: il canale ha risposto con un errore$codice$causa. Giro non completato, nessun aggiornamento dichiarato. Resta la cadenza automatica."
        }
        DirectRefreshState.UNKNOWN ->
            "Aggiornamento diretto: risposta del canale non riconosciuta, nessun aggiornamento dichiarato. Resta la cadenza automatica."
    }

    /** Testo quando il giro diretto non e' partito per sessione assente/scaduta. */
    const val NO_SESSION_TEXT: String =
        "Aggiornamento diretto NON partito: nessuna sessione Neon valida su questo dispositivo (serve l'accesso in Account). Resta la rilettura Health Connect locale e la cadenza automatica."

    /** Testo quando la chiamata al canale non ha avuto risposta di rete. */
    const val NETWORK_ERROR_TEXT: String =
        "Aggiornamento diretto non riuscito (rete/canale non raggiungibile): il giro non e' partito. Riprova quando la rete risponde."

    /** Testo a tetto richiamate raggiunto con giro ancora dichiarato in corso. */
    const val TIMEOUT_TEXT: String =
        "Aggiornamento diretto ancora in corso lato canale oltre il tempo di attesa in app: non viene dichiarato aggiornato; i giri programmati rimettono comunque a posto i dati."

    // --- Lettura campi JSON minimale (stesso pattern di RefreshRequestLogic) ---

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

    /** Testo dell'oggetto JSON annidato sotto [field] (graffe bilanciate, stringhe rispettate); assente/malformato = null. */
    private fun jsonObjectText(json: String, field: String): String? {
        val key = "\"$field\""
        val idx = json.indexOf(key)
        if (idx < 0) return null
        var i = idx + key.length
        while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
        if (i >= json.length || json[i] != '{') return null
        var depth = 0
        var inString = false
        var j = i
        while (j < json.length) {
            val c = json[j]
            if (inString) {
                if (c == '\\') j++
                else if (c == '"') inString = false
            } else if (c == '"') inString = true
            else if (c == '{') depth++
            else if (c == '}') {
                depth--
                if (depth == 0) return json.substring(i, j + 1)
            }
            j++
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

/**
 * Lotto 877 (pacchetto K, punto K1): tempi per segmento del giro
 * «Aggiorna» misurati IN APP — decisione della principale 2026-12-28
 * 18:59 sul parere C.2 della chat 7: prima la misura per segmento,
 * poi le strategie A–D. Segmenti misurati qui (perimetro app):
 * canale = attesa del giro server (diretto /aggiorna-ora o segnalino
 * 497); invioNeon = gamba telefono→Neon (push schede/sedute +
 * cancellazioni); riletturaNeon = pull + storico daily_values da
 * Neon. I segmenti interni al Worker (scarico Google, punti
 * esaminati/scritti, elaborazione) NON sono visibili dall'app: li
 * strumenta la linea Migrazione sul Worker. Health Connect parte
 * asincrono nel giro: il suo tempo NON e' misurato qui e la riga lo
 * dichiara — mai un tempo inventato. Logica pura, provata su host.
 */
data class RefreshSegmentTimes(
    val canaleMs: Long? = null,
    val invioNeonMs: Long? = null,
    val riletturaNeonMs: Long? = null,
)

object RefreshSegmentLogic {

    /** Millisecondi tra due nanoTime; mai negativi. */
    fun elapsedMs(startNanos: Long, endNanos: Long): Long =
        ((endNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)

    /** Formato secondi con un decimale, separatore italiano, da interi (niente locale). */
    fun fmtMs(ms: Long?): String {
        if (ms == null) return "n/d"
        val decimi = (ms + 50L) / 100L
        return "${decimi / 10L},${decimi % 10L} s"
    }

    /** Etichetta del segmento misurato piu' lungo, o null se nessuno e' misurato. */
    fun dominantLabel(times: RefreshSegmentTimes): String? {
        val misurati = listOfNotNull(
            times.canaleMs?.let { "canale (giro server)" to it },
            times.invioNeonMs?.let { "invio telefono→Neon" to it },
            times.riletturaNeonMs?.let { "rilettura da Neon" to it },
        )
        return misurati.maxByOrNull { it.second }?.first
    }

    /** Totale dei soli segmenti misurati; null se nessuno e' misurato. */
    fun measuredTotalMs(times: RefreshSegmentTimes): Long? {
        val parti = listOfNotNull(times.canaleMs, times.invioNeonMs, times.riletturaNeonMs)
        return if (parti.isEmpty()) null else parti.sum()
    }

    /**
     * Riga diagnostica appesa all'esito del giro: tempi per segmento,
     * totale misurato e segmento dominante. Health Connect dichiarato
     * non misurato (lettura asincrona, esito nella sua card).
     */
    fun segmentLine(times: RefreshSegmentTimes): String {
        val dominante = dominantLabel(times)?.let { " Dominante: $it." } ?: ""
        return "Tempi del giro per segmento (misura K1): canale ${fmtMs(times.canaleMs)} · " +
            "invio telefono→Neon ${fmtMs(times.invioNeonMs)} · " +
            "rilettura da Neon ${fmtMs(times.riletturaNeonMs)} · " +
            "totale misurato ${fmtMs(measuredTotalMs(times))}.$dominante " +
            "Health Connect non misurato in questa riga (lettura asincrona, esito nella sua card); " +
            "i segmenti interni al canale (scarico Google, elaborazione) si leggono dai log del canale."
    }
}
