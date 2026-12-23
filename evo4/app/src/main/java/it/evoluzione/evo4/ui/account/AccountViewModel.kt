package it.evoluzione.evo4.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.remote.SupabaseSignInFailure
import it.evoluzione.evo4.data.remote.SupabaseSignInResult
import it.evoluzione.evo4.data.remote.deserializeAuthSession
import it.evoluzione.evo4.data.remote.serializeAuthSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Store grezzo della sessione salvata (SharedPreferences in MainActivity). */
interface SessionStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Store grezzo della SESSIONE AUTH reale (token inclusi: solo storage privato dell'app, mai log/stato). */
interface AuthSessionStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * ViewModel Account: stato locale da AccountLogic (host-verificata) +
 * dal passo 352 stato Auth reale da AccountAuthLogic: l'accesso parte
 * solo con trasporto iniettato e chiave cablata (signInFn di
 * MainActivity), altrimenti nessun accesso viene simulato.
 */
class AccountViewModel(
    private val store: SessionStore,
    private val authStore: AuthSessionStore? = null,
    private val apiKeyPresent: Boolean = false,
    private val signInFn: ((String, String, Long) -> SupabaseSignInResult)? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<AccountUiState?>(null)
    val state: StateFlow<AccountUiState?> = _state

    private val _authState = MutableStateFlow<AccountAuthUiState?>(null)
    val authState: StateFlow<AccountAuthUiState?> = _authState

    private var signingIn = false
    private var authMessage: String? = null

    fun load(nowEpochMs: Long = System.currentTimeMillis()) {
        // Passo 407: la testata Account riflette la SESSIONE AUTH REALE
        // valida (email), mai «nessuna sessione» sopra una sessione attiva.
        val authSession = deserializeAuthSession(authStore?.readRaw())
        val authEmail = if (authSession?.isValidAt(nowEpochMs) == true) authSession.email else null
        _state.value = buildAccountState(parseSession(store.readRaw() ?: ""), nowEpochMs, authEmail)
        refreshAuth(nowEpochMs)
    }

    private fun refreshAuth(nowEpochMs: Long) {
        if (authStore == null && signInFn == null) { _authState.value = null; return }
        val session = deserializeAuthSession(authStore?.readRaw())
        _authState.value = buildAccountAuthUiState(apiKeyPresent, session, nowEpochMs, signingIn, authMessage)
    }

    /**
     * Accesso reale via trasporto iniettato (MainActivity: client HTTP
     * Supabase Auth). La password vive solo in questa chiamata: mai
     * salvata, mai nello stato. Esito onesto: successo = sessione
     * persistita (token nello storage privato); fallimento = motivo
     * dichiarato dal server/logica, nessuna sessione toccata.
     */
    fun signIn(email: String, password: String) {
        val fn = signInFn ?: return
        validateSignInForm(email, password)?.let { authMessage = it; refreshAuth(System.currentTimeMillis()); return }
        signingIn = true; authMessage = null; refreshAuth(System.currentTimeMillis())
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { fn(email.trim(), password, System.currentTimeMillis()) }
            signingIn = false
            when (result) {
                is SupabaseSignInResult.Success -> {
                    authStore?.writeRaw(serializeAuthSession(result.session))
                    authMessage = "Accesso riuscito per ${result.session.email}: sessione salvata su questo dispositivo"
                }
                is SupabaseSignInResult.Failure -> {
                    authMessage = when (result.kind) {
                        SupabaseSignInFailure.INVALID_CREDENTIALS -> "Accesso rifiutato: ${result.detail}"
                        SupabaseSignInFailure.NOT_ATTEMPTED -> "Accesso non tentato: ${result.detail}"
                        else -> "Accesso non riuscito: ${result.detail}"
                    }
                }
            }
            load()
        }
    }

    /** Uscita: cancella la sessione Auth salvata (token inclusi) da questo dispositivo. */
    fun signOut(nowEpochMs: Long = System.currentTimeMillis()) {
        authStore?.writeRaw(serializeAuthSession(null))
        authMessage = "Sessione Auth cancellata da questo dispositivo"
        refreshAuth(nowEpochMs)
    }

    /** Cancella la sessione salvata su questo dispositivo (preferenza «resta collegato» off). */
    fun clearSavedSession(nowEpochMs: Long = System.currentTimeMillis()) {
        store.writeRaw(serializeSession(null, stayLoggedIn = false))
        load(nowEpochMs)
    }
}
