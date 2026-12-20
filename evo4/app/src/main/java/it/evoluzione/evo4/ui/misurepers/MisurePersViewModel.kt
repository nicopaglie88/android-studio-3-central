package it.evoluzione.evo4.ui.misurepers

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Misure personalizzate: definizioni e valori persistiti in
 * locale (SharedPreferences via i due store). Filtro e misura
 * selezionata per i valori = stato di sessione, non persistiti.
 *
 * ONESTA': i valori sono salvati SOLO su questo dispositivo e preparati
 * per il motore dati (payload giornaliero deterministico della logica
 * pura); la sincronizzazione col backend non e' ancora attiva per
 * queste misure ed e' dichiarata in UI (syncNote). Registrazione solo
 * via addMeasureValue: rifiuto dichiarato = nessun salvataggio e motivo
 * mostrato. Nessun valore simulato.
 */
class MisurePersViewModel(
    private val store: MisurePersStore,
    private val valuesStore: MisurePersValuesStore? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<MisurePersUiState?>(null)
    val state: StateFlow<MisurePersUiState?> = _state

    private var defs: List<CustomMeasureDef> = emptyList()
    private var values: List<CustomMeasureValue> = emptyList()
    private var filterCategory: MeasureCategory? = null
    private var filterQuery: String = ""
    private var activeOnly: Boolean = false
    private var selectedValueCode: String? = null

    private fun current(message: String? = null): MisurePersUiState {
        val s = buildMisurePersState(defs, filterCategory, filterQuery, activeOnly, values, selectedValueCode)
        selectedValueCode = s.selectedValueCode
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        defs = parseDefinitions(store.readRaw())
        values = valuesStore?.let { parseMeasureValues(it.readValuesRaw()) } ?: emptyList()
        _state.value = current()
    }

    fun setFilterCategory(category: MeasureCategory?) {
        filterCategory = category
        _state.value = current()
    }

    fun setFilterQuery(query: String) {
        filterQuery = query
        _state.value = current()
    }

    fun setActiveOnly(only: Boolean) {
        activeOnly = only
        _state.value = current()
    }

    fun setSelectedValueCode(code: String) {
        selectedValueCode = code
        _state.value = current()
    }

    /** Crea una definizione: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun addDefinition(def: CustomMeasureDef) {
        val result = addDefinition(defs, def)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        defs = result.defs
        _state.value = persistDefinitions(store, defs, filterCategory, filterQuery, activeOnly,
            "Misura «${result.defs.last().name}» creata e salvata su questo dispositivo",
            values, selectedValueCode)
    }

    /** Attiva/disattiva: la disattivazione conserva definizione e storico valori. */
    fun setActive(code: String, active: Boolean) {
        val result = setDefinitionActive(defs, code, active)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        defs = result.defs
        val name = defs.firstOrNull { it.code == code.trim().lowercase() }?.name ?: code
        _state.value = persistDefinitions(store, defs, filterCategory, filterQuery, activeOnly,
            if (active) "Misura «$name» riattivata" else "Misura «$name» disattivata: lo storico resta leggibile",
            values, selectedValueCode)
    }

    /**
     * Registra un valore per la misura [code] nel giorno [dayText]
     * (ISO o dd/MM/yyyy). clientId e istante sono generati qui (livello
     * app); la logica pura valida definizione attiva, giorno e valore:
     * rifiuto dichiarato = nessun salvataggio, motivo mostrato.
     */
    fun addValue(code: String, input: String, dayText: String) {
        val day = parseMeasureDay(dayText)
        if (day == null) {
            _state.value = current("Data non valida (usa AAAA-MM-GG o GG/MM/AAAA): valore non registrato")
            return
        }
        val now = System.currentTimeMillis()
        val clientId = "mpv-$now-${code.trim().lowercase()}"
        val result = addMeasureValue(values, defs, clientId, code, day, input, now)
        if (!result.added) {
            _state.value = current(result.reason ?: "Valore non registrato")
            return
        }
        values = result.values
        selectedValueCode = code.trim().lowercase()
        val vs = valuesStore
        _state.value = if (vs != null) {
            persistMeasureValues(vs, values, defs, filterCategory, filterQuery, activeOnly,
                selectedValueCode, "Valore salvato su questo dispositivo")
        } else {
            current("Valore registrato in questa sessione (archivio valori non collegato)")
        }
    }
}
