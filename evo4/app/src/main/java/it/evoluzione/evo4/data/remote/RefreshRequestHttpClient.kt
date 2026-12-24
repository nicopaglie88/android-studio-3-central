package it.evoluzione.evo4.data.remote

/**
 * Trasporto HTTP reale del segnalino «Aggiorna» (lotto 497): riusa il
 * poster HttpURLConnection dell'accesso Neon (stessi timeout, stessa
 * regola: token solo negli header, mai in URL o log).
 *
 * La config arriva da un provider letto A OGNI chiamata (sessione
 * salvata in Account): dopo il login/rinnovo il giro usa il JWT
 * corrente; senza sessione valida [send] dichiara NO_SESSION e
 * nessuna richiesta parte.
 */
class RefreshRequestHttpClient(
    private val configProvider: () -> SupabaseRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Registra la richiesta per la famiglia data (il tasto usa BOTH). */
    fun send(family: RefreshRequestFamily): RefreshSignalSendResult {
        val request = RefreshRequestLogic.buildCreateRequest(configProvider(), family)
            ?: return RefreshSignalSendResult(RefreshSignalSendOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        return RefreshRequestLogic.sendResult(status, body)
    }

    /** Rilegge la propria richiesta per id: null = non leggibile (rete o RLS), mai uno stato presunto. */
    fun status(requestId: Long): RefreshRequestRecord? {
        val request = RefreshRequestLogic.buildStatusRequest(configProvider(), requestId) ?: return null
        val (status, body, _) = poster.execute(request)
        if (status == null || status !in 200..299) return null
        return RefreshRequestLogic.parseRecord(body)
    }
}
