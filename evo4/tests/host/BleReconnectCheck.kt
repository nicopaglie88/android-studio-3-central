import it.evoluzione.evo4.data.ble.BleDisconnectKind
import it.evoluzione.evo4.data.ble.BleReconnectLogic
import it.evoluzione.evo4.data.ble.BleReconnectState

fun ckr(cond: Boolean, msg: String) { if (!cond) throw AssertionError("BleReconnectCheck: $msg") }

fun main() {
    // Avvio: tentativo 1, generazione nuova.
    var s = BleReconnectLogic.onStart(BleReconnectState())
    ckr(s.attempt == 1 && !s.stoppedByUser && s.generation == 1, "start tentativo 1")

    // Disconnessione 133: registrata, retry con backoff base, tentativo 2 autoConnect.
    val (s2, d2) = BleReconnectLogic.onDisconnected(s, 133, 1000)
    ckr(s2.lastDisconnect?.kind == BleDisconnectKind.STACK_ERROR, "133 registrato come stack")
    ckr(d2.shouldRetry && d2.attempt == 2 && d2.autoConnect && d2.windowSec == 300L, "retry tentativo 2 autoConnect")
    ckr(s2.nextRetryAtSec == 1000 + d2.delaySec && d2.delaySec >= 15, "retry programmato con attesa")
    ckr(!BleReconnectLogic.retryDue(s2, s2.generation, 1000 + d2.delaySec - 1), "retry non dovuto prima")
    ckr(BleReconnectLogic.retryDue(s2, s2.generation, 1000 + d2.delaySec), "retry dovuto alla sua ora")
    ckr(!BleReconnectLogic.retryDue(s2, s2.generation - 1, 1000 + d2.delaySec), "generazione vecchia non vale")

    // Attese crescenti tra fallimenti successivi.
    val (s3, d3) = BleReconnectLogic.onDisconnected(s2, 8, 2000)
    ckr(s3.lastDisconnect?.kind == BleDisconnectKind.CONNECT_TIMEOUT, "8 registrato come timeout")
    ckr(d3.delaySec > d2.delaySec, "attesa crescente")
    ckr(s3.history.size == 2, "storia accumula")

    // Connessione riuscita: tentativi azzerati, storia conservata.
    val s4 = BleReconnectLogic.onConnected(s3)
    ckr(s4.attempt == 0 && s4.nextRetryAtSec == null && s4.history.size == 2, "connected azzera tentativi")

    // Flusso morto: ricostruzione decisa, nota onesta (non un codice GATT).
    val (s5, d5) = BleReconnectLogic.onFlowDead(s4, 3000)
    ckr(d5.shouldRetry && s5.lastDisconnect?.status == -1, "flusso morto registrato come tale")
    ckr(s5.lastDisconnect?.note?.contains("flusso morto") == true, "nota flusso morto")

    // Stop utente: nessuna registrazione ne' retry, anche a disconnessione successiva.
    val s6 = BleReconnectLogic.onStopByUser(s5)
    val (s7, d7) = BleReconnectLogic.onDisconnected(s6, 19, 4000)
    ckr(!d7.shouldRetry && s7.history.size == s6.history.size, "stop utente: niente retry ne' registrazione")
    val (_, d8) = BleReconnectLogic.onFlowDead(s6, 4000)
    ckr(!d8.shouldRetry, "stop utente: niente ricostruzione")

    // Storia limitata a 10, l'ultima resta la piu' recente.
    var sh = BleReconnectLogic.onStart(BleReconnectState())
    repeat(12) { i -> sh = BleReconnectLogic.onDisconnected(sh, 100 + i, 5000L + i).first }
    ckr(sh.history.size == BleReconnectLogic.HISTORY_MAX && sh.lastDisconnect?.status == 111, "storia limitata a 10")

    // Testi onesti.
    ckr(BleReconnectLogic.statusText(s6, 5000).contains("stop dell'utente"), "testo stop")
    ckr(BleReconnectLogic.statusText(s2, 1000).contains("riconnessione tra"), "testo attesa")
    println("BleReconnectCheck OK")
}
