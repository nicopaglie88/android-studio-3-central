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
    private val evidenceStore: ChecklistEvidenceStore? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<DeviceTestReadinessUiState?>(null)
    val state: StateFlow<DeviceTestReadinessUiState?> = _state

    private var declared: List<DeclaredPrerequisite> = emptyList()
    private var evidence: List<DeclaredEvidence> = emptyList()

    private fun current(message: String? = null): DeviceTestReadinessUiState {
        var s = buildDeviceTestReadinessUiState(declared)
        if (evidenceStore != null) s = s.copy(session = buildDeviceTestSessionState(declared, evidence))
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        var s = persistDeviceTestReadinessData(store, declared, message)
        if (evidenceStore != null) s = s.copy(session = buildDeviceTestSessionState(declared, evidence))
        _state.value = s
    }

    fun load() {
        declared = parseDeclaredPrerequisites(store.readDeclaredRaw())
        evidence = evidenceStore?.let { parseEvidence(it.readEvidenceRaw()) } ?: emptyList()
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
