package it.evoluzione.evo4.ui.sessioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Store del registro tick del monitoraggio (in app: SharedPreferences). */
interface SessionMonitorStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
    /** Flag «monitoraggio attivo» persistito (passo 360): scritto da controller/servizio. */
    fun readRunning(): Boolean = false
    fun writeRunning(running: Boolean) = Unit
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
 * Allenamento. Dal passo 360 l'host e' il servizio foreground
 * SessionMonitorService (hook di avvio/stop qui sotto): il servizio
 * ospita il controller (passi 357/359, client BLE HR dedicato, HR
 * solo se fresco) e persiste i tick; questa vista li rilegge al
 * load e il suo stato «attivo» viene dal flag persistito, mai
 * dichiarato a vuoto. Senza hook ne' controller (test host) resta
 * la sola logica. Comportamento reale del servizio sul dispositivo
 * NON provato: dichiarato in work-state.
 */
class SessionMonitorViewModel(private val store: SessionMonitorStore) : ViewModel() {

    private val _state = MutableStateFlow(MonitorState())
    val state: StateFlow<MonitorState> = _state

    private var controller: SessionMonitorController? = null

    /** Inoltrato a ogni aggiornamento: (risultato motore, tick correnti, monitoraggio in esecuzione). */
    var onDetection: ((DetectionResult, List<DetectionTick>, Boolean) -> Unit)? = null

    fun attachController(c: SessionMonitorController) { controller = c }

    /**
     * Passo 411: base FC a riposo reale calcolata da MainActivity dai
     * valori giornalieri locali (RestingHrBaseLogic); aggiorna lo stato
     * e reinoltra il risultato del motore, cosi' l'analisi sforzo delle
     * sessioni automatiche la dichiara. null = base non calcolabile.
     */
    fun setRestingBase(baseBpm: Int?) {
        _state.value = _state.value.copy(restingHrBaseBpm = baseBpm)
        onDetection?.invoke(_state.value.result, _state.value.ticks, _state.value.running)
    }

    /** Hook del servizio foreground (passo 360): impostati da MainActivity. */
    var serviceStartHook: (() -> Unit)? = null
    var serviceStopHook: (() -> Unit)? = null

    fun load() {
        val (ticks, rejected) = SessionMonitorLogic.parseTicks(store.readRaw() ?: "")
        _state.value = MonitorState(running = store.readRunning(), ticks = ticks, rejectedPersistedRows = rejected)
        // Passo 382: l'inoltro avviene SEMPRE, anche con registro vuoto:
        // la vista deve sapere che il monitoraggio e' collegato (e se
        // e' in esecuzione) anche prima del primo campione, mai restare
        // allo stato «mai avviato» per un giro reale senza tick.
        onDetection?.invoke(_state.value.result, ticks, _state.value.running)
    }

    /** Callback del controller Android: stato vero, persistenza e inoltro. */
    fun onControllerState(newState: MonitorState) {
        _state.value = newState
        store.writeRaw(SessionMonitorLogic.serializeTicks(newState.ticks))
        store.writeRunning(newState.running)
        onDetection?.invoke(newState.result, newState.ticks, newState.running)
    }

    fun startMonitor(nowSec: Long) {
        val c = controller
        if (c != null) { c.start(nowSec); return }
        serviceStartHook?.invoke()
        onControllerState(SessionMonitorLogic.start(_state.value, nowSec))
    }

    fun stopMonitor() {
        val c = controller
        if (c != null) { c.stop(); return }
        serviceStopHook?.invoke()
        onControllerState(SessionMonitorLogic.stop(_state.value))
    }
}
