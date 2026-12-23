package it.evoluzione.evo4.data.googlehealth

/**
 * Passo 424 (fronte 1): scelta dell'esito di ripresa grezzi da
 * mostrare ALL'APERTURA di Evoluzione, senza dover lanciare un giro.
 *
 * Il passo 423 persiste l'esito per slot, ma lo ripristinava solo
 * dentro il primo giro della sessione: aprendo Evoluzione dopo un
 * riavvio, l'ultimo esito reale non si vedeva finche' Nicola non
 * toccava di nuovo la sincronizzazione. Qui la scelta e' pura:
 *
 * - se in QUESTA sessione un giro ha gia' fissato o cancellato
 *   l'esito (sessionTouched), vale il testo di sessione — anche
 *   null: il record persistito non resuscita mai un esito che la
 *   sessione corrente ha gia' superato;
 * - altrimenti, con un solo slot che porta un esito valido, si
 *   mostra quello;
 * - con entrambi gli slot validi vince lo slot STORICO: e' il giro
 *   lungo che popola Home e analisi del mattino, quindi l'esito
 *   che conta per sapere a che punto e' lo storico;
 * - nessun esito valido = nessun testo, mai uno inventato.
 *
 * I testi in ingresso sono gia' stati rivalidati dal parse del
 * passo 423 (record guasto = null a monte): qui non si riparla.
 */
object GoogleHealthRawResumeOutcomeRestore {

    const val STALE_TEXT: String =
        "Esito ripresa grezzi STANTIO dichiarato (passo 425): l'ultimo esito salvato ha oltre 7 giorni, non viene mostrato come attuale; vale solo un nuovo giro, mai un esito vecchio presunto fresco"

    /**
     * Passo 425: come [pick] ma con la scadenza onesta dell'esito
     * persistito (stessa soglia di 7 giorni del record di ripresa,
     * passo 420, via [GoogleHealthRawResumeAge.isStale]): uno slot
     * STANTIO non viene mostrato come esito attuale; se entrambi
     * gli slot sono stanti si dichiara lo stantio, mai silenzio ne'
     * un esito vecchio spacciato per fresco; istante ignoto
     * (record pre-425) = mai stantio inventato; uno slot fresco
     * vince su uno stantio.
     */
    fun pickFresh(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        shortEpochMillis: Long,
        historyText: String?,
        historyEpochMillis: Long,
        nowEpochMillis: Long,
    ): String? {
        if (sessionTouched) return sessionText
        val shortStale = shortText != null && GoogleHealthRawResumeAge.isStale(shortEpochMillis, nowEpochMillis)
        val historyStale = historyText != null && GoogleHealthRawResumeAge.isStale(historyEpochMillis, nowEpochMillis)
        val freshShort = if (shortStale) null else shortText
        val freshHistory = if (historyStale) null else historyText
        val picked = pick(false, null, freshShort, freshHistory)
        if (picked != null) return picked
        if (shortStale || historyStale) return STALE_TEXT
        return null
    }

    fun pick(
        sessionTouched: Boolean,
        sessionText: String?,
        shortText: String?,
        historyText: String?,
    ): String? {
        if (sessionTouched) return sessionText
        if (shortText != null && historyText != null) return historyText
        return historyText ?: shortText
    }
}
