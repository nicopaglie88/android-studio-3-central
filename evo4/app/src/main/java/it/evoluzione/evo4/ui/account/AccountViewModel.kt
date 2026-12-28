package it.evoluzione.evo4.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.remote.NeonAuthSession
import it.evoluzione.evo4.data.remote.NeonSignInFailure
import it.evoluzione.evo4.data.remote.NeonSignInResult
import it.evoluzione.evo4.data.remote.deserializeAuthSession
import it.evoluzione.evo4.data.remote.serializeAuthSession
import it.evoluzione.evo4.data.remote.sessionNeedsRefresh
import it.evoluzione.evo4.data.remote.shouldClearSessionAfterRefreshFailure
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
    private val signInFn: ((String, String, Long) -> NeonSignInResult)? = null,
    private val refreshFn: ((NeonAuthSession, Long) -> NeonSignInResult)? = null,
    /**
     * Lotto 839 (E79): hook di rinnovo della delega «Collega chat
     * pasti» — invocato SOLO a login riuscito e DOPO la persistenza
     * della sessione, con la sessione appena salvata. Null = nessun
     * rinnovo automatico (resta il tasto manuale in Evoluzione).
     */
    private val onSignInSuccess: ((NeonAuthSession) -> Unit)? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<AccountUiState?>(null)
    val state: StateFlow<AccountUiState?> = _state

    private val _authState = MutableStateFlow<AccountAuthUiState?>(null)
    val authState: StateFlow<AccountAuthUiState?> = _authState

    private var signingIn = false
    private var authMessage: String? = null
    private var refreshing = false
    private var refreshAttemptedForExpiresAt: Long = Long.MIN_VALUE

    /**
     * Rinnovo automatico della sessione scaduta (passo 412, guasto
     * provato sul campo: sessione salvata scaduta dopo ~1 ora senza
     * rinnovo). Parte da load() e dall'avvio in MainActivity: se la
     * sessione salvata non e' piu' valida ma ha il refresh token, UN
     * tentativo di rinnovo per quella scadenza (mai un ciclo): esito
     * positivo = sessione aggiornata persistita; rifiuto del server
     * (refresh scaduto/revocato) = sessione cancellata e invito al
     * nuovo accesso dichiarato; errore di rete/server = sessione
     * conservata e fallimento dichiarato, ritentato al prossimo avvio.
     */
    fun ensureSessionFresh(nowEpochMs: Long = System.currentTimeMillis()) {
        val fn = refreshFn ?: return
        val session = deserializeAuthSession(authStore?.readRaw()) ?: return
        if (refreshing || !sessionNeedsRefresh(session, nowEpochMs)) return
        if (refreshAttemptedForExpiresAt == session.expiresAtEpochMs) return
        refreshAttemptedForExpiresAt = session.expiresAtEpochMs
        refreshing = true
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { fn(session, System.currentTimeMillis()) }
            refreshing = false
            when (result) {
                is NeonSignInResult.Success -> {
                    authStore?.writeRaw(serializeAuthSession(result.session))
                    // Lotto 801 (E66, T6-15): email una sola volta in
                    // testata (C.8/E57) — il messaggio di esito non la ripete.
                    authMessage = "Sessione rinnovata automaticamente"
                }
                is NeonSignInResult.Failure -> {
                    if (shouldClearSessionAfterRefreshFailure(result.kind)) {
                        authStore?.writeRaw(serializeAuthSession(null))
                        authMessage = "Sessione scaduta e rinnovo rifiutato dal server (${result.detail}): serve un nuovo accesso"
                    } else {
                        authMessage = "Rinnovo automatico non riuscito (${result.detail}): sessione conservata, nuovo tentativo al prossimo avvio"
                    }
                }
            }
            load()
        }
    }

    fun load(nowEpochMs: Long = System.currentTimeMillis()) {
        // Passo 407: la testata Account riflette la SESSIONE AUTH REALE
        // valida (email), mai «nessuna sessione» sopra una sessione attiva.
        val authSession = deserializeAuthSession(authStore?.readRaw())
        val authEmail = if (authSession?.isValidAt(nowEpochMs) == true) authSession.email else null
        _state.value = buildAccountState(parseSession(store.readRaw() ?: ""), nowEpochMs, authEmail)
        refreshAuth(nowEpochMs)
        ensureSessionFresh(nowEpochMs)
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
                is NeonSignInResult.Success -> {
                    authStore?.writeRaw(serializeAuthSession(result.session))
                    // Lotto 839 (E79): la delega chat pasti si rinnova
                    // a ogni login, con la sessione appena salvata.
                    runCatching { onSignInSuccess?.invoke(result.session) }
                    authMessage = "Accesso riuscito: sessione salvata su questo dispositivo"
                }
                is NeonSignInResult.Failure -> {
                    authMessage = when (result.kind) {
                        NeonSignInFailure.INVALID_CREDENTIALS -> "Accesso rifiutato: ${result.detail}"
                        NeonSignInFailure.NOT_ATTEMPTED -> "Accesso non tentato: ${result.detail}"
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
