package it.evoluzione.evo4.data.remote

/**
 * Canale «Aggiornamenti» via Worker — lotto 916 (E98, scheda n. 20
 * «APK Yoghi»; forma tecnica della linea registrata in FRONTI E98).
 *
 * L'app NON sfoglia Drive: chiede al Worker «evo-canale» di Nicola
 * l'ultima build pubblicata nella cartella Drive «APK Yoghi»:
 * GET https://evo-canale.nicopaglie.workers.dev/aggiornamenti/ultima-build
 * con header Authorization: Bearer <JWT utente>. Risposta attesa:
 * {"release": 1105, "fileName": "EVO4-1105.apk", "url": "https://…"}
 * (release anche come stringa; nome anche in «nome»; url facoltativo).
 *
 * Stati ONESTI (mai esiti inventati):
 * - l'endpoint NON e' ancora attivo lato Worker (attuazione chat 2):
 *   oggi la rotta risponde col JSON di stato generico del Worker,
 *   senza dati di build → CHANNEL_NOT_ACTIVE dichiarato, MAI un
 *   «sei aggiornato» presunto da una risposta senza dati;
 * - UP_TO_DATE solo da una risposta VALIDA con release <= installata;
 * - UPDATE_AVAILABLE solo con release strettamente maggiore: il
 *   nome file deve essere coerente («EVO4-<release>.apk») e l'URL,
 *   se dichiarato, deve essere https; senza URL dichiarato il tasto
 *   di scaricamento non viene inventato (resta il nome del file).
 * Il JWT vive solo nell'header: mai in URL, log o testi di stato.
 * Logica pura; l'HTTP vero e' in [UpdateChannelHttpClient].
 */
object UpdateChannelLogic {

    const val LATEST_BUILD_ENDPOINT: String =
        "https://evo-canale.nicopaglie.workers.dev/aggiornamenti/ultima-build"

    /** Ultima build dichiarata dal canale, gia' validata. */
    data class LatestBuild(
        val release: Int,
        val fileName: String,
        val url: String?,
    )

    enum class ChannelStatus {
        NOT_CHECKED, CHECKING, CHANNEL_NOT_ACTIVE, UP_TO_DATE,
        UPDATE_AVAILABLE, NO_SESSION, NETWORK_ERROR,
    }

    /** Stato del canale mostrato nella sezione Aggiornamenti. */
    data class UpdateChannelState(
        val status: ChannelStatus = ChannelStatus.NOT_CHECKED,
        val latest: LatestBuild? = null,
        val statusText: String = "Controllo aggiornamenti non ancora eseguito: usa «Controlla aggiornamenti».",
    ) {
        /** URL di scaricamento apribile: solo a aggiornamento disponibile con URL dichiarato. */
        val downloadUrl: String?
            get() = if (status == ChannelStatus.UPDATE_AVAILABLE) latest?.url else null
    }

