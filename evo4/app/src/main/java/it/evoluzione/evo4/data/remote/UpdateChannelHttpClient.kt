package it.evoluzione.evo4.data.remote

/**
 * Trasporto HTTP reale del canale «Aggiornamenti» (lotto 916, E98;
 * allineato al manifesto unico dal lotto 997, E127): riusa il poster
 * HttpURLConnection condiviso (JWT solo nell'header, mai in URL o
 * log). Il JWT arriva da un provider letto A OGNI controllo
 * (sessione salvata in Account): dopo login/rinnovo il controllo
 * usa il JWT corrente; senza sessione dichiara NO_SESSION e nessuna
 * richiesta parte. Pattern dei lotti 836/881.
 */
enum class UpdateChannelCallOutcome { OK, NO_SESSION, NETWORK_ERROR }

data class UpdateChannelCall(
    val outcome: UpdateChannelCallOutcome,
    val latest: UpdateChannelLogic.LatestBuild? = null,
    val httpStatus: Int? = null,
)

class UpdateChannelHttpClient(
    private val jwtProvider: () -> String?,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Un controllo del canale: esito di trasporto distinto dai dati di build ricevuti. */
    fun fetchLatest(): UpdateChannelCall {
        val jwt = jwtProvider()?.trim().orEmpty()
        val request = UpdateChannelLogic.buildRequest(jwt)
            ?: return UpdateChannelCall(UpdateChannelCallOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null) return UpdateChannelCall(UpdateChannelCallOutcome.NETWORK_ERROR)
        return UpdateChannelCall(
            outcome = UpdateChannelCallOutcome.OK,
            latest = UpdateChannelLogic.parseManifestLatest(status, body),
            httpStatus = status,
        )
    }
}
