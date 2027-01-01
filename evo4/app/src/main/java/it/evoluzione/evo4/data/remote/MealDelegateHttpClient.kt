package it.evoluzione.evo4.data.remote

/**
 * Trasporto HTTP reale della delega «Collega chat pasti» (lotto 838,
 * fronte E79): riusa il poster HttpURLConnection dell'accesso Neon
 * (token solo in header/corpo, mai in URL o log).
 *
 * Le credenziali arrivano da un provider letto A OGNI chiamata:
 * JWT corrente (sessione valida o rinnovata) + token di sessione
 * salvato in Account. Senza credenziali complete [delegate]
 * dichiara NO_SESSION e nessuna richiesta parte.
 */
enum class MealDelegateCallOutcome { OK, NO_SESSION, NETWORK_ERROR }

data class MealDelegateCall(
    val outcome: MealDelegateCallOutcome,
    val state: MealDelegateState? = null,
    val httpStatus: Int? = null,
    /** Lotto 1005 (E130): esito completo con codice/causa dell'errore del canale. */
    val status: MealDelegateStatus? = null,
)

class MealDelegateHttpClient(
    private val credentialsProvider: () -> MealDelegateCredentials?,
    private val poster: NeonHttpPoster = HttpUrlConnectionNeonPoster,
) {
    /** Una chiamata di delega: esito di trasporto distinto dallo stato dichiarato dal Worker. */
    fun delegate(): MealDelegateCall {
        val credentials = credentialsProvider()
            ?: return MealDelegateCall(MealDelegateCallOutcome.NO_SESSION)
        val request = MealDelegateLogic.buildRequest(credentials)
            ?: return MealDelegateCall(MealDelegateCallOutcome.NO_SESSION)
        val (status, body, _) = poster.execute(request)
        if (status == null) return MealDelegateCall(MealDelegateCallOutcome.NETWORK_ERROR)
        val parsed = MealDelegateLogic.parseStatus(status, body)
        return MealDelegateCall(
            outcome = MealDelegateCallOutcome.OK,
            state = parsed.state,
            httpStatus = status,
            status = parsed,
        )
    }
}
