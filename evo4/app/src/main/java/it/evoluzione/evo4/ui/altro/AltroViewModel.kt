package it.evoluzione.evo4.ui.altro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel sezione Altro: testata da soli fatti locali verificabili
 * (giorni con dati in Room e numero di schede). Nessun conteggio inventato.
 */
class AltroViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<AltroUiState?>(null)
    val state: StateFlow<AltroUiState?> = _state

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val localDays = repository.snapshotsBetween("2000-01-01", today.toString()).size
            _state.value = buildAltroState(localDays, repository.allPlans().size)
        }
    }
}
