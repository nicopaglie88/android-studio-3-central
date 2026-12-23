package it.evoluzione.evo4.ui.sessioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Store del registro sessioni manuali (in app: SharedPreferences). */
interface ManualSessionStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * ViewModel controlli manuali + vista Rilevamenti (passo 356, fronte 7).
 * Avvio/stop passano dalla logica pura del passo 356; lo stop fonde con
 * le sessioni automatiche NOTE al ViewModel (vuote finche' il servizio
 * di monitoraggio non e' cablato: la fusione dichiara NON_RILEVATA,
 * mai un combacio inventato). Ogni mutazione riuscita persiste subito.
 */
class ManualSessionViewModel(private val store: ManualSessionStore) : ViewModel() {

    private val _control = MutableStateFlow(ManualControlState())
    val control: StateFlow<ManualControlState> = _control

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    private val _view = MutableStateFlow(buildSessionsView(null, emptyList(), monitoringConnected = false))
    val view: StateFlow<SessionsViewState> = _view

    fun load() {
        _control.value = parseManualControl(store.readRaw())
        refreshView()
    }

    private fun refreshView() {
        _view.value = buildSessionsView(null, _control.value.closed, monitoringConnected = false)
    }

    private fun apply(result: ManualControlResult) {
        if (result.reason != null) { _message.value = result.reason; return }
        _control.value = result.state
        store.writeRaw(serializeManualControl(result.state))
        _message.value = result.closedNow?.let { "sessione ${it.type} chiusa: ${verdictText(it)}" }
        refreshView()
    }

    fun start(type: ManualSessionType, nowSec: Long) = apply(startManual(_control.value, type, nowSec))

    fun stop(nowSec: Long) = apply(stopManual(_control.value, nowSec))
}
