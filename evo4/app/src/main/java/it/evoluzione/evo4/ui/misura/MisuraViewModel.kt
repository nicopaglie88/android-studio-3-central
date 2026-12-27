package it.evoluzione.evo4.ui.misura

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel Misura/Acqua: carica lo snapshot di oggi da Room e persiste
 * subito ogni scrittura valida via EvoRepository.saveDailyValue (upsert
 * sulla chiave naturale (code, date): replay e correzioni senza duplicati).
 * Input non valido = nessuna scrittura, stato invariato.
 */
class MisuraViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<MisuraState?>(null)
    val state: StateFlow<MisuraState?> = _state

    fun load(date: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            // Lotto 789 (E61): ultima pesata nei 30 giorni precedenti, per
            // dichiarare in Misura il ripiego che la Dashboard mostra.
            val lastWeight = repository.snapshotsBetween(
                date.minusDays(30).toString(), date.minusDays(1).toString())
                .mapNotNull { s -> s.value(WEIGHT_CODE)?.let { s.recordDate to it } }
                .maxByOrNull { it.first }
            _state.value = buildMisuraState(repository.snapshot(date.toString()), lastWeight)
        }
    }

    fun saveWeight(input: String) {
        viewModelScope.launch {
            val iso = LocalDate.now().toString()
            val record = weightRecord(iso, input) ?: return@launch
            repository.saveDailyValue(record)
            load()
        }
    }

    fun addWater(inputMl: String) {
        viewModelScope.launch {
            val iso = LocalDate.now().toString()
            val existing = repository.snapshot(iso).value(WATER_CODE)
            val record = waterRecord(iso, existing, inputMl) ?: return@launch
            repository.saveDailyValue(record)
            load()
        }
    }
}
