package it.evoluzione.evo4.data.remote

/**
 * Canale «Aggiornamenti» allineato al SISTEMA AGGIORNAMENTI UNICO
 * (lotto 997, E127; regola di Nicola 2026-12-31: offerte nel
 * manifesto + installazione silenziosa via Remote per TUTTE le app
 * Yoghi). Sostituisce il canale del lotto 916 (E98), che leggeva la
 * rotta dedicata mai attivata lato Worker e proponeva lo
 * scaricamento dall'app con scheda installer: forme superate.
 *
 * La fonte viva e' il manifesto unico del Worker «evo-canale»:
 * GET https://evo-canale.nicopaglie.workers.dev/aggiornamenti
 * con header Authorization: Bearer <JWT utente>. Forma del
 * manifesto (contratto verificato alla fonte): per ogni app una
 * voce con «package» e gli oggetti «latest» (official) e
 * «latest_candidate», ciascuno con version_code, version_name,
 * url, sha256, state, published_at. Questa logica legge SOLO la
 * voce del pacchetto EVO e SOLO il suo «latest» official —
 * «latest_candidate» e' ignorato, come nel parser YOGHI.
 *
 * Semantica del sistema unico, dichiarata nei testi di stato:
 * - PARITA' (latest == installata): NESSUN INTERVENTO — a parita'
 *   di versione il sistema non installa nulla;
 * - latest > installata: offerta nel manifesto — l'installazione
 *   e' SILENZIOSA e la fa il ponte YOGHI/Remote (download e
 *   verifica sha lato Remote); da questa app non si scarica e non
 *   si installa nulla; se l'app e' in primo piano l'installazione
 *   parte quando esce dal primo piano (commit differito);
 * - latest < installata: mai un downgrade proposto.
 *
 * Stati ONESTI (mai esiti inventati): un'offerta esiste solo da
 * una riga manifesto valida — version_code > 0, url https e
 * sha256 di 64 cifre hex (il manifesto pubblica solo righe con
 * sha). Ogni altro corpo (stato generico del Worker, voce EVO
 * assente, campi incoerenti) = nessuna offerta dichiarata, mai un
 * «sei aggiornato» presunto. Il JWT vive solo nell'header: mai in
 * URL, log o testi di stato. Logica pura; l'HTTP vero e' in
 * [UpdateChannelHttpClient].
 */
object UpdateChannelLogic {

    const val MANIFEST_ENDPOINT: String =
        "https://evo-canale.nicopaglie.workers.dev/aggiornamenti"

    /** Pacchetto di questa app nel manifesto unico. */
    const val EVO_PACKAGE: String = "it.evoluzione.evo4"

    /** Offerta EVO dichiarata dal manifesto (solo «latest» official, gia' validata). */
    data class LatestBuild(
        val release: Int,
        val fileName: String,
        val url: String?,
        val versionName: String? = null,
        val sha256: String? = null,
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
    )

    /** Numero di release da un'etichetta «EVO4-<n>»; null = non leggibile, mai presunto. */
    fun parseReleaseLabel(label: String?): Int? {
        val m = Regex("""EVO4-(\d+)""").find(label?.trim().orEmpty()) ?: return null
        return m.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
    }

    /** Nome file atteso per una release: «EVO4-<release>.apk». */
    fun expectedFileName(release: Int): String = "EVO4-$release.apk"

    /**
     * Richiesta GET del manifesto unico, o null se il JWT manca
     * (nessuna richiesta parte senza sessione: NO_SESSION lato client).
     */
    fun buildRequest(jwt: String): NeonHttpRequest? {
        val token = jwt.trim()
        if (token.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = MANIFEST_ENDPOINT,
            headers = linkedMapOf(
                "Authorization" to "Bearer $token",
                "Accept" to "application/json",
            ),
            body = null,
        )
    }

    /**
     * Offerta EVO SOLO dal manifesto unico: voce del pacchetto
     * [EVO_PACKAGE], oggetto «latest» (official; «latest_candidate»
     * ignorato), version_code > 0, url https presente e sha256 di
     * 64 cifre hex. Ogni altro corpo = null: il manifesto non ha
     * dichiarato nessuna offerta per EVO.
     */
    fun parseManifestLatest(httpStatus: Int?, body: String?): LatestBuild? {
        if (httpStatus == null || httpStatus !in 200..299) return null
        if (body.isNullOrBlank()) return null
        val pkgIdx = body.indexOf("\"$EVO_PACKAGE\"")
        if (pkgIdx < 0) return null
        val latestKey = "\"latest\""
        val latestIdx = body.indexOf(latestKey, pkgIdx)
        if (latestIdx < 0) return null
        // Il segmento dell'oggetto «latest» si chiude dove inizia
        // «latest_candidate» o la voce del pacchetto successivo.
        var end = body.length
        val candIdx = body.indexOf("\"latest_candidate\"", latestIdx + latestKey.length)
        if (candIdx in (latestIdx + 1) until end) end = candIdx
        val nextPkgIdx = body.indexOf("\"package\"", latestIdx + latestKey.length)
        if (nextPkgIdx in (latestIdx + 1) until end) end = nextPkgIdx
        val segment = body.substring(latestIdx, end)
        val release = jsonFieldInt(segment, "version_code") ?: return null
        if (release <= 0) return null
        val url = jsonFieldString(segment, "url")?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (!url.startsWith("https://")) return null
        val sha = jsonFieldString(segment, "sha256")?.trim()?.lowercase() ?: return null
        if (!Regex("[0-9a-f]{64}").matches(sha)) return null
        val versionName = jsonFieldString(segment, "version_name")?.trim()?.takeIf { it.isNotEmpty() }
        return LatestBuild(
            release = release,
            fileName = expectedFileName(release),
            url = url,
            versionName = versionName,
            sha256 = sha,
        )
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
                        statusText = "Il manifesto unico non dichiara nessuna offerta per EVO: " +
                            "nessun aggiornamento annunciato da questa lettura.",
                    )
                    installedRelease == null -> UpdateChannelState(
                        status = ChannelStatus.CHANNEL_NOT_ACTIVE,
                        latest = latest,
                        statusText = "Il manifesto dichiara ${latest.fileName}, ma la release installata non è leggibile: confronto non possibile, mai presunto.",
                    )
                    latest.release > installedRelease -> UpdateChannelState(
                        status = ChannelStatus.UPDATE_AVAILABLE,
                        latest = latest,
                        statusText = "Aggiornamento nel manifesto unico: ${latest.fileName} è l'ultima build pubblicata. " +
                            "L'installazione è silenziosa e la fa il ponte YOGHI/Remote — da questa app non si scarica e non si installa nulla; " +
                            "se l'app è in primo piano, l'installazione parte quando esce dal primo piano.",
                    )
                    latest.release == installedRelease -> UpdateChannelState(
                        status = ChannelStatus.UP_TO_DATE,
                        latest = latest,
                        statusText = "Nessun intervento: la build nel manifesto unico è ${latest.fileName}, uguale a quella installata — " +
                            "a parità di versione il sistema unico non installa nulla.",
                    )
                    else -> UpdateChannelState(
                        status = ChannelStatus.UP_TO_DATE,
                        latest = latest,
                        statusText = "Nessun intervento: la build installata (EVO4-$installedRelease) è più recente dell'ultima nel manifesto unico (${latest.fileName}) — mai un downgrade proposto.",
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
