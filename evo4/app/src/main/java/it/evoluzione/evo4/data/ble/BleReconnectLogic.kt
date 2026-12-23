package it.evoluzione.evo4.data.ble

/**
 * Riconnessione BLE — passo 381 (fronte 7, PORTING ANALISI FITBIT):
 * chiude il gap per cui BleRobustnessLogic (passo 359) restava logica
 * pura NON usata dal client Android: i codici GATT non venivano
 * registrati, nessuna riconnessione con attesa crescente veniva
 * decisa, nessuna guardia di generazione scartava le callback di un
 * GATT sostituito. Qui vivono le DECISIONI pure e verificabili su
 * host; l'esecuzione (Handler, connectGatt, close) resta nel client.
 *
 * Regole (dalla sonda, provate sul campo li'):
 * - ogni disconnessione NON voluta dall'utente viene REGISTRATA col
 *   suo codice interpretato (BleRobustnessLogic.disconnectInfo) in
 *   una storia limitata (ultime 10): mai persa, mai reinterpretata;
 * - la riconnessione e' affidata a un tentativo successivo con
 *   attesa crescente (backoffSec) e modalita' della politica
 *   (primo diretto, successivi autoConnect con finestra lunga);
 * - lo stop esplicito dell'utente NON programma mai una
 *   riconnessione e azzera i tentativi;
 * - una connessione riuscita (notifiche attive) azzera i tentativi;
 * - flusso morto (watchdog): la decisione e' RICOSTRUIRE — conta
 *   come un tentativo fallito e riparte con la stessa disciplina;
 * - generazione: ogni nuovo tentativo incrementa la generazione;
 *   una decisione/callback di una generazione vecchia non vale.
 * Nessuna decisione dichiara una connessione riuscita: lo stato
 * resta quello dichiarato dal trasporto.
 */
data class BleReconnectState(
    val attempt: Int = 0,
    val stoppedByUser: Boolean = true,
    val generation: Int = 0,
    val nextRetryAtSec: Long? = null,
    val history: List<BleDisconnectInfo> = emptyList(),
) {
    val lastDisconnect: BleDisconnectInfo? get() = history.lastOrNull()
}

data class BleRetryDecision(
    val shouldRetry: Boolean,
    val attempt: Int,
    val delaySec: Long,
    val autoConnect: Boolean,
    val windowSec: Long,
    val note: String,
)

object BleReconnectLogic {
    const val HISTORY_MAX = 10

    /** Avvio esplicito: tentativo 1, generazione nuova, stop utente revocato. */
    fun onStart(state: BleReconnectState): BleReconnectState =
        state.copy(attempt = 1, stoppedByUser = false, generation = state.generation + 1, nextRetryAtSec = null)

    /** Stop esplicito: mai una riconnessione dopo, tentativi azzerati. */
    fun onStopByUser(state: BleReconnectState): BleReconnectState =
        state.copy(attempt = 0, stoppedByUser = true, nextRetryAtSec = null)

    /** Notifiche attive = connessione riuscita: tentativi azzerati, storia conservata. */
    fun onConnected(state: BleReconnectState): BleReconnectState =
        state.copy(attempt = 0, nextRetryAtSec = null)

    /**
     * Disconnessione con codice [status] a [nowSec]: registra il
     * codice e decide il tentativo successivo. Se lo stop e' stato
     * dell'utente, registra nulla e non riprova.
     */
    fun onDisconnected(
        state: BleReconnectState,
        status: Int,
        nowSec: Long,
        policy: BleAttemptPolicy = BleRobustnessLogic.POLICY,
    ): Pair<BleReconnectState, BleRetryDecision> {
        if (state.stoppedByUser) {
            return state to BleRetryDecision(false, 0, 0, false, 0, "stop dell'utente: nessuna riconnessione")
        }
        val info = BleRobustnessLogic.disconnectInfo(status)
        val failed = maxOf(state.attempt, 1)
        val nextAttempt = failed + 1
        val delay = BleRobustnessLogic.backoffSec(failed, policy)
        val next = state.copy(
            attempt = nextAttempt,
            generation = state.generation + 1,
            nextRetryAtSec = nowSec + delay,
            history = (state.history + info).takeLast(HISTORY_MAX),
        )
        return next to BleRetryDecision(
            shouldRetry = true,
            attempt = nextAttempt,
            delaySec = delay,
            autoConnect = BleRobustnessLogic.useAutoConnect(nextAttempt),
            windowSec = BleRobustnessLogic.attemptWindowSec(nextAttempt, policy),
            note = "${info.note}: riprovo tra ${delay}s (${BleRobustnessLogic.attemptText(nextAttempt, policy)})",
        )
    }

    /**
     * Watchdog flusso morto: la connessione va ricostruita. Conta
     * come tentativo fallito col codice convenzionale -1 (mai un
     * codice GATT inventato: la nota lo dichiara «flusso morto»).
     */
    fun onFlowDead(
        state: BleReconnectState,
        nowSec: Long,
        policy: BleAttemptPolicy = BleRobustnessLogic.POLICY,
    ): Pair<BleReconnectState, BleRetryDecision> {
        if (state.stoppedByUser) {
            return state to BleRetryDecision(false, 0, 0, false, 0, "stop dell'utente: nessuna ricostruzione")
        }
        val info = BleDisconnectInfo(-1, BleDisconnectKind.UNKNOWN, "flusso morto: notifiche attive senza campioni oltre soglia")
        val failed = maxOf(state.attempt, 1)
        val nextAttempt = failed + 1
        val delay = BleRobustnessLogic.backoffSec(failed, policy)
        val next = state.copy(
            attempt = nextAttempt,
            generation = state.generation + 1,
            nextRetryAtSec = nowSec + delay,
            history = (state.history + info).takeLast(HISTORY_MAX),
        )
        return next to BleRetryDecision(
            shouldRetry = true,
            attempt = nextAttempt,
            delaySec = delay,
            autoConnect = BleRobustnessLogic.useAutoConnect(nextAttempt),
            windowSec = BleRobustnessLogic.attemptWindowSec(nextAttempt, policy),
            note = "flusso morto: ricostruisco tra ${delay}s (${BleRobustnessLogic.attemptText(nextAttempt, policy)})",
        )
    }

    /** Il retry e' dovuto solo alla sua ora e solo per la generazione corrente. */
    fun retryDue(state: BleReconnectState, generation: Int, nowSec: Long): Boolean {
        if (state.stoppedByUser) return false
        if (!BleRobustnessLogic.isCurrentGeneration(generation, state.generation)) return false
        val at = state.nextRetryAtSec ?: return false
        return nowSec >= at
    }

    /** Testo onesto dello stato di riconnessione per log/UI. */
    fun statusText(state: BleReconnectState, nowSec: Long): String = when {
        state.stoppedByUser -> "BLE: fermo (stop dell'utente)"
        state.nextRetryAtSec != null && nowSec < state.nextRetryAtSec ->
            "BLE: riconnessione tra ${state.nextRetryAtSec - nowSec}s (tentativo ${state.attempt}); ultimo codice: ${state.lastDisconnect?.note ?: "nessuno"}"
        state.attempt > 0 -> "BLE: tentativo ${state.attempt} in corso; disconnessioni registrate: ${state.history.size}"
        else -> "BLE: collegato; disconnessioni registrate: ${state.history.size}"
    }
}
