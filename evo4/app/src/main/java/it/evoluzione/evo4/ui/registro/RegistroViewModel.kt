package it.evoluzione.evo4.ui.registro

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Registro modifiche: voci persistite in locale (RegistroStore,
 * in app SharedPreferences) come soli metadati + summary gia' redatto.
 * Il filtro (entita'/testo) e' stato di sessione, non persistito.
 *
 * ONESTA': nessun produttore di voci e' ancora collegato — le altre
 * sezioni non registrano ancora le modifiche in automatico, quindi il
 * registro reale oggi e' quello persistito (di norma vuoto) e la
 * schermata lo dichiara. Nessuna voce viene inventata o simulata.
 */
class RegistroViewModel(
    private val store: RegistroStore,
) : ViewModel() {

    private val _state = MutableStateFlow<RegistroUiState?>(null)
    val state: StateFlow<RegistroUiState?> = _state

    private var entries: List<ChangeEntry> = emptyList()
    private var filterEntity: ChangeEntity? = null
    private var filterQuery: String = ""

    fun load() {
        entries = parseEntries(store.readRaw())
        _state.value = buildRegistroState(entries, filterEntity, filterQuery)
    }

    fun setFilterEntity(entity: ChangeEntity?) {
        filterEntity = entity
        _state.value = buildRegistroState(entries, filterEntity, filterQuery)
    }

    fun setFilterQuery(query: String) {
        filterQuery = query
        _state.value = buildRegistroState(entries, filterEntity, filterQuery)
    }

    /**
     * Registra una modifica reale tramite la logica append-only e la
     * persiste: rifiuti dichiarati dalla logica = nessun salvataggio e
     * motivo mostrato, mai una voce inventata.
     */
    fun record(entry: ChangeEntry) {
        val result = recordChange(entries, entry)
        if (result.reason != null) {
            _state.value = buildRegistroState(entries, filterEntity, filterQuery)
                .copy(savedMessage = result.reason)
            return
        }
        entries = result.entries
        _state.value = persistEntries(store, entries, filterEntity, filterQuery,
            "Modifica registrata nel registro su questo dispositivo")
    }
}
