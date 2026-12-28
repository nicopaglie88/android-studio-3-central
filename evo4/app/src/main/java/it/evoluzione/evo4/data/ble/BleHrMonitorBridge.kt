package it.evoluzione.evo4.data.ble

/**
 * Ponte BLE HR -> monitoraggio sessioni (passo 359, fronte 7):
 * logica PURA che decide quali campioni del client BLE entrano nei
 * tick del monitoraggio (SessionMonitorLogic) e con quale stato
 * onesto. Regole portate dalla sonda «Analisi Fitbit» (provate sul
 * campo li', qui solo logica):
 * - FRESCHEZZA: un campione HR vale per il tick solo se ha al massimo
 *   HR_FRESH_SEC secondi; oltre, il tick dichiara HR assente (null),
 *   mai l'ultimo valore riciclato in silenzio;
 * - WATCHDOG FLUSSO: se le notifiche sono attive ma il flusso tace
 *   oltre la soglia di BleRobustnessLogic.flowDead, lo stato dichiara
 *   «flusso morto, da ricostruire» (il controller ricrea la
 *   connessione); mai «collegato» mentre il flusso e' morto;
 * - i campioni si contano: lo stato riporta quanti ne sono arrivati,
 *   cosi' la vista distingue «mai arrivato» da «arrivato e fermo».
 * Il trasporto Android resta in AndroidBleHeartRateClient; questo
 * ponte non tocca Bluetooth e si prova su host.
 */
data class BleHrMonitorState(
    val samples: Int = 0,
    val lastBpm: Int? = null,
    val lastSampleAtSec: Long? = null,
    val notifyingSinceSec: Long? = null,
)

object BleHrMonitorBridge {
    const val HR_FRESH_SEC: Long = 10

    fun onNotifying(state: BleHrMonitorState, atSec: Long): BleHrMonitorState =
        if (state.notifyingSinceSec != null) state else state.copy(notifyingSinceSec = atSec)

    fun onStopped(state: BleHrMonitorState): BleHrMonitorState =
        state.copy(notifyingSinceSec = null)

    fun onSample(state: BleHrMonitorState, bpm: Int, atSec: Long): BleHrMonitorState =
        state.copy(samples = state.samples + 1, lastBpm = bpm, lastSampleAtSec = atSec)

    /** HR da mettere nel tick a [nowSec]: solo se fresco, altrimenti null dichiarato. */
    fun hrForTick(state: BleHrMonitorState, nowSec: Long): Int? {
        val last = state.lastSampleAtSec ?: return null
        return if (nowSec - last in 0..HR_FRESH_SEC) state.lastBpm else null
    }

    /** Vero se le notifiche sono attive ma il flusso e' morto (da ricostruire). */
    fun flowDead(state: BleHrMonitorState, nowSec: Long): Boolean =
        BleRobustnessLogic.flowDead(nowSec, state.notifyingSinceSec, state.lastSampleAtSec)

    /** Testo onesto per log/UI: distingue mai arrivato / fresco / fermo / flusso morto. */
    fun statusText(state: BleHrMonitorState, nowSec: Long): String = when {
        state.samples == 0 && state.notifyingSinceSec == null ->
            "Battito BLE: nessun campione (client non in ascolto)"
        state.samples == 0 ->
            "Battito BLE: in ascolto, nessun campione ancora"
        flowDead(state, nowSec) ->
            "Battito BLE: flusso fermo da ricostruire (${state.samples} campioni ricevuti)"
        hrForTick(state, nowSec) != null ->
            "Battito BLE: ${state.lastBpm} bpm (${state.samples} campioni)"
        else ->
            "Battito BLE: ultimo campione non piu' fresco (${state.samples} campioni ricevuti)"
    }
}

/**
 * Lotto 851 (E78 residuo — serie FC Cardio in app): serie FC
 * PER-MINUTO dai campioni BLE che il monitoraggio sessioni già
 * riceve (bpm, atSec). È l'ingresso che mancava a `cardioKeytel`
 * (lotto 830, metodo chat 5): media dei bpm di ogni minuto dall'
 * inizio sessione. Onestà: i minuti senza campioni restano null
 * (la copertura la dichiara cardioKeytel, mai valori inventati);
 * i campioni fuori dalla finestra della seduta e i bpm fuori
 * banda plausibile (30..220) sono ignorati, non corretti.
 */
object BleHrMinuteSeries {

    const val MIN_PLAUSIBLE_BPM: Int = 30
    const val MAX_PLAUSIBLE_BPM: Int = 220

    fun minuteAverages(
        samples: List<Pair<Long, Int>>,
        startSec: Long,
        minutes: Int,
    ): List<Double?> {
        if (minutes <= 0) return emptyList()
        val sums = DoubleArray(minutes)
        val counts = IntArray(minutes)
        for ((atSec, bpm) in samples) {
            if (bpm !in MIN_PLAUSIBLE_BPM..MAX_PLAUSIBLE_BPM) continue
            val idx = ((atSec - startSec) / 60).toInt()
            if (idx !in 0 until minutes) continue
            // atSec < startSec: la divisione tronca verso zero, un
            // campione di 30 s prima finirebbe nel minuto 0 — escluso.
            if (atSec < startSec) continue
            sums[idx] += bpm
            counts[idx] += 1
        }
        return List(minutes) { i -> if (counts[i] > 0) sums[i] / counts[i] else null }
    }
}
