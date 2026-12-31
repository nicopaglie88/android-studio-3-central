package it.evoluzione.evo4.ui.scheda

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID

data class PlanEditState(
    val plans: List<WorkoutPlanRecord>,
    val selected: WorkoutPlanRecord?,
    /** Esito dell'ultimo import da PDF (lotto 495): null = nessun import in questo giro. */
    val importReport: String? = null,
    /** Sedute locali per lo storico per esercizio in apertura scheda (lotto 536). */
    val sessions: List<it.evoluzione.evo4.data.model.WorkoutSessionRecord> = emptyList(),
)

/**
 * ViewModel editor schede: carica le schede da Room, applica le operazioni
 * pure di PlanEditLogic e persiste subito via EvoRepository.savePlan
 * (UUID client generato qui alla creazione, mai rigenerato nelle modifiche).
 */
class PlanEditViewModel(private val repository: EvoRepository) : ViewModel() {

    private val _state = MutableStateFlow<PlanEditState?>(null)
    val state: StateFlow<PlanEditState?> = _state

    fun load(selectId: String? = null) {
        viewModelScope.launch {
            val plans = repository.allPlans()
            val selected = plans.firstOrNull { it.id == selectId }
                ?: _state.value?.selected?.let { cur -> plans.firstOrNull { it.id == cur.id } }
                ?: plans.firstOrNull { it.isActive } ?: plans.firstOrNull()
            _state.value = PlanEditState(plans, selected, sessions = repository.allSessions())
        }
    }

    /**
     * Import scheda da PDF (lotto 495): estrae il testo embedded dai
     * byte del file scelto, lo interpreta con parsePlanText e salva la
     * scheda SOLO se almeno un esercizio e' riconosciuto. L'esito
     * (riuscito o rifiutato, col motivo) resta visibile nello stato.
     */
    fun importPdf(bytes: ByteArray, suggestedName: String) {
        viewModelScope.launch {
            val text = it.evoluzione.evo4.data.pdf.extractPdfText(bytes)
            val fontsWithoutMap = it.evoluzione.evo4.data.pdf.pdfFontsWithoutToUnicode(bytes)
            val result = if (text.isBlank()) null else parsePlanText(
                text, UUID.randomUUID().toString(),
                importedPlanName(suggestedName),
                Instant.now().toString(),
            )
            if (result != null) repository.savePlan(result.plan)
            val plans = repository.allPlans()
            _state.value = PlanEditState(
                plans = plans,
                selected = result?.plan ?: _state.value?.selected
                    ?: plans.firstOrNull { it.isActive } ?: plans.firstOrNull(),
                importReport = pdfImportSummary(result, fontsWithoutMap),
                sessions = repository.allSessions(),
            )
        }
    }

    fun select(planId: String) {
        val current = _state.value ?: return
        _state.value = current.copy(selected = current.plans.firstOrNull { it.id == planId })
    }

    fun create(name: String) {
        viewModelScope.launch {
            val now = Instant.now().toString()
            val plan = createPlan(UUID.randomUUID().toString(), name, now,
                makeActive = repository.allPlans().isEmpty()) ?: return@launch
            repository.savePlan(plan)
            load(plan.id)
        }
    }

    private fun mutate(transform: (WorkoutPlanRecord) -> WorkoutPlanRecord) {
        val selected = _state.value?.selected ?: return
        viewModelScope.launch {
            val updated = transform(selected)
            if (updated != selected) { repository.savePlan(updated); load(updated.id) }
        }
    }

    fun rename(name: String) = mutate { renamePlan(it, name, Instant.now().toString()) }

    /** Lotto 913 (E95, scheda n. 17): rinomina di una scheda QUALSIASI dalla
     *  lista (anche non selezionata, es. appena importata): la logica pura
     *  rifiuta nomi vuoti o uguali; salva solo se il record cambia davvero. */
    fun renamePlanById(planId: String, name: String) {
        val current = _state.value ?: return
        val target = current.plans.firstOrNull { it.id == planId } ?: return
        viewModelScope.launch {
            val updated = renamePlan(target, name, Instant.now().toString())
            if (updated != target) { repository.savePlan(updated); load(current.selected?.id) }
        }
    }

    fun addDay(label: String) = mutate { addDay(it, label, Instant.now().toString()) }

    fun removeDay(dayPosition: Int) = mutate { removeDay(it, dayPosition, Instant.now().toString()) }

    fun addExercise(dayPosition: Int, name: String, targetSets: Int, targetReps: String?,
                    targetWeightKg: Double?, restSeconds: Int?) =
        mutate { addExercise(it, dayPosition, name, targetSets, targetReps, targetWeightKg, restSeconds, Instant.now().toString()) }

    fun removeExercise(dayPosition: Int, exercisePosition: Int) =
        mutate { removeExercise(it, dayPosition, exercisePosition, Instant.now().toString()) }

    /** Lotto 994 (scheda n. 39): interruttore singolo/doppio per
     *  esercizio — persiste subito nella scheda via mutate/savePlan. */
    fun setExercisePerSide(dayPosition: Int, exercisePosition: Int, on: Boolean) =
        mutate { setExercisePerSide(it, dayPosition, exercisePosition, on, Instant.now().toString()) }

    /** Eliminazione della scheda selezionata (lotto 533): fisica via repository + eventuale promozione della prima restante ad attiva. */
    fun deleteSelected() {
        val selected = _state.value?.selected ?: return
        deletePlanById(selected.id)
    }

    /** Eliminazione di una scheda qualsiasi dalla LISTA (lotto 540): stessa logica pura e stessa promozione della 533. */
    fun deletePlanById(planId: String) {
        val current = _state.value ?: return
        viewModelScope.launch {
            val outcome = plansAfterDelete(current.plans, planId, Instant.now().toString())
            if (!outcome.found) return@launch
            repository.deletePlan(planId)
            outcome.changedToSave.forEach { repository.savePlan(it) }
            load(outcome.newSelectedId)
        }
    }

    fun setActive() {
        val current = _state.value ?: return
        val selected = current.selected ?: return
        viewModelScope.launch {
            activateOnly(current.plans, selected.id, Instant.now().toString())
                .forEach { repository.savePlan(it) }
            load(selected.id)
        }
    }

    /** Lotto 973 (scheda n. 31): attivazione col TAP sulla card della
     *  scheda in lista — attiva [planId] (unica attiva) e la seleziona. */
    fun setActiveById(planId: String) {
        val current = _state.value ?: return
        if (current.plans.none { it.id == planId }) return
        viewModelScope.launch {
            activateOnly(current.plans, planId, Instant.now().toString())
                .forEach { repository.savePlan(it) }
            load(planId)
        }
    }
}
