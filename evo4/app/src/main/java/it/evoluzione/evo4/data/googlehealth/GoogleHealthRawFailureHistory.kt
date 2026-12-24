package it.evoluzione.evo4.data.googlehealth

/**
 * Storico dei giri grezzi FALLITI nella sessione (passo 397, fronte 1,
 * logica pura): lo storico di copertura (passo 254) registra per
 * disegno solo i giri OK, quindi finora i fallimenti vivevano solo
 * nell'esito dell'ultimo giro e il loro andamento in sessione era
 * invisibile (un timeout isolato e tre timeout di fila sembravano la
 * stessa cosa). Ora i fallimenti dichiarati si contano a parte:
 * - totale fallimenti di sessione e fallimenti CONSECUTIVI (un giro OK
 *   azzera i consecutivi, mai il totale ne' l'ultimo motivo);
 * - ultimo motivo = il summary dichiarato dal giro fallito, cosi'
 *   com'e' (mai reinterpretato); motivo vuoto = «motivo non
 *   dichiarato dal giro», mai inventato;
 * - un fallimento NON e' un giro completato: non entra mai nello
 *   storico di copertura e il testo lo dichiara;
 * - fino al passo 398 lo storico viveva solo in memoria di sessione;
 *   dal passo 399 e' persistito sul dispositivo (vedi sotto) e un
 *   ripristino viene dichiarato come provenienza, mai spacciato per
 *   fallimenti della sola sessione corrente.
 */
data class GoogleHealthRawFailureHistory(
    val failuresTotal: Int = 0,
    val consecutiveFailures: Int = 0,
    val lastFailureDetail: String? = null,
    /** Passo 402: true solo per uno storico letto dalla persistenza
     *  (parse): i conteggi includono sessioni precedenti e i testi
     *  devono dichiararlo, mai «in questa sessione» da soli. */
    val restored: Boolean = false,
    /** Passo 404: istante (epoch ms) dell'ultimo fallimento, se
     *  registrato con un orologio reale; 0 = NON noto (storici
     *  persistiti prima del passo 404 o giri senza orologio): l'eta'
     *  dell'ultimo fallimento non si dichiara mai da un dato assente. */
    val lastFailureEpochMillis: Long = 0,
) {
    companion object {
        val EMPTY: GoogleHealthRawFailureHistory = GoogleHealthRawFailureHistory()
    }
}

object GoogleHealthRawFailureHistoryLogic {

    /** Registra un giro fallito col suo motivo dichiarato. Passo 404:
     *  nowEpochMillis > 0 data l'ultimo fallimento; 0 (default) lascia
     *  l'istante precedente invariato, mai un istante inventato. */
    fun recordFailure(
        history: GoogleHealthRawFailureHistory,
        detail: String?,
        nowEpochMillis: Long = 0,
    ): GoogleHealthRawFailureHistory = GoogleHealthRawFailureHistory(
        failuresTotal = history.failuresTotal + 1,
        consecutiveFailures = history.consecutiveFailures + 1,
        lastFailureDetail = detail?.trim()?.takeIf { it.isNotEmpty() } ?: "motivo non dichiarato dal giro",
        restored = history.restored,
        lastFailureEpochMillis = if (nowEpochMillis > 0) nowEpochMillis else history.lastFailureEpochMillis,
    )

