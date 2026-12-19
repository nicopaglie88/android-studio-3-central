package it.evoluzione.evo4.ui.account

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Store grezzo della sessione salvata (SharedPreferences in MainActivity). */
interface SessionStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * ViewModel Account: lo stato nasce solo da fatti locali — la sessione
 * salvata (email + scadenza, mai password) letta via [SessionStore] e
 * interpretata da AccountLogic (host-verificata). Nessuna chiamata di
 * rete e nessun accesso simulato: finche' la chiave per-progetto non e'
 * configurata lo stato resta NOT_CONNECTED.
 */
class AccountViewModel(private val store: SessionStore) : ViewModel() {

    private val _state = MutableStateFlow<AccountUiState?>(null)
    val state: StateFlow<AccountUiState?> = _state

    fun load(nowEpochMs: Long = System.currentTimeMillis()) {
        _state.value = buildAccountState(parseSession(store.readRaw() ?: ""), nowEpochMs)
    }

    /** Cancella la sessione salvata su questo dispositivo (preferenza «resta collegato» off). */
    fun clearSavedSession(nowEpochMs: Long = System.currentTimeMillis()) {
        store.writeRaw(serializeSession(null, stayLoggedIn = false))
        load(nowEpochMs)
    }
}
