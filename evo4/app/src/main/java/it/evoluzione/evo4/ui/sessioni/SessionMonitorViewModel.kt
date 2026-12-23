package it.evoluzione.evo4.ui.sessioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Store del registro tick del monitoraggio (in app: SharedPreferences). */
interface SessionMonitorStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * ViewModel del monitoraggio sessioni (passo 358, fronte 7): tiene lo
 * stato VERO del SessionMonitorController (passo 357), persiste il
 * registro tick a ogni aggiornamento e inoltra il risultato del motore
 * (sessioni automatiche + tick) al ManualSessionViewModel, cosi' lo
 * stop di una sessione manuale fonde con le automatiche REALI note e
 * la vista Rilevamenti dichiara il monitoraggio collegato.
 *
 * Onesta': il monitoraggio parte SOLO da avvio esplicito in
 * Allenamento; non e' un servizio foreground 24/7 (non costruito,
 * dichiarato in work-state). Il client BLE HR non e' agganciato a
 * questo controller: i tick portano la cadenza del contapassi e l'HR
 * solo se un giorno il client sara' condiviso; mai campioni inventati.
 */
class SessionMonitorViewModel(private val store: SessionMonitorStore) : ViewModel() {

    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state

    private var controller: SessionMonitorController? = null

    /** Inoltrato a ogni aggiornamento: (risultato motore, tick correnti). */
    var onDetection: ((DetectionResult, List<DetectionTick>) -> Unit)? = null

    fun attachController(c: SessionMonitorController) { controller = c }

    fun load() {
        val (ticks, rejected) = SessionMonitorLogic.parseTicks(store.readRaw() ?: "")
        _state.value = MonitorState(running = false, ticks = ticks, rejectedPersistedRows = rejected)
        if (ticks.isNotEmpty()) onDetection?.invoke(_state.value.result, ticks)
    }

    /** Callback del controller Android: stato vero, persistenza e inoltro. */
    fun onControllerState(newState: MonitorState) {
        _state.value = newState
        store.writeRaw(SessionMonitorLogic.serializeTicks(newState.ticks))
        onDetection?.invoke(newState.result, newState.ticks)
    }

    fun startMonitor(nowSec: Long) {
        val c = controller
        if (c != null) c.start(nowSec)
        else onControllerState(SessionMonitorLogic.start(_state.value, nowSec))
    }

    fun stopMonitor() {
        val c = controller
        if (c != null) c.stop()
        else onControllerState(SessionMonitorLogic.stop(_state.value))
    }
}