    /**
     * Eta' dichiarata dell'ultimo fallimento (passo 404): finora uno
     * storico ripristinato diceva «sessioni precedenti» senza dire se
     * l'ultimo fallimento fosse di un'ora o di un mese prima — e un
     * blocco vecchio poteva sembrare in corso. Ora: istante assente
     * (0) o orologio di lettura assente/incoerente (now <= istante
     * registrato a parita' esclusa solo per lo zero) = null, mai
     * un'eta' inventata; altrimenti fasce oneste (meno di un'ora,
     * N ore, N giorni) calcolate sull'istante reale registrato.
     */
    fun lastFailureAgeText(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): String? {
        if (history.failuresTotal == 0) return null
        val at = history.lastFailureEpochMillis
        if (at <= 0 || nowEpochMillis <= 0) return null
        if (nowEpochMillis < at) return null
        val elapsedMin = (nowEpochMillis - at) / 60_000
        // Passo 405: singolari corretti — finora 60-119 minuti davano
        // «1 ore fa» e 24-47 ore «1 giorni fa», testo sbagliato proprio
        // nella fascia piu' comune di un blocco recente.
        val whenText = when {
            elapsedMin < 60 -> "meno di un'ora fa"
            elapsedMin < 24 * 60 -> if (elapsedMin / 60 == 1L) "1 ora fa" else "${elapsedMin / 60} ore fa"
            else -> if (elapsedMin / (24 * 60) == 1L) "1 giorno fa" else "${elapsedMin / (24 * 60)} giorni fa"
        }
        return "ultimo fallimento grezzi dichiarato: $whenText"
    }

    /**
     * Passo 427: SCADENZA ONESTA della cronologia fallimenti. La
     * cronologia persiste tra sessioni (passo 399) e dichiara eta'
     * (passo 404), ma non aveva scadenza: un ultimo fallimento di
     * settimane prima restava descritto dalla diagnosi di ricorrenza
     * come «BLOCCO RICORRENTE» in corso. Ora lo stantio si dichiara
     * con la stessa soglia di 7 giorni dei passi 420/425 (via
     * [GoogleHealthRawResumeAge.isStale]): istante ignoto (storici
     * pre-404) o orologio incoerente = mai stantio inventato.
     */
    fun isStaleFailureHistory(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): Boolean {
        if (history.failuresTotal == 0) return false
        return GoogleHealthRawResumeAge.isStale(history.lastFailureEpochMillis, nowEpochMillis)
    }

    const val STALE_TEXT: String =
        "cronologia fallimenti grezzi STANTIA dichiarata (passo 427): l'ultimo fallimento salvato ha oltre 7 giorni; i conteggi restano un fatto storico, ma non descrivono un blocco in corso — la ricorrenza si rilegge solo da giri nuovi, mai un blocco vecchio presunto attuale"

    const val STALE_RESOLVED_TEXT: String =
        "cronologia fallimenti grezzi STANTIA e RISOLTA dichiarata (passo 428): l'ultimo fallimento salvato ha oltre 7 giorni e dopo di esso un giro grezzi e' riuscito (0 consecutivi); i fallimenti sono alle spalle e stanti — nessun blocco in corso, ne' attuale ne' da rileggere come episodio recente"

    /**
     * Passo 427: diagnosi di ricorrenza CON scadenza. Se la
     * cronologia e' stantia vale [STALE_TEXT] al posto della
     * diagnosi ordinaria (che parlerebbe di blocco in corso);
     * altrimenti la diagnosi del passo 398 invariata.
     * Passo 428: una cronologia stantia con 0 consecutivi (un giro
     * OK dopo l'ultimo fallimento, passo 398) NON e' un blocco da
     * rileggere: vale [STALE_RESOLVED_TEXT], che dichiara insieme
     * stantio e risoluzione; [STALE_TEXT] resta solo per una
     * sequenza ancora aperta (consecutivi > 0).
     */
    fun recurrenceTextFresh(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): String? {
        if (history.failuresTotal == 0) return null
        if (isStaleFailureHistory(history, nowEpochMillis)) {
            return if (history.consecutiveFailures == 0) STALE_RESOLVED_TEXT else STALE_TEXT
        }
        return recurrenceText(history)
    }

    /** Un giro OK azzera solo i consecutivi: totale e ultimo motivo restano fatti di sessione. */
    fun recordSuccess(history: GoogleHealthRawFailureHistory): GoogleHealthRawFailureHistory =
        history.copy(consecutiveFailures = 0)

