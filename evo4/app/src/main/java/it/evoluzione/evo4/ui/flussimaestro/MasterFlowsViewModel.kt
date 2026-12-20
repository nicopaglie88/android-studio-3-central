package it.evoluzione.evo4.ui.flussimaestro

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Flussi maestro (checklist P1-48): gli esiti dei passi dei
 * 5 flussi sono DICHIARATI in questa schermata e persistiti in locale
 * (MasterFlowsStore, in app SharedPreferences). L'esecuzione reale dei
 * flussi sull'app NON e' collegata: questa vista aggrega solo esiti
 * dichiarati, mai flussi eseguiti. Rifiuto = nessun salvataggio e
 * motivo mostrato.
 */
class MasterFlowsViewModel(
    private val store: MasterFlowsStore,
) : ViewModel() {

    private val _state = MutableStateFlow<MasterFlowsUiState?>(null)
    val state: StateFlow<MasterFlowsUiState?> = _state

    private var declaredResults: List<DeclaredFlowStepResult> = emptyList()

    private fun current(message: String? = null): MasterFlowsUiState {
        val s = buildMasterFlowsUiState(declaredResults)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistMasterFlowsData(store, declaredResults, message)
    }

    fun load() {
        declaredResults = parseFlowStepResults(store.readResultsRaw())
        _state.value = current()
    }

    fun addResult(flowId: String, stepId: String, outcome: MasterFlowOutcome) {
        val r = addDeclaredFlowStepResult(declaredResults, DeclaredFlowStepResult(flowId, stepId, outcome))
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Esito flusso maestro dichiarato: $flowId/$stepId ${outcome.name}")
    }

    fun removeResult(flowId: String, stepId: String) {
        val r = removeDeclaredFlowStepResult(declaredResults, flowId, stepId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Esito flusso maestro $flowId/$stepId rimosso dai dichiarati")
    }
}
