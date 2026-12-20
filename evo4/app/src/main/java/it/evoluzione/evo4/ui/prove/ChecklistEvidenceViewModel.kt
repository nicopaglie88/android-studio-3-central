package it.evoluzione.evo4.ui.prove

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Tracciabilita' prove checklist (parte trattabile di
 * INC-12): i riferimenti-prova per voce dell'elenco atteso dichiarato
 * (le 6 voci INC da collaudare) sono DICHIARATI in questa schermata e
 * persistiti in locale (ChecklistEvidenceStore, in app
 * SharedPreferences). Il backup delle prove NON e' eseguito ne'
 * presunto e il contenuto delle prove non e' verificato: questa
 * vista indicizza solo riferimenti dichiarati. Rifiuto = nessun
 * salvataggio e motivo mostrato.
 */
class ChecklistEvidenceViewModel(
    private val store: ChecklistEvidenceStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ChecklistEvidenceUiState?>(null)
    val state: StateFlow<ChecklistEvidenceUiState?> = _state

    private var evidence: List<DeclaredEvidence> = emptyList()

    private fun current(message: String? = null): ChecklistEvidenceUiState {
        val s = buildChecklistEvidenceUiState(ChecklistEvidenceExpectedItems, evidence)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistChecklistEvidenceData(store, ChecklistEvidenceExpectedItems, evidence, message)
    }

    fun load() {
        evidence = parseEvidence(store.readEvidenceRaw())
        _state.value = current()
    }

    fun addEvidence(itemId: String, kindId: String, reference: String) {
        val r = addDeclaredEvidence(evidence, ChecklistEvidenceExpectedItems, itemId, kindId, reference)
        if (r.reason != null) { _state.value = current(r.reason); return }
        evidence = r.evidence
        persist("Riferimento-prova dichiarato per $itemId salvato")
    }

    fun removeEvidence(itemId: String, kindId: String, reference: String) {
        val r = removeDeclaredEvidence(evidence, itemId, kindId, reference)
        if (r.reason != null) { _state.value = current(r.reason); return }
        evidence = r.evidence
        persist("Riferimento-prova per $itemId rimosso dai dichiarati")
    }
}