    /**
     * Diagnosi di ricorrenza (passo 398, fronte 1): distingue cio' che
     * il solo conteggio non dice — fallimenti ormai alle spalle (ultimo
     * giro OK), episodio in corso (1-2 consecutivi) e BLOCCO RICORRENTE
     * dichiarato (3+ consecutivi: non piu' un episodio isolato; il
     * motivo resta quello dichiarato dall'ultimo giro, mai una causa
     * inventata da questa logica). Nessun fallimento = null.
     */
    /**
     * Ambito dichiarato dei conteggi (passo 402): uno storico
     * RIPRISTINATO dalla persistenza (passo 399) include fallimenti
     * di sessioni precedenti, quindi i testi del passo 397/398 che
     * dicevano solo «in questa sessione» lo dichiaravano male. Ora
     * l'ambito segue la provenienza reale: sessione corrente per uno
     * storico nato in sessione, «storico persistito (sessione
     * corrente e sessioni precedenti)» per uno ripristinato.
     */
    private fun scopeText(history: GoogleHealthRawFailureHistory): String =
        if (history.restored) "nello storico persistito (sessione corrente e sessioni precedenti)"
        else "in questa sessione"

    fun recurrenceText(history: GoogleHealthRawFailureHistory): String? {
        if (history.failuresTotal == 0) return null
        val scope = scopeText(history)
        return when {
            history.consecutiveFailures >= 3 ->
                "diagnosi fallimenti grezzi: BLOCCO RICORRENTE dichiarato — ${history.consecutiveFailures} giri falliti di fila $scope; ultimo motivo dichiarato: ${history.lastFailureDetail}; un episodio isolato non si presenta cosi': la causa va cercata nel motivo dichiarato, non presunta"
            history.consecutiveFailures > 0 ->
                "diagnosi fallimenti grezzi: episodio in corso — ${history.consecutiveFailures} giri falliti di fila $scope, nessun giro OK dopo l'ultimo fallimento"
            else ->
                "diagnosi fallimenti grezzi: fallimenti alle spalle $scope — l'ultimo giro e' riuscito dopo ${history.failuresTotal} fallimenti; nessun blocco in corso dichiarato"
        }
    }

    /**
     * Persistenza dello storico (passo 399, fronte 1): finora lo
     * storico viveva solo in memoria di sessione, quindi un riavvio
     * del processo azzerava conteggi e ultimo motivo e un blocco
     * ricorrente (passo 398) spariva dalla vista. Serializzazione
     * deterministica «totale|consecutivi|ultimoMotivo» (motivo
     * ripulito da separatori e a-capo); parse tollerante: testo
     * assente, campi non numerici, conteggi negativi o consecutivi
     * maggiori del totale = storico vuoto dichiarato, mai valori
     * inventati o corretti in silenzio.
     */
    fun serializeFailureHistory(history: GoogleHealthRawFailureHistory): String {
        val detail = (history.lastFailureDetail ?: "")
            .replace("|", " ").replace("\n", " ").replace("\r", " ").trim()
        val base = "${history.failuresTotal}|${history.consecutiveFailures}|$detail"
        // Passo 404: quarto campo opzionale con l'istante dell'ultimo
        // fallimento, scritto SOLO se noto (>0): il formato a 3 campi
        // dei passi 399-403 resta invariato e leggibile.
        return if (history.lastFailureEpochMillis > 0) "$base|${history.lastFailureEpochMillis}" else base
    }

    /** Parse tollerante dello storico persistito; qualsiasi incoerenza = EMPTY. */
    fun parseFailureHistory(raw: String?): GoogleHealthRawFailureHistory {
        if (raw.isNullOrBlank()) return GoogleHealthRawFailureHistory.EMPTY
        val parts = raw.split("|", limit = 4)
        if (parts.size < 3) return GoogleHealthRawFailureHistory.EMPTY
        val total = parts[0].trim().toIntOrNull() ?: return GoogleHealthRawFailureHistory.EMPTY
        val consecutive = parts[1].trim().toIntOrNull() ?: return GoogleHealthRawFailureHistory.EMPTY
        if (total < 0 || consecutive < 0 || consecutive > total) return GoogleHealthRawFailureHistory.EMPTY
        if (total == 0) return GoogleHealthRawFailureHistory.EMPTY
        val detail = parts[2].trim().takeIf { it.isNotEmpty() } ?: "motivo non dichiarato dal giro"
        // Passo 404: quarto campo assente (formato 399-403) o non
        // numerico/negativo = istante NON noto (0), mai uno storico
        // scartato ne' un istante inventato per un campo secondario.
        val epoch = if (parts.size == 4) parts[3].trim().toLongOrNull()?.takeIf { it > 0 } ?: 0 else 0
        // Passo 402: cio' che arriva dalla persistenza e' per definizione
        // ripristinato: la provenienza entra nello storico stesso, cosi'
        // ogni testo derivato dichiara l'ambito reale dei conteggi.
        return GoogleHealthRawFailureHistory(total, consecutive, detail, restored = true, lastFailureEpochMillis = epoch)
    }

