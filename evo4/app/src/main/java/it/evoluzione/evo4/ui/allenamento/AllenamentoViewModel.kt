package it.evoluzione.evo4.ui.allenamento

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/**
 * ViewModel Allenamento: legge schede e sedute da Room via EvoRepository
 * (sola lettura locale) e assembla con [buildAllenamento]. L'avvio di una
 * giornata crea la seduta ACTIVE da [WorkoutSessionRecord.fromPlanDay] con
 * UUID client (chiave di idempotenza) e la persiste in Room; la ripresa di
 * una seduta esistente la riporta ACTIVE senza duplicarla (stesso UUID).
 */
class AllenamentoViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<AllenamentoState?>(null)
    val state: StateFlow<AllenamentoState?> = _state

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            // Lotto 883 (K4): snapshot Health di oggi (cardio/passi)
            // per la giornata Cardio/Camminata della scheda del tipo.
            val snap = repository.snapshot(today.toString())
            _state.value = buildAllenamento(
                AllenamentoInput(repository.allPlans(), repository.allSessions(), today.toString(),
                    todayCardioMin = snap.cardioTrainingMin, todaySteps = snap.steps))
        }
    }

    /** Avvia oggi la giornata [dayPosition] della scheda [planId]; poi ricarica.
     *  [onCreated] riceve l'UUID della seduta creata (per aprirne il dettaglio). */
    fun startDay(planId: String, dayPosition: Int, today: LocalDate = LocalDate.now(), onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val plan = repository.allPlans().firstOrNull { it.id == planId } ?: return@launch
            val day = plan.days.firstOrNull { it.position == dayPosition } ?: return@launch
            // Lotto 597 (S4): seduta ACTIVE/DRAFT gia' esistente per
            // questa giornata oggi = si RIPRENDE quella (onCreated col
            // suo id), mai una seconda seduta sulla stessa giornata.
            existingSessionForDay(repository.allSessions(), day.label, today.toString())?.let { existing ->
                onCreated(existing.id)
                load(today)
                return@launch
            }
            val sessionId = UUID.randomUUID().toString()
            // Lotto 528: se Nicola avvia una giornata diversa dalla
            // proposta, la seduta nasce su QUELLA giornata e la scelta
            // e' dichiarata nelle note della seduta stessa.
            val note = PlanDayChoiceLogic.sessionNoteForChoice(
                plan, repository.allSessions(), today.toString(), dayPosition)
            repository.saveSession(
                WorkoutSessionRecord.fromPlanDay(
                    id = sessionId, plan = plan, day = day,
                    sessionDate = today.toString(), startedAt = Instant.now().toString(),
                ).let { if (note != null) it.copy(notes = note) else it })
            onCreated(sessionId)
            load(today)
        }
    }

    /**
     * Lotto 823 (E75, spec. Nicola 2026-12-28 08:08): cancellazione di
     * una seduta ANCHE dalla sezione Allenamento (prima esisteva solo
     * in Storici, lotto 811): stesso repository.deleteSession provato
     * sul campo da Storici; poi ricarica la pagina.
     */
    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            load()
        }
    }

    /** Riprende una seduta esistente (stesso UUID, stato ACTIVE); poi ricarica. */
    fun resume(sessionId: String, today: LocalDate = LocalDate.now()) {
        viewModelScope.launch {
            val session = repository.allSessions().firstOrNull { it.id == sessionId } ?: return@launch
            repository.saveSession(session.copy(
                status = it.evoluzione.evo4.data.model.SessionStatus.ACTIVE,
                startedAt = session.startedAt ?: Instant.now().toString()))
            load(today)
        }
    }
}
