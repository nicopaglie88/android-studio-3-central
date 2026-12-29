package it.evoluzione.evo4.ui.impostazioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.parseMaxHrReference

/**
 * ViewModel Impostazioni: carica le preferenze persistite e salva tramite
 * saveSettings (logica pura host-verificata): un salvataggio rifiutato
 * non sovrascrive mai le preferenze esistenti.
 */
class ImpostazioniViewModel(
    private val store: SettingsStore,
    private val refStore: CardioRefStore? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<ImpostazioniUiState?>(null)
    val state: StateFlow<ImpostazioniUiState?> = _state

    fun load() {
        _state.value = buildImpostazioni(parseSettings(store.readRaw()))
            .copy(fcMaxText = fcMaxSettingsText(currentRef()))
    }

    private fun currentRef() = refStore?.let { parseMaxHrReference(it.readRefRaw()) }

    private fun publishFcMax(message: String) {
        val cur = _state.value ?: buildImpostazioni(parseSettings(store.readRaw()))
        _state.value = cur.copy(fcMaxText = fcMaxSettingsText(currentRef()), savedMessage = message)
    }

    /** FCmax misurata (lotto 929: campo in Impostazioni, store condiviso con Cardio). */
    fun setMeasuredMaxHr(bpm: Int) {
        val rs = refStore ?: return
        publishFcMax(saveMeasuredFcMax(rs, bpm))
    }

    /** FCmax stimata da eta' (Tanaka, dichiarata stima). */
    fun setEstimatedMaxHr(ageYears: Int) {
        val rs = refStore ?: return
        publishFcMax(saveEstimatedFcMax(rs, ageYears))
    }

    /** Rimozione del riferimento FCmax. */
    fun clearMaxHr() {
        val rs = refStore ?: return
        publishFcMax(clearFcMax(rs))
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