    /** Numero di release da un'etichetta «EVO4-<n>»; null = non leggibile, mai presunto. */
    fun parseReleaseLabel(label: String?): Int? {
        val m = Regex("""EVO4-(\d+)""").find(label?.trim().orEmpty()) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    /** Nome file atteso per una release: «EVO4-<release>.apk». */
    fun expectedFileName(release: Int): String = "EVO4-$release.apk"

    /**
     * Richiesta GET dell'ultima build, o null se il JWT manca
     * (nessuna richiesta parte senza sessione: NO_SESSION lato client).
     */
    fun buildRequest(jwt: String): NeonHttpRequest? {
        val token = jwt.trim()
        if (token.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = LATEST_BUILD_ENDPOINT,
            headers = linkedMapOf(
                "Authorization" to "Bearer $token",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /**
     * Ultima build SOLO da una risposta 2xx con dati validi: release
     * numerica > 0 (numero o stringa), nome file — se dichiarato —
     * coerente con la release, URL — se dichiarato — https. Ogni
     * altro corpo (stato generico del Worker, errori, campi mancanti
     * o incoerenti) = null: il canale non ha dichiarato nessuna build.
     */
    fun parseLatestBuild(httpStatus: Int?, body: String?): LatestBuild? {
        if (httpStatus == null || httpStatus !in 200..299) return null
        if (body.isNullOrBlank()) return null
        val release = jsonFieldInt(body, "release") ?: return null
        if (release <= 0) return null
        val declaredName = (jsonFieldString(body, "fileName") ?: jsonFieldString(body, "nome"))
            ?.trim()?.takeIf { it.isNotEmpty() }
        if (declaredName != null && declaredName != expectedFileName(release)) return null
        val url = jsonFieldString(body, "url")?.trim()?.takeIf { it.isNotEmpty() }
        if (url != null && !url.startsWith("https://")) return null
        return LatestBuild(release = release, fileName = declaredName ?: expectedFileName(release), url = url)
    }

    /** Stato canale da un esito di trasporto + release installata (null = non leggibile). */
    fun stateFromCall(call: UpdateChannelCall, installedRelease: Int?): UpdateChannelState =
        when (call.outcome) {
            UpdateChannelCallOutcome.NO_SESSION -> UpdateChannelState(
                status = ChannelStatus.NO_SESSION,
                statusText = "Controllo non eseguito: nessuna sessione valida su questo dispositivo (serve l'accesso in Account).",
            )
            UpdateChannelCallOutcome.NETWORK_ERROR -> UpdateChannelState(
                status = ChannelStatus.NETWORK_ERROR,
                statusText = "Controllo non riuscito: canale non raggiungibile. Riprova quando la rete risponde.",
            )
            UpdateChannelCallOutcome.OK -> {
                val latest = call.latest
                when {
                    latest == null -> UpdateChannelState(
                        status = ChannelStatus.CHANNEL_NOT_ACTIVE,
                        statusText = "Canale aggiornamenti non ancora attivo: il server non ha dichiarato nessuna build. " +
                            "Gli aggiornamenti restano quelli consegnati nella cartella «APK Yoghi» su Drive.",
                    )
                    installedRelease == null -> UpdateChannelState(
                        status = ChannelStatus.CHANNEL_NOT_ACTIVE,
                        latest = latest,
                        statusText = "Il canale dichiara ${latest.fileName}, ma la release installata non è leggibile: confronto non possibile, mai presunto.",
                    )
                    latest.release > installedRelease -> UpdateChannelState(
                        status = ChannelStatus.UPDATE_AVAILABLE,
                        latest = latest,
                        statusText = if (latest.url != null) {
                            "Aggiornamento disponibile: ${latest.fileName}. Scaricalo col tasto verde qui sotto."
                        } else {
                            "Aggiornamento disponibile: ${latest.fileName} nella cartella «APK Yoghi» su Drive (il canale non ha dichiarato il collegamento diretto)."
                        },
                    )
                    else -> UpdateChannelState(
                        status = ChannelStatus.UP_TO_DATE,
                        latest = latest,
                        statusText = "Nessun aggiornamento: l'ultima build dichiarata dal canale è EVO4-${latest.release}, quella installata è EVO4-$installedRelease.",
                    )
                }
            }
        }

    // --- Lettura campi JSON minimale (stesso pattern di FoodChatUrlLogic) ---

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

    /** Campo numerico intero, accettato come numero JSON o come stringa di sole cifre. */
    private fun jsonFieldInt(json: String, field: String): Int? {
        jsonFieldString(json, field)?.trim()?.toIntOrNull()?.let { return it }
        val key = "\"$field\""
        var idx = json.indexOf(key)
        while (idx >= 0) {
            var i = idx + key.length
            while (i < json.length && (json[i].isWhitespace() || json[i] == ':')) i++
            val start = i
            if (i < json.length && json[i] == '-') i++
            while (i < json.length && json[i].isDigit()) i++
            if (i > start && (i - start > 1 || json[start].isDigit())) {
                return json.substring(start, i).toIntOrNull()
            }
            idx = json.indexOf(key, idx + key.length)
        }
        return null
    }
}
