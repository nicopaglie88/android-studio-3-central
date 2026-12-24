package it.evoluzione.evo4.ui.prove

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Checklist di verifica remota (passo 476): le voci
 * dichiarate verificate a vista sono DICHIARATE in questa schermata
 * durante la sessione remota concordata e persistite in locale
 * (RemoteNoveltiesStore, in app SharedPreferences). La schermata da
 * sola non verifica nulla: senza dichiarazioni esplicite lo stato
 * resta 0 verificate, tutte NON provate.
 */
class RemoteNoveltiesViewModel(
    private val store: RemoteNoveltiesStore,
) : ViewModel() {

    private val _state = MutableStateFlow<RemoteNoveltiesState?>(null)
    val state: StateFlow<RemoteNoveltiesState?> = _state

    private var verified: List<String> = emptyList()

    fun load() {
        verified = parseRemoteNoveltiesVerified(store.readVerifiedRaw())
        _state.value = buildRemoteNoveltiesState(verified)
    }

    fun declareVerified(itemId: String) {
        if (itemId in verified) { load(); return }
        verified = verified + itemId
        _state.value = persistRemoteNoveltiesVerified(store, verified)
    }

    fun removeVerified(itemId: String) {
        verified = verified - itemId
        _state.value = persistRemoteNoveltiesVerified(store, verified)
    }
}
