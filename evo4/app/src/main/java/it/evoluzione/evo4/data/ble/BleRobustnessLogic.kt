package it.evoluzione.evo4.data.ble

/**
 * Robustezza BLE — PORTING delle regole PROVATE sul campo dalla sonda
 * «Analisi Fitbit» v2.17 (pacchetto BLE da ricerca #6, specifica viva
 * ~/workspace/fitbit-probes/PROMPT-ANALISI-FITBIT.md). Logica pura:
 * - WATCHDOG DEL FLUSSO: collegato (notifiche attive) ma nessun
 *   campione 0x2A37 da oltre 20 s = flusso morto -> ricostruire la
 *   connessione (la finestra di condivisione di Google Health puo'
 *   essersi chiusa: causa principale dimostrata delle cadute);
 * - TENTATIVI CON LIMITI: primo tentativo diretto (finestra 45 s),
 *   successivi con autoConnect (finestra 5 min);
 * - ATTESA CRESCENTE CON JITTER tra i tentativi: base 15 s che
 *   raddoppia fino a ~4 min; il jitter e' deterministico (funzione
 *   del numero di tentativo) per essere verificabile su host — sul
 *   dispositivo rompe comunque la sincronia tra tentativi ripetuti;
 * - CODICI GATT REGISTRATI a ogni disconnessione e interpretati:
 *   133 = errore di stack, 8 = timeout di connessione, 19 = il
 *   dispositivo ha chiuso, 22 = il telefono ha chiuso; codice 0 =
 *   disconnessione regolare. Un codice ignoto resta «ignoto», mai
 *   interpretato a sensazione;
 * - IGIENE GATT: le callback di un GATT non piu' corrente (gia'
 *   chiuso/sostituito) si ignorano: la decisione e' qui (identita'
 *   del token di generazione), l'esecuzione (close, niente riuso)
 *   resta nel client Android.
 * Nessuna di queste regole dichiara una connessione riuscita: sono
 * decisioni su eventi dichiarati dal trasporto.
 */

data class BleAttemptPolicy(
    val directWindowSec: Long = 45,
    val autoConnectWindowSec: Long = 300,
    val baseBackoffSec: Long = 15,
    val maxBackoffSec: Long = 240,
    val watchdogSilenceSec: Long = 20,
)

enum class BleDisconnectKind { REGULAR, STACK_ERROR, CONNECT_TIMEOUT, DEVICE_CLOSED, PHONE_CLOSED, UNKNOWN }

data class BleDisconnectInfo(val status: Int, val kind: BleDisconnectKind, val note: String)

object BleRobustnessLogic {
    val POLICY = BleAttemptPolicy()

    /** Interpretazione del codice di stato GATT (tabella v2.17). */
    fun disconnectInfo(status: Int): BleDisconnectInfo = when (status) {
        0 -> BleDisconnectInfo(status, BleDisconnectKind.REGULAR, "disconnessione regolare (codice 0)")
        133 -> BleDisconnectInfo(status, BleDisconnectKind.STACK_ERROR, "errore di stack Bluetooth (codice 133)")
        8 -> BleDisconnectInfo(status, BleDisconnectKind.CONNECT_TIMEOUT, "timeout di connessione (codice 8)")
        19 -> BleDisconnectInfo(status, BleDisconnectKind.DEVICE_CLOSED, "il dispositivo ha chiuso la connessione (codice 19)")
        22 -> BleDisconnectInfo(status, BleDisconnectKind.PHONE_CLOSED, "il telefono ha chiuso la connessione (codice 22)")
        else -> BleDisconnectInfo(status, BleDisconnectKind.UNKNOWN, "codice GATT $status non classificato")
    }

    /** Il primo tentativo e' diretto; i successivi usano autoConnect. */
    fun useAutoConnect(attempt: Int): Boolean = attempt > 1

    /** Finestra concessa al tentativo (s): diretta 45, autoConnect 300. */
    fun attemptWindowSec(attempt: Int, policy: BleAttemptPolicy = POLICY): Long =
        if (useAutoConnect(attempt)) policy.autoConnectWindowSec else policy.directWindowSec

    /** Attesa prima del tentativo successivo: raddoppio con tetto + jitter deterministico 0..25%. */
    fun backoffSec(failedAttempts: Int, policy: BleAttemptPolicy = POLICY): Long {
        if (failedAttempts < 1) return policy.baseBackoffSec
        var base = policy.baseBackoffSec
        repeat(failedAttempts - 1) { base = minOf(base * 2, policy.maxBackoffSec) }
        base = minOf(base, policy.maxBackoffSec)
        val jitter = base * ((failedAttempts * 37L) % 26L) / 100L
        return base + jitter
    }

    /**
     * Watchdog: vero solo se le notifiche sono attive e l'ultimo
     * campione e' piu' vecchio della soglia (o non e' mai arrivato
     * da quando le notifiche sono attive da oltre la soglia).
     */
    fun flowDead(nowSec: Long, notifyingSinceSec: Long?, lastSampleSec: Long?, policy: BleAttemptPolicy = POLICY): Boolean {
        val since = notifyingSinceSec ?: return false
        val last = lastSampleSec ?: since
        if (nowSec - since < policy.watchdogSilenceSec) return false
        return nowSec - last > policy.watchdogSilenceSec
    }

    /** Una callback conta solo se arriva dal GATT della generazione corrente. */
    fun isCurrentGeneration(callbackGeneration: Int, currentGeneration: Int): Boolean =
        callbackGeneration == currentGeneration

    /** Testo onesto dello stato di robustezza per log/UI. */
    fun attemptText(attempt: Int, policy: BleAttemptPolicy = POLICY): String =
        if (useAutoConnect(attempt)) "tentativo $attempt con autoConnect (finestra ${policy.autoConnectWindowSec} s)"
        else "tentativo $attempt diretto (finestra ${policy.directWindowSec} s)"
}
