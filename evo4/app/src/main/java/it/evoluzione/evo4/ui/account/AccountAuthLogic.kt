package it.evoluzione.evo4.ui.account

import it.evoluzione.evo4.data.remote.SupabaseAuthSession
import it.evoluzione.evo4.data.remote.authSessionStatusText

/**
 * Logica pura dello stato di ACCESSO nella schermata Account
 * (passo 352): separa lo stato storico locale (AccountLogic, sessione
 * salvata email+scadenza) dalla SESSIONE AUTH REALE del passo 351/352
 * (token utente Supabase). Solo fatti dichiarati:
 * - senza chiave per-progetto cablata, il form NON e' utilizzabile e
 *   lo stato lo dichiara (nessun accesso simulato);
 * - con chiave, il form e' utilizzabile ma la sessione e' «attiva»
 *   solo se esiste una sessione valida (token + scadenza con margine,
 *   via authSessionStatusText della logica pura Auth);
 * - l'esito dell'ultimo tentativo (in corso / fallimento col motivo
 *   del server) e' mostrato per quello che e', mai nascosto.
 */
data class AccountAuthUiState(
    val configured: Boolean,
    val canSignIn: Boolean,
    val hasValidSession: Boolean,
    val statusText: String,
    val signingIn: Boolean,
    val message: String?,
)

/** Pre-controllo del form: stesso rifiuto dichiarato della logica Auth, in parole per la schermata. */
fun validateSignInForm(email: String, password: String): String? = when {
    validateEmail(email) == null -> "Email non valida: controlla il formato prima di riprovare"
    !validateLoginPassword(password) -> "Password vuota: inserisci la password dell'account"
    else -> null
}

fun buildAccountAuthUiState(
    apiKeyPresent: Boolean,
    session: SupabaseAuthSession?,
    nowEpochMs: Long,
    signingIn: Boolean = false,
    message: String? = null,
): AccountAuthUiState {
    val valid = session?.isValidAt(nowEpochMs) == true
    val status = when {
        !apiKeyPresent ->
            "Accesso Supabase non utilizzabile: chiave per-progetto non cablata in questa build"
        signingIn -> "Accesso Supabase: tentativo in corso…"
        else -> authSessionStatusText(session, nowEpochMs)
    }
    return AccountAuthUiState(
        configured = apiKeyPresent,
        canSignIn = apiKeyPresent && !signingIn && !valid,
        hasValidSession = valid,
        statusText = status,
        signingIn = signingIn,
        message = message,
    )
}