    /**
     * Dichiarazione di provenienza per uno storico RIPRISTINATO da
     * sessioni precedenti (passo 399): i conteggi includono quei
     * fallimenti e non sono stati azzerati dal riavvio; storico
     * vuoto = null (nessuna provenienza da dichiarare).
     */
    fun restoredText(history: GoogleHealthRawFailureHistory): String? {
        // Passo 403: la provenienza da ripristino si dichiara SOLO per
        // uno storico davvero ripristinato (restored=true, posto dal
        // parse): finora la guardia era solo nel ViewModel (flag a
        // parte) e la logica pura avrebbe affermato un ripristino
        // anche per uno storico nato in questa sessione.
        if (!history.restored) return null
        if (history.failuresTotal == 0) return null
        return "provenienza storico fallimenti grezzi: ripristinato da sessioni precedenti (persistito sul dispositivo, passo 399); " +
            "i conteggi includono quei fallimenti, mai azzerati da un riavvio del processo"
    }

    const val STALE_RESTORED_SUFFIX: String =
        "; provenienza STANTIA dichiarata (passo 431): lo storico ripristinato e' un fatto storico, non un blocco in corso"

    const val STALE_RESOLVED_RESTORED_SUFFIX: String =
        "; provenienza STANTIA e RISOLTA dichiarata (passo 431): lo storico ripristinato e' un fatto storico alle spalle, nessun blocco in corso"

    /**
     * Passo 431: testo PROVENIENZA da ripristino CON scadenza.
     * Era l'ultimo testo della riga Evoluzione senza qualifica
     * temporale: conteggi (429), diagnosi (427/428) ed eta' (430)
     * dichiarano lo stantio, ma la provenienza da sola restava
     * leggibile come un ripristino recente anche con l'ultimo
     * fallimento di settimane prima. Ora: stantio + sequenza
     * aperta = [STALE_RESTORED_SUFFIX]; stantio + risolta (0
     * consecutivi) = [STALE_RESOLVED_RESTORED_SUFFIX]; fresco,
     * istante ignoto, orologio incoerente o storico non
     * ripristinato = testo del passo 399/403 invariato (null
     * compreso), mai uno stantio inventato.
     */
    fun restoredTextFresh(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): String? {
        val base = restoredText(history) ?: return null
        if (!isStaleFailureHistory(history, nowEpochMillis)) return base
        return base + if (history.consecutiveFailures == 0) STALE_RESOLVED_RESTORED_SUFFIX else STALE_RESTORED_SUFFIX
    }

    const val STALE_COUNTS_SUFFIX: String =
        "; conteggi STANTI dichiarati (passo 429): fatto storico, non un blocco in corso"

    const val STALE_RESOLVED_COUNTS_SUFFIX: String =
        "; conteggi STANTI e RISOLTI dichiarati (passo 429): fatto storico alle spalle, nessun blocco in corso"

    /**
     * Passo 429: testo conteggi CON scadenza. Finora solo la
     * diagnosi di ricorrenza (passi 427/428) dichiarava lo
     * stantio: il testo dei conteggi in testa alla riga restava
     * senza qualifica temporale e, letto da solo, presentava
     * conteggi di settimane prima come attuali. Ora il testo
     * conteggi porta la stessa qualifica: stantio + sequenza
     * aperta = [STALE_COUNTS_SUFFIX]; stantio + risolta (0
     * consecutivi) = [STALE_RESOLVED_COUNTS_SUFFIX]; fresco o
     * istante ignoto = testo del passo 397 invariato, mai uno
     * stantio inventato.
     */
    fun failureTextFresh(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): String? {
        val base = failureText(history) ?: return null
        if (!isStaleFailureHistory(history, nowEpochMillis)) return base
        return base + if (history.consecutiveFailures == 0) STALE_RESOLVED_COUNTS_SUFFIX else STALE_COUNTS_SUFFIX
    }

