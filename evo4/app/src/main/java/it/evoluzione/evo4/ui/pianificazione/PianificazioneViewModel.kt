package it.evoluzione.evo4.ui.pianificazione

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel Pianificazione settimanale: carichi persistiti in locale
 * (PianificazioneStore, in app SharedPreferences). Settimana corrente
 * e durata del ciclo = stato di sessione, non persistiti.
 *
 * ONESTA': i carichi sono salvati SOLO su questo dispositivo; le
 * giornate della settimana vengono dalle schede Room locali via
 * plannedDaysProvider (in app EvoRepository.plannedDays, passo 80):
 * senza schede la schermata dichiara il vuoto, mai giornate simulate.
 * Aggiunta solo via addExerciseLoad: rifiuto dichiarato = nessun
 * salvataggio e motivo mostrato. Nessun carico simulato.
 */
class PianificazioneViewModel(
    private val store: PianificazioneStore,
    private val plannedDaysProvider: suspend () -> List<PlannedDay> = { emptyList() },
) : ViewModel() {

    private val _state = MutableStateFlow<PianificazioneUiState?>(null)
    val state: StateFlow<PianificazioneUiState?> = _state

    private var loads: List<ExerciseLoad> = emptyList()
    private var plannedDays: List<PlannedDay> = emptyList()
    private var weekIndex: Int = 1
    private var cycleWeeks: Int = DEFAULT_CYCLE_WEEKS

    private fun current(message: String? = null): PianificazioneUiState {
        val s = buildPianificazioneUiState(loads, weekIndex, cycleWeeks, plannedDays)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        loads = parseExerciseLoads(store.readRaw())
        viewModelScope.launch {
            plannedDays = plannedDaysProvider()
            _state.value = current()
        }
    }

    /** Settimana < 1 rifiutata dichiarata: resta quella corrente. */
    fun setWeekIndex(week: Int) {
        if (week < 1) {
            _state.value = current("Settimana non valida: resta la settimana $weekIndex")
            return
        }
        weekIndex = week
        _state.value = current()
    }

    /** Ciclo fuori 2..8 rifiutato dichiarato: resta quello corrente. */
    fun setCycleWeeks(weeks: Int) {
        if (!isValidCycle(weeks)) {
            _state.value = current("Ciclo non valido (2-8 settimane): resta il ciclo di $cycleWeeks settimane")
            return
        }
        cycleWeeks = weeks
        _state.value = current()
    }

    /** Aggiunge un carico: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun addLoad(load: ExerciseLoad) {
        val result = addExerciseLoad(loads, load)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        loads = result.loads
        _state.value = persistExerciseLoads(store, loads, weekIndex, cycleWeeks,
            "Carico «${result.loads.last().exerciseName}» salvato su questo dispositivo", plannedDays)
    }

    /** Rimuove un carico: posizione non valida = rifiuto dichiarato, nessun salvataggio. */
    fun removeLoad(position: Int) {
        val result = removeExerciseLoad(loads, position)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        loads = result.loads
        _state.value = persistExerciseLoads(store, loads, weekIndex, cycleWeeks,
            "Carico rimosso: elenco salvato su questo dispositivo", plannedDays)
    }
}
