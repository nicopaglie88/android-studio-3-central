package it.evoluzione.evo4.ui.storici

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel Storici: carica da Room tutti i giorni locali, il diario di
 * ciascun giorno con dati e tutte le sedute; la selezione onesta
 * (pesate reali, pasti registrati, sole sedute completate) e' in StoriciLogic.
 */
class StoriciViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<StoriciUiState?>(null)
    val state: StateFlow<StoriciUiState?> = _state

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val snapshots = repository.snapshotsBetween("2000-01-01", today.toString())
            val diaries = snapshots.associate { it.recordDate to repository.diary(it.recordDate) }
            _state.value = buildStorici(snapshots, diaries, repository.allSessions())
        }
    }

    /** Lotto 811 (E72): cancellazione seduta dallo Storico (tap prolungato + conferma in UI). */
    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            load()
        }
    }
}
