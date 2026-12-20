package it.evoluzione.evo4.ui.impostazioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Gruppi Impostazioni (checklist P1-35): gli stati per voce
 * e la ricerca sono DICHIARATI in questa schermata e persistiti in
 * locale (SettingsGroupsStore, in app SharedPreferences). Le
 * impostazioni reali delle singole voci NON sono applicate da questa
 * vista: nessun effetto reale viene presunto. Rifiuto = nessun
 * salvataggio e motivo mostrato.
 */
class SettingsGroupsViewModel(
    private val store: SettingsGroupsStore,
) : ViewModel() {

    private val _state = MutableStateFlow<SettingsGroupsUiState?>(null)
    val state: StateFlow<SettingsGroupsUiState?> = _state

    private var query: String = ""
    private var declared: List<Pair<String, SettingsEntryState>> = emptyList()

    private fun current(message: String? = null): SettingsGroupsUiState {
        val s = buildSettingsGroupsUiState(query, declared)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistSettingsGroupsData(store, query, declared, message)
    }

    fun load() {
        query = parseSavedQuery(store.readQueryRaw())
        declared = parseEntryStates(store.readStatesRaw())
        _state.value = current()
    }

    fun setQuery(text: String) {
        query = text
        persist("Ricerca dichiarata: «${text.trim()}» (vuota = struttura intera)")
    }

    fun clearQuery() {
        query = ""
        persist("Ricerca rimossa: mostrata la struttura intera")
    }

    fun setEntryState(key: String, entryState: SettingsEntryState) {
        val r = setEntryState(declared, key, entryState)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declared = r.declared
        persist("Stato dichiarato per «${key.trim()}»: ${entryState.label.lowercase()} (dichiarato, non applicato)")
    }

    fun removeEntryState(key: String) {
        val r = removeEntryState(declared, key)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declared = r.declared
        persist("Stato rimosso per «${key.trim()}»: voce di nuovo NON dichiarata, mai presunta")
    }
}
