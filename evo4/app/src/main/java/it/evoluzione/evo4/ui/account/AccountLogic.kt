package it.evoluzione.evo4.ui.account

/**
 * Logica pura della sezione «Account» (checklist EVO 3.0, area Account/Auth:
 * P0-35 sessione persistente, P1-01 passkey, P1-02 codici di recupero,
 * P1-03 reset password, P1-04 cambio password con riconferma, P1-05 sessioni/
 * dispositivi). Nessuna rete e nessun token in questo file.
 *
 * Stato aggiornato ai fatti (passo 407, pulizia da verifica remota):
 * l'accesso con email e password E' collegato e provato sul campo
 * (passi 351-353; login riuscito e salvato sul dispositivo di Nicola
 * il 2026-12-23). Le vecchie card che dicevano «chiave non configurata»
 * erano false e contraddicevano la sessione attiva: il catalogo ora
 * dichiara l'accesso email come disponibile e raggruppa TUTTE le altre
 * opzioni (passkey, codici di recupero, reset, cambio password,
 * sessioni/dispositivi) in UNA sola voce contenitore «Altre opzioni di
 * accesso», dichiarate non ancora disponibili — nessuna voce persa.
 * Lo stato in testata riflette la SESSIONE AUTH REALE quando il
 * ViewModel la passa ([authEmail]): mai piu' «nessuna sessione» sopra
 * una sessione attiva. Le validazioni locali restano un pre-controllo
 * dichiarato: l'autorita' finale su credenziali e sessioni e' il server.
 */
enum class AuthConnection { NOT_CONNECTED, CONNECTED }

data class AccountCapability(
    val label: String,
    /** true solo se la funzione e' realmente eseguibile in app. */
    val available: Boolean,
    val statusText: String,
    /** Voci raggruppate in questa voce contenitore (vuoto = voce singola). */
    val groupedLabels: List<String> = emptyList(),
)

/** Etichetta della voce contenitore con le opzioni di accesso non ancora disponibili. */
const val ACCOUNT_GROUP_LABEL = "Altre opzioni di accesso"

/** Le opzioni di accesso non ancora disponibili, raggruppate (nessuna eliminata). */
val AccountGroupedOptions: List<String> = listOf(
    "Passkey Android",
    "Codici di recupero monouso",
    "Reset password via email",
    "Cambio password con riconferma",
    "Sessioni e dispositivi (revoca)",
)

/** Catalogo Account/Auth dopo la pulizia del passo 407: accesso email in primo piano, resto raggruppato. */
val AccountCatalog: List<AccountCapability> = listOf(
    AccountCapability(
        "Accesso con email e password", true,
        "Attivo: accedi con email e password del tuo account (form qui sopra)",
    ),
    AccountCapability(
        ACCOUNT_GROUP_LABEL, false,
        "Non ancora disponibili in app: passkey, codici di recupero, reset e cambio password, gestione sessioni",
        groupedLabels = AccountGroupedOptions,
    ),
)

/** Validazione locale email: trim, una sola @, parti non vuote, dominio con punto, nessuno spazio. */
fun validateEmail(raw: String): String? {
    val email = raw.trim()
    if (email.isEmpty() || email.any { it.isWhitespace() }) return null
    val parts = email.split("@")
    if (parts.size != 2 || parts[0].isEmpty() || parts[1].isEmpty()) return null
    if (!parts[1].contains(".") || parts[1].startsWith(".") || parts[1].endsWith(".")) return null
    return email
}

/** Login: la password non deve essere vuota (nessuna regola di forza: e' quella gia' scelta). */
fun validateLoginPassword(raw: String): Boolean = raw.isNotEmpty()

/** Lunghezza minima locale per una NUOVA password (pre-controllo; il server resta l'autorita'). */
const val NEW_PASSWORD_MIN_LENGTH = 8

/**
 * Cambio password con riconferma (P1-04), pre-controllo locale:
 * nuova >= [NEW_PASSWORD_MIN_LENGTH] caratteri e identica alla riconferma.
 * Ritorna il motivo del rifiuto, o null se il pre-controllo passa.
 */
fun validatePasswordChange(newPassword: String, confirmPassword: String): String? = when {
    newPassword.length < NEW_PASSWORD_MIN_LENGTH ->
        "La nuova password deve avere almeno $NEW_PASSWORD_MIN_LENGTH caratteri"
    newPassword != confirmPassword -> "La riconferma non coincide con la nuova password"
    else -> null
}

/**
 * Sessione salvata in locale (P0-35): solo email + scadenza, MAI la password.
 * La persistenza avviene solo se la preferenza «resta collegato» e' attiva.
 */
data class StoredSession(
    val email: String,
    val expiresAtEpochMs: Long,
) {
    fun isValidAt(nowEpochMs: Long): Boolean = expiresAtEpochMs > nowEpochMs
}

/** Serializzazione deterministica; preferenza off o dati non validi = nessuna sessione salvata. */
fun serializeSession(session: StoredSession?, stayLoggedIn: Boolean): String {
    if (!stayLoggedIn || session == null) return ""
    val email = validateEmail(session.email) ?: return ""
    if (session.expiresAtEpochMs <= 0) return ""
    return "email=$email\nexpires=${session.expiresAtEpochMs}"
}

/** Parse tollerante: contenuto assente/corrotto = nessuna sessione (mai una sessione inventata). */
fun parseSession(text: String): StoredSession? {
    if (text.isBlank()) return null
    var email: String? = null
    var expires: Long? = null
    for (line in text.lines()) {
        val idx = line.indexOf('=')
        if (idx <= 0) continue
        when (line.substring(0, idx).trim()) {
            "email" -> email = validateEmail(line.substring(idx + 1))
            "expires" -> expires = line.substring(idx + 1).trim().toLongOrNull()
        }
    }
    val e = email ?: return null
    val x = expires ?: return null
    if (x <= 0) return null
    return StoredSession(e, x)
}

data class AccountUiState(
    val connection: AuthConnection,
    val statusText: String,
    val sessionText: String,
    val capabilities: List<AccountCapability>,
)

/**
 * Stato Account: [session] e' la sessione locale salvata (email+scadenza,
 * o null), [authEmail] l'email della SESSIONE AUTH REALE valida passata
 * dal ViewModel (null = nessuna sessione reale valida). Passo 407: con
 * una sessione reale attiva, la testata la dichiara attiva — mai piu'
 * la contraddizione «nessuna sessione salvata» sopra la sessione attiva
 * vista sul dispositivo. Una sessione locale scaduta resta dichiarata
 * scaduta; senza sessione reale nessuna viene dichiarata «attiva».
 */
fun buildAccountState(session: StoredSession?, nowEpochMs: Long, authEmail: String? = null): AccountUiState {
    if (authEmail != null) {
        return AccountUiState(
            connection = AuthConnection.CONNECTED,
            statusText = "Accesso collegato",
            sessionText = "Sessione attiva per $authEmail",
            capabilities = AccountCatalog,
        )
    }
    val sessionText = when {
        session == null -> "Nessuna sessione attiva su questo dispositivo: accedi dal form qui sotto"
        session.isValidAt(nowEpochMs) ->
            "Sessione salvata per ${session.email}: accedi dal form per riattivarla"
        else -> "Sessione salvata per ${session.email} scaduta: serve un nuovo accesso"
    }
    return AccountUiState(
        connection = AuthConnection.NOT_CONNECTED,
        statusText = "Nessuna sessione attiva",
        sessionText = sessionText,
        capabilities = AccountCatalog,
    )
}
