package it.evoluzione.evo4.data.remote

/**
 * Trasporto HTTP reale dell'URL chat pasti (lotto 881, K8 forma
 * primaria): riusa il poster HttpURLConnection esistente (JWT solo in
 * header, mai in URL o log).
 *
 * Il JWT arriva da un provider letto A OGNI chiamata (sessione
 * corrente assicurata). Senza JWT [fetchUrl] dichiara NO_SESSION e
 * nessuna richiesta parte; l'URL restituito vale solo per l'apertura
 * immediata e non viene salvato da nessuna parte.
 */
enum class FoodChatUrlOutcome { OK, NO_SESSION, NO_URL, NETWORK_ERROR }

data class FoodChatUrlCall(
    val outcome: FoodChatUrlOutcome,
    val url: String? = null,
    val httpStatus: Int? = null,
)

class FoodChatUrlHttpClient(
    private val jwtProvider: () -> String?,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Una richiesta dell'URL chat: esito di trasporto distinto dall'URL ricevuto. */
    fun fetchUrl(): FoodChatUrlCall {
        val jwt = jwtProvider()?.trim().orEmpty()
        val request = FoodChatUrlLogic.buildRequest(jwt)
            ?: return FoodChatUrlCall(FoodChatUrlOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null) return FoodChatUrlCall(FoodChatUrlOutcome.NETWORK_ERROR)
        val url = FoodChatUrlLogic.parseResponse(status, body)
        return if (url != null) {
            FoodChatUrlCall(FoodChatUrlOutcome.OK, url = url, httpStatus = status)
        } else {
            FoodChatUrlCall(FoodChatUrlOutcome.NO_URL, httpStatus = status)
        }
    }
}
