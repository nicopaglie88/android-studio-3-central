package it.evoluzione.evo4.ui.formule

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Formule (checklist P1-44): coefficienti base e
 * modificati e dati del giorno di anteprima sono DICHIARATI in
 * questa schermata e persistiti in locale (FormulasStore, in app
 * SharedPreferences). L'applicazione reale ai calcoli dell'app NON
 * e' collegata: il fabbisogno reale resta quello del backend.
 * Rifiuto = nessun salvataggio e motivo mostrato.
 */
class FormulasViewModel(
    private val store: FormulasStore,
) : ViewModel() {

    private val _state = MutableStateFlow<FormulasUiState?>(null)
    val state: StateFlow<FormulasUiState?> = _state

    private var baseline: List<DeclaredCoefficient> = emptyList()
    private var modified: List<DeclaredCoefficient> = emptyList()
    private var inputs: DeltaPreviewInputs? = null

    private fun current(message: String? = null): FormulasUiState {
        val s = buildFormulasUiState(baseline, modified, inputs)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistFormulasData(store, baseline, modified, inputs, message)
    }

    fun load() {
        baseline = parseCoefficients(store.readBaselineRaw())
        modified = parseCoefficients(store.readModifiedRaw())
        inputs = parsePreviewInputs(store.readInputsRaw())
        _state.value = current()
    }

    private fun setCoefficient(isBaseline: Boolean, id: String, valueText: String) {
        val value = parseCoefficientValue(valueText)
        if (value == null) { _state.value = current("Valore «$valueText» non numerico o non finito: rifiutato, mai corretto"); return }
        val r = setDeclaredCoefficient(if (isBaseline) baseline else modified, DeclaredCoefficient(id, value))
        if (r.reason != null) { _state.value = current(r.reason); return }
        if (isBaseline) baseline = r.declared else modified = r.declared
        persist("Coefficiente «${id.trim()}» dichiarato come ${if (isBaseline) "base" else "modificato"}: $value (solo anteprima, applicazione reale non collegata)")
    }

    fun setBaseline(id: String, valueText: String) = setCoefficient(true, id, valueText)
    fun setModified(id: String, valueText: String) = setCoefficient(false, id, valueText)

    private fun removeCoefficient(isBaseline: Boolean, id: String) {
        val r = removeDeclaredCoefficient(if (isBaseline) baseline else modified, id)
        if (r.reason != null) { _state.value = current(r.reason); return }
        if (isBaseline) baseline = r.declared else modified = r.declared
        persist("Coefficiente «${id.trim()}» rimosso dai ${if (isBaseline) "base" else "modificati"}: di nuovo non impostato")
    }

    fun removeBaseline(id: String) = removeCoefficient(true, id)
    fun removeModified(id: String) = removeCoefficient(false, id)

    fun setInputs(intakeText: String, baseRequirementText: String, stepsText: String, cardioText: String) {
        val intake = parseCoefficientValue(intakeText)
        val baseReq = parseCoefficientValue(baseRequirementText)
        val steps = stepsText.trim().toIntOrNull()
        val cardio = cardioText.trim().toIntOrNull()
        if (intake == null || baseReq == null || steps == null || cardio == null) {
            _state.value = current("Dati del giorno non numerici: rifiutati, mai corretti"); return
        }
        val candidate = validatedPreviewInputs(DeltaPreviewInputs(intake, baseReq, steps, cardio))
        if (candidate == null) { _state.value = current("Dati del giorno negativi: rifiutati, anteprima mai calcolata su dati corretti in silenzio"); return }
        inputs = candidate
        persist("Dati del giorno di anteprima dichiarati: introiti $intake kcal, fabbisogno base $baseReq kcal, $steps passi, ${it.evoluzione.evo4.ui.home.minutiLabelIT(cardio)} cardio")
    }

    fun clearInputs() {
        if (inputs == null) { _state.value = current("Nessun dato del giorno dichiarato: rimozione rifiutata"); return }
        inputs = null
        persist("Dati del giorno di anteprima rimossi: nessuna anteprima senza i dati del giorno")
    }
}
