package it.evoluzione.evo4.ui.accettazione

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Porte di accettazione (checklist P1-49): gli esiti delle
 * 5 porte sono DICHIARATI in questa schermata e persistiti in locale
 * (AcceptanceGatesStore, in app SharedPreferences). L'accettazione
 * reale NON e' eseguita ne' presunta: questa vista aggrega solo
 * esiti dichiarati. Rifiuto = nessun salvataggio e motivo mostrato.
 */
class AcceptanceGatesViewModel(
    private val store: AcceptanceGatesStore,
) : ViewModel() {

    private val _state = MutableStateFlow<AcceptanceGatesUiState?>(null)
    val state: StateFlow<AcceptanceGatesUiState?> = _state

    private var declaredResults: List<DeclaredGateResult> = emptyList()

    private fun current(message: String? = null): AcceptanceGatesUiState {
        val s = buildAcceptanceGatesUiState(declaredResults)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistAcceptanceGatesData(store, declaredResults, message)
    }

    fun load() {
        declaredResults = parseGateResults(store.readResultsRaw())
        _state.value = current()
    }

    fun addResult(gateId: String, outcome: AcceptanceGateOutcome) {
        val r = addDeclaredGateResult(declaredResults, DeclaredGateResult(gateId, outcome))
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Esito porta di accettazione dichiarato: $gateId ${outcome.name}")
    }

    fun removeResult(gateId: String) {
        val r = removeDeclaredGateResult(declaredResults, gateId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Esito porta di accettazione $gateId rimosso dai dichiarati")
    }
}
