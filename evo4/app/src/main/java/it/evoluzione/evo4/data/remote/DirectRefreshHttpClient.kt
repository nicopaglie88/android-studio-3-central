package it.evoluzione.evo4.data.remote

/**
 * Trasporto HTTP reale dell'Aggiorna DIRETTO (lotto 836): riusa il
 * poster HttpURLConnection dell'accesso Neon (token solo negli
 * header, mai in URL o log).
 *
 * La config arriva da un provider letto A OGNI chiamata (sessione
 * salvata in Account): dopo il login/rinnovo il giro usa il JWT
 * corrente; senza sessione valida [poll] dichiara NO_SESSION e
 * nessuna richiesta parte. Ogni [poll] e' UNA chiamata POST
 * /aggiorna-ora: il polling finche' stato=in_corso vive nel
 * ViewModel (lotto 837), con i tempi di [DirectRefreshLogic].
 */
enum class DirectRefreshCallOutcome { OK, NO_SESSION, NETWORK_ERROR }

data class DirectRefreshCall(
    val outcome: DirectRefreshCallOutcome,
    val status: DirectRefreshStatus? = null,
    val httpStatus: Int? = null,
)

class DirectRefreshHttpClient(
    private val configProvider: () -> NeonRestConfig,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Una chiamata al canale diretto: esito di trasporto distinto dallo stato del giro. */
    fun poll(): DirectRefreshCall {
        val request = DirectRefreshLogic.buildRequest(configProvider().bearerToken)
            ?: return DirectRefreshCall(DirectRefreshCallOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null) return DirectRefreshCall(DirectRefreshCallOutcome.NETWORK_ERROR)
        return DirectRefreshCall(
            outcome = DirectRefreshCallOutcome.OK,
            status = DirectRefreshLogic.parseResponse(status, body),
            httpStatus = status,
        )
    }
}
