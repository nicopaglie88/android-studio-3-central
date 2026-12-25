package it.evoluzione.evo4.ui.impostazioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Impostazioni: carica le preferenze persistite e salva tramite
 * saveSettings (logica pura host-verificata): un salvataggio rifiutato
 * non sovrascrive mai le preferenze esistenti.
 */
class ImpostazioniViewModel(private val store: SettingsStore) : ViewModel() {

    private val _state = MutableStateFlow<ImpostazioniUiState?>(null)
    val state: StateFlow<ImpostazioniUiState?> = _state

    fun load() {
        _state.value = buildImpostazioni(parseSettings(store.readRaw()))
    }

    /** @return true se salvato; false se almeno un campo e' rifiutato (nulla scritto). */
    fun save(stepGoalText: String, weeklyWorkoutsText: String, weightGoalText: String): Boolean {
        val (saved, newState) = saveSettings(store, stepGoalText, weeklyWorkoutsText, weightGoalText)
        _state.value = newState
        return saved
    }

    /** Obiettivi macro Diario (lotto 583): modificabili da Nicola. */
    fun saveMacroGoals(proteinText: String, carbsText: String, fatText: String): Boolean {
        val (saved, newState) = saveMacroGoals(store, proteinText, carbsText, fatText)
        _state.value = newState
        return saved
    }

    /** Profilo BMR (lotto 493; vita opzionale dal lotto 546). */
    fun saveProfile(heightText: String, birthYearText: String, sexText: String, waistText: String): Boolean {
        val (saved, newState) = saveProfile(store, heightText, birthYearText, sexText, waistText)
        _state.value = newState
        return saved
    }
}
