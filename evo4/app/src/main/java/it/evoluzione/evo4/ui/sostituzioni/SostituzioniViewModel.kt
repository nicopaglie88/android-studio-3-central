package it.evoluzione.evo4.ui.sostituzioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Sostituzioni e storico 1RM/volume: prestazioni persistite
 * in locale (SostituzioniStore, in app SharedPreferences). Esercizio
 * selezionato = stato di sessione, non persistito.
 *
 * ONESTA': le prestazioni sono salvate SOLO su questo dispositivo e
 * dichiarate dall'utente in questa schermata (nessuna lettura
 * automatica dalle sedute Room in questo passo); i sostituti vengono
 * solo dal catalogo dichiarato in SostituzioniLogic. Aggiunta solo via
 * addPerformanceEntry: rifiuto dichiarato = nessun salvataggio e
 * motivo mostrato. Nessuna prestazione simulata.
 */
class SostituzioniViewModel(
    private val store: SostituzioniStore,
) : ViewModel() {

    private val _state = MutableStateFlow<SostituzioniUiState?>(null)
    val state: StateFlow<SostituzioniUiState?> = _state

    private var entries: List<PerformanceEntry> = emptyList()
    private var selectedExercise: String? = null

    private fun current(message: String? = null): SostituzioniUiState {
        val s = buildSostituzioniUiState(entries, selectedExercise)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        entries = parsePerformanceEntries(store.readRaw())
        _state.value = current()
    }

    /** Selezione esercizio: resta valida solo se nota a prestazioni o catalogo (logica pura). */
    fun selectExercise(name: String) {
        selectedExercise = name
        _state.value = current()
    }

    /** Aggiunge una prestazione: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun addEntry(entry: PerformanceEntry) {
        val result = addPerformanceEntry(entries, entry)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        entries = result.entries
        selectedExercise = entry.exerciseName.trim()
        _state.value = persistPerformanceEntries(store, entries,
            "Prestazione «${entry.exerciseName.trim()}» salvata su questo dispositivo", selectedExercise)
    }

    /** Rimuove una prestazione per posizione nell'elenco completo: rifiuto dichiarato = nessun salvataggio. */
    fun removeEntry(position: Int) {
        val result = removePerformanceEntry(entries, position)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        entries = result.entries
        _state.value = persistPerformanceEntries(store, entries,
            "Prestazione rimossa: elenco salvato su questo dispositivo", selectedExercise)
    }
}
