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
 * Lotto 608 (Seduta palestra, mockup 15): all'apertura precarica kg/reps
 * delle serie vuote dall'ultima seduta (persistiti solo se cambiati),
 * espone i target reps della scheda per la riga «Target», e gestisce il
 * conto alla rovescia della pausa (scadenza in epoch ms; +30s e Salta).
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

    /** Lotto 834 (E78): peso corporeo piu' recente dalle pesate locali. */
    private var bodyWeightKg: Double? = null

    /**
     * Lotto 856 (E78 residuo — chiamante Android): tick del monitoraggio
     * e profilo Cardio, forniti da MainActivity. Entrambi opzionali: se
     * non impostati, close() segue il percorso del lotto 845 identico.
     * I tick sono letti dal provider a ogni chiusura (stato fresco
     * della prefs «evo4_monitor», mai una copia stantia).
     */
    var monitorTicksProvider: (() -> List<it.evoluzione.evo4.ui.sessioni.DetectionTick>)? = null
    var cardioProfileProvider: (() -> CardioProfileInput?)? = null

    /** Target reps per esercizio (dalla scheda della seduta), chiave = nome minuscolo. */
    private var targetReps: Map<String, String?> = emptyMap()

    /** Scadenza del conto alla rovescia pausa (epoch ms); null = pausa non attiva. */
    private val _restEndsAtMs = MutableStateFlow<Long?>(null)
    val restEndsAtMs: StateFlow<Long?> = _restEndsAtMs

    private fun publish(session: WorkoutSessionRecord) {
        _state.value = buildSeduta(session, previous, targetReps, bodyWeightKg)
    }

    fun open(sessionId: String) {
        _notFound.value = false
        _state.value = null
        _restEndsAtMs.value = null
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
            // Lotto 834 (E78): peso corporeo per le presunte MET del
            // riepilogo — ultima pesata locale, assente = nessuna kcal.
            bodyWeightKg = latestBodyWeightKg(repository.weightHistory())
            // Target reps dalla giornata di scheda della seduta.
            targetReps = if (resumed.planId != null) {
                val plan = repository.allPlans().firstOrNull { it.id == resumed.planId }
                val day = plan?.days?.firstOrNull { it.position == resumed.planDayPosition }
                day?.exercises?.associate { it.exerciseName.lowercase() to it.targetReps } ?: emptyMap()
            } else emptyMap()
            // Precarico kg/reps dall'ultima volta (mockup 15): persiste
            // solo se il precarico cambia davvero qualcosa.
            val prefilled = prefillFromPrevious(resumed, previous)
            if (prefilled != resumed) repository.saveSession(prefilled)
            publish(prefilled)
        }
    }

    /** Inserimento rapido peso: +/- passi da 2,5 kg dalla base migliore (lotto 495). */
    fun quickWeight(exercisePosition: Int, setPosition: Int, steps: Int) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        val newWeight = quickAdjustWeight(
            currentKg = set.weightKg,
            previousKg = previousWeightFor(ex.exerciseName, setPosition, previous, current),
            targetKg = null, steps = steps,
        )
        update(exercisePosition, setPosition, set.reps, newWeight)
    }

    /** Stepper reps (lotto 608): +/- 1 rep sulla serie, kg invariati. */
    fun quickReps(exercisePosition: Int, setPosition: Int, steps: Int) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        val newReps = quickAdjustReps(set.reps, steps) ?: return
        update(exercisePosition, setPosition, newReps, set.weightKg)
    }

    fun toggle(exercisePosition: Int, setPosition: Int) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            var updated = toggleSet(current, exercisePosition, setPosition)
            if (updated != current) {
                val toggled = updated.exercises.firstOrNull { it.position == exercisePosition }
                    ?.sets?.firstOrNull { it.position == setPosition }
                if (toggled?.completed == true) {
                    // Serie completata: la successiva eredita kg/reps e
                    // parte il conto alla rovescia della pausa.
                    updated = fillNextFromCompleted(updated, exercisePosition, setPosition, previous)
                    val rest = updated.exercises.firstOrNull { it.position == exercisePosition }?.restSeconds
                    _restEndsAtMs.value = rest?.let { System.currentTimeMillis() + it * 1000L }
                } else {
                    _restEndsAtMs.value = null
                }
                repository.saveSession(updated)
                publish(updated)
            }
        }
    }

    /** Pausa: aggiunge 30 secondi al conto alla rovescia attivo. */
    fun addRest30() {
        val ends = _restEndsAtMs.value ?: return
        _restEndsAtMs.value = ends + GymSessionLogic.REST_ADD_SECONDS * 1000L
    }

    /** Pausa: salta il resto del conto alla rovescia. */
    fun skipRest() {
        _restEndsAtMs.value = null
    }

    fun update(exercisePosition: Int, setPosition: Int, reps: Int?, weightKg: Double?) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = updateSet(current, exercisePosition, setPosition, reps, weightKg)
            if (updated != current) { repository.saveSession(updated); publish(updated) }
        }
    }

    /** Peso DIRETTO numerico su una serie (lotto 540): reps invariati. */
    fun setWeight(exercisePosition: Int, setPosition: Int, weightKg: Double) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        update(exercisePosition, setPosition, set.reps, weightKg)
    }

    /** Reps DIRETTE numeriche su una serie (lotto 608): kg invariati. */
    fun setReps(exercisePosition: Int, setPosition: Int, reps: Int) {
        val current = _state.value?.session ?: return
        val ex = current.exercises.firstOrNull { it.position == exercisePosition } ?: return
        val set = ex.sets.firstOrNull { it.position == setPosition } ?: return
        update(exercisePosition, setPosition, reps, set.weightKg)
    }

    /**
     * Lotto 822 (E75): CANCELLA un esercizio dalla seduta in corso
     * (removeExercise pura; seduta chiusa = invariata). saveSession
     * riscrive esercizi/serie della seduta: la rimozione persiste.
     */
    fun removeExercise(exercisePosition: Int) {
        val current = _state.value?.session ?: return
        viewModelScope.launch {
            val updated = removeExercise(current, exercisePosition)
            if (updated != current) { repository.saveSession(updated); publish(updated) }
        }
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
            val closed = closeSession(current, Instant.now().toString())
            // Lotto 845 (E78): alla chiusura il risultato presunte Pesi
            // viene calcolato e SALVATO sulla seduta (peso corrente).
            // Lotto 856 (E78): con i provider del monitoraggio impostati
            // la chiusura passa dall'orchestratore 855 (Pesi = stessa
            // via MET; seduta senza esercizi = Cardio dai tick FC);
            // senza provider il percorso 845 resta identico.
            val ticksProvider = monitorTicksProvider
            val profileProvider = cardioProfileProvider
            val updated = if (ticksProvider != null && profileProvider != null) {
                presunteAtClosureFromTicks(closed, ticksProvider(), bodyWeightKg, profileProvider())
            } else {
                presuntePesiAtClosure(closed, bodyWeightKg)
            }
            if (updated != current) { repository.saveSession(updated); publish(updated) }
        }
    }
}
