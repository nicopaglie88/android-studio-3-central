package it.evoluzione.evo4.ui.seduta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant

/**
 * ViewModel dettaglio seduta: apre una seduta esistente da Room (ripresa =
 * stesso UUID riportato ACTIVE, mai un duplicato), applica toggle/modifiche
 * serie persistendole subito in Room e chiude la seduta come COMPLETED.
 */
class SedutaViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<SedutaState?>(null)
    val state: StateFlow<SedutaState?> = _state

    fun open(sessionId: String) {
        viewModelScope.launch {
            val session = repository.allSessions().firstOrNull { it.id == sessionId } ?: return@launch
            val resumed = if (session.status == SessionStatus.DRAFT) {
                session.copy(status = SessionStatus.ACTIVE,
                    startedAt = session.startedAt ?: Instant.now().toString())
                    .also { repository.saveSession(it) }
            } else session
            _state.value = buildSeduta(resumed)
        }
    }

    fun toggle(exercisePosition: Int, setPosition: Int) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = toggleSet(current, exercisePosition, setPosition)
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated) }
        }
    }

    fun update(exercisePosition: Int, setPosition: Int, reps: Int?, weightKg: Double?) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = updateSet(current, exercisePosition, setPosition, reps, weightKg)
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated) }
        }
    }

    /** Chiude la seduta (COMPLETED, endedAt ora). Se non chiudibile, stato invariato. */
    fun close() {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = closeSession(current, Instant.now().toString())
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated) }
        }
    }
}