    const val STALE_AGE_SUFFIX: String =
        "; eta' STANTIA dichiarata (passo 430): fatto storico, non un fallimento recente ne' un blocco in corso"

    const val STALE_RESOLVED_AGE_SUFFIX: String =
        "; eta' STANTIA e RISOLTA dichiarata (passo 430): fatto storico alle spalle, nessun blocco in corso"

    /**
     * Passo 430: testo ETA' dell'ultimo fallimento CON scadenza.
     * Era l'ultimo testo della riga Evoluzione senza qualifica
     * temporale: conteggi (passo 429) e diagnosi (passi 427/428)
     * dichiarano lo stantio, ma l'eta' da sola («N giorni fa»)
     * restava leggibile come un fallimento recente. Ora: stantio +
     * sequenza aperta = [STALE_AGE_SUFFIX]; stantio + risolta (0
     * consecutivi) = [STALE_RESOLVED_AGE_SUFFIX]; fresco, istante
     * ignoto o orologio incoerente = testo eta' dei passi 404/405
     * invariato (null compreso), mai uno stantio inventato.
     */
    fun lastFailureAgeTextFresh(history: GoogleHealthRawFailureHistory, nowEpochMillis: Long): String? {
        val base = lastFailureAgeText(history, nowEpochMillis) ?: return null
        if (!isStaleFailureHistory(history, nowEpochMillis)) return base
        return base + if (history.consecutiveFailures == 0) STALE_RESOLVED_AGE_SUFFIX else STALE_AGE_SUFFIX
    }

    /** Fascio dei quattro testi «fresh» della riga grezzi (passo 460). */
    data class FailureTextsFresh(
        val failure: String?,
        val recurrence: String?,
        val age: String?,
        val restored: String?,
    )

    /**
     * Passo 460: FASCIO TESTI FALLIMENTI IN UN'UNICA SCELTA PURA CON
     * UN UNICO ISTANTE. Finora la riga grezzi in Evoluzione componeva
     * i quattro testi con quattro chiamate separate (conteggi 429,
     * diagnosi 427/428, eta' 430, provenienza 431), ognuna col suo
     * System.currentTimeMillis() campionato dal ViewModel: sul
     * confine di stantio (7 giorni) i quattro testi potevano
     * divergere (conteggi dichiarati stanti e diagnosi no, o
     * viceversa) nella stessa riga. Ora un solo istante decide per
     * tutti e quattro; il testo di provenienza entra nel fascio solo
     * se lo storico e' stato ripristinato (flag del chiamante,
     * invariato). Equivalenza totale con le quattro funzioni
     * precedenti a parita' di istante; mai testi inventati.
     */
    fun failureTextsFresh(
        history: GoogleHealthRawFailureHistory,
        restored: Boolean,
        nowEpochMillis: Long,
    ): FailureTextsFresh = FailureTextsFresh(
        failure = failureTextFresh(history, nowEpochMillis),
        recurrence = recurrenceTextFresh(history, nowEpochMillis),
        age = lastFailureAgeTextFresh(history, nowEpochMillis),
        restored = if (restored) restoredTextFresh(history, nowEpochMillis) else null,
    )

    /** Testo onesto per il riepilogo Evoluzione; nessun fallimento = null (niente da dichiarare). */
    fun failureText(history: GoogleHealthRawFailureHistory): String? {
        if (history.failuresTotal == 0) return null
        return buildString {
            append("giri grezzi falliti ${scopeText(history)}: ${history.failuresTotal}")
            append(" (consecutivi: ${history.consecutiveFailures})")
            append("; ultimo motivo dichiarato: ${history.lastFailureDetail}")
            append("; i fallimenti non sono giri completati e non entrano nello storico di copertura")
        }
    }
}
