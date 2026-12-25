package it.evoluzione.evo4.ui.seduta

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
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

    /**
     * Lotto 597 (S3b): apertura di una seduta INESISTENTE (es. appena
     * eliminata) dichiarata — mai caricamento infinito. True = la
     * schermata mostra «Seduta non trovata» con Indietro sempre visibile.
     */
    private val _notFound = MutableStateFlow(false)
    val notFound: StateFlow<Boolean> = _notFound

    /** Seduta precedente completata (per i pesi a fianco, lotto 495). */
    private var previous: WorkoutSessionRecord? = null

    fun open(sessionId: String) {
        _notFound.value = false
        _state.value = null
        viewModelScope.launch {
            val all = repository.allSessions()
            val session = all.firstOrNull { it.id == sessionId }
            if (session == null) {
                _notFound.value = true
                return@launch
            }
            val resumed = if (session.status == SessionStatus.DRAFT) {
                session.copy(status = SessionStatus.ACTIVE,
                    startedAt = session.startedAt ?: Instant.now().toString())
                    .also { repository.saveSession(it) }
            } else session
            previous = previousSessionFor(resumed, all)
            _state.value = buildSeduta(resumed, previous)
        }
    }

    /** Inserimento rapido peso: +/- passi da 2,5 kg dalla base migliore (lotto 495). */
    fun quickWeight(exercisePosition: Int, setPosition: Int, steps: Int) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        val newWeight = quickAdjustWeight(
            currentKg = set.weightKg,
            previousKg = previousWeightFor(ex.exerciseName, setPosition, previous),
            targetKg = null, steps = steps,
        )
        update(exercisePosition, setPosition, set.reps, newWeight)
    }

    fun toggle(exercisePosition: Int, setPosition: Int) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = toggleSet(current, exercisePosition, setPosition)
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated, previous) }
        }
    }

    fun update(exercisePosition: Int, setPosition: Int, reps: Int?, weightKg: Double?) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = updateSet(current, exercisePosition, setPosition, reps, weightKg)
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated, previous) }
        }
    }

    /** Peso DIRETTO numerico su una serie (lotto 540): reps invariati. */
    fun setWeight(exercisePosition: Int, setPosition: Int, weightKg: Double) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        update(exercisePosition, setPosition, set.reps, weightKg)
    }

    /**
     * Eliminazione fisica della seduta aperta (lotto 539).
     * Lotto 597 (S3a): [onDone] scatta SOLO a cancellazione completata —
     * chi chiama ricarica la lista/naviga via da quel momento, mai prima
     * (la corsa load/delete fotografava la seduta a meta' cancellazione).
     */
    fun deleteCurrent(onDone: () -> Unit = {}) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            repository.deleteSession(current.id)
            _state.value = null
            onDone()
        }
    }

    /** Chiude la seduta (COMPLETED, endedAt ora). Se non chiudibile, stato invariato. */
    fun close() {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = closeSession(current, Instant.now().toString())
            if (updated != current) { repository.saveSession(updated); _state.value = buildSeduta(updated, previous) }
        }
    }
}
