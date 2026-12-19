package it.evoluzione.evo4.ui.misurepers

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Misure personalizzate: definizioni persistite in locale
 * (MisurePersStore, in app SharedPreferences) come soli metadati.
 * Filtro (categoria/testo/solo attive) = stato di sessione, non persistito.
 *
 * ONESTA': i valori misurati non sono ancora collegati al motore dati
 * (daily_values/sync): qui si definiscono le misure, nessun valore viene
 * salvato o simulato. Creazione e attivazione/disattivazione passano
 * dalla logica pura con rifiuti dichiarati: un rifiuto non salva nulla
 * e il motivo viene mostrato.
 */
class MisurePersViewModel(
    private val store: MisurePersStore,
) : ViewModel() {

    private val _state = MutableStateFlow<MisurePersUiState?>(null)
    val state: StateFlow<MisurePersUiState?> = _state

    private var defs: List<CustomMeasureDef> = emptyList()
    private var filterCategory: MeasureCategory? = null
    private var filterQuery: String = ""
    private var activeOnly: Boolean = false

    fun load() {
        defs = parseDefinitions(store.readRaw())
        _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
    }

    fun setFilterCategory(category: MeasureCategory?) {
        filterCategory = category
        _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
    }

    fun setFilterQuery(query: String) {
        filterQuery = query
        _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
    }

    fun setActiveOnly(only: Boolean) {
        activeOnly = only
        _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
    }

    /** Crea una definizione: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun addDefinition(def: CustomMeasureDef) {
        val result = addDefinition(defs, def)
        if (result.reason != null) {
            _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
                .copy(savedMessage = result.reason)
            return
        }
        defs = result.defs
        _state.value = persistDefinitions(store, defs, filterCategory, filterQuery, activeOnly,
            "Misura «${result.defs.last().name}» creata e salvata su questo dispositivo")
    }

    /** Attiva/disattiva: la disattivazione conserva definizione e storico. */
    fun setActive(code: String, active: Boolean) {
        val result = setDefinitionActive(defs, code, active)
        if (result.reason != null) {
            _state.value = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly)
                .copy(savedMessage = result.reason)
            return
        }
        defs = result.defs
        val name = defs.firstOrNull { it.code == code.trim().lowercase() }?.name ?: code
        _state.value = persistDefinitions(store, defs, filterCategory, filterQuery, activeOnly,
            if (active) "Misura «$name» riattivata" else "Misura «$name» disattivata: lo storico resta leggibile")
    }
}
