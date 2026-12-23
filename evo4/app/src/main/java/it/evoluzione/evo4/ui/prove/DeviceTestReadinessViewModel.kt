package it.evoluzione.evo4.ui.prove

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Piano di collaudo su dispositivo (passo 346, fronte 4):
 * i prerequisiti dichiarati soddisfatti per le voci del piano sono
 * DICHIARATI in questa schermata e persistiti in locale
 * (DeviceTestReadinessStore, in app SharedPreferences). La prontezza
 * dichiarata NON e' un collaudo: nessuna voce risulta mai superata
 * da questa vista (testedCount resta 0) e nessuna voce e'
 * eseguibile nei run automatici. Rifiuto = nessun salvataggio e
 * motivo mostrato.
 */
class DeviceTestReadinessViewModel(
    private val store: DeviceTestReadinessStore,
) : ViewModel() {

    private val _state = MutableStateFlow<DeviceTestReadinessUiState?>(null)
    val state: StateFlow<DeviceTestReadinessUiState?> = _state

    private var declared: List<DeclaredPrerequisite> = emptyList()

    private fun current(message: String? = null): DeviceTestReadinessUiState {
        val s = buildDeviceTestReadinessUiState(declared)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistDeviceTestReadinessData(store, declared, message)
    }

    fun load() {
        declared = parseDeclaredPrerequisites(store.readDeclaredRaw())
        _state.value = current()
    }

    fun addPrerequisite(itemId: String, prerequisiteId: String) {
        val r = addDeclaredPrerequisite(declared, itemId, prerequisiteId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declared = r.declared
        persist("Prerequisito $prerequisiteId dichiarato per $itemId salvato")
    }

    fun removePrerequisite(itemId: String, prerequisiteId: String) {
        val r = removeDeclaredPrerequisite(declared, itemId, prerequisiteId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declared = r.declared
        persist("Prerequisito $prerequisiteId rimosso dai dichiarati per $itemId")
    }
}
