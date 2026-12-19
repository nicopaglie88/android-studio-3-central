package it.evoluzione.evo4.ui.account

/**
 * Logica pura della sezione «Account» (checklist EVO 3.0, area Account/Auth:
 * P0-35 sessione persistente, P1-01 passkey, P1-02 codici di recupero,
 * P1-03 reset password, P1-04 cambio password con riconferma, P1-05 sessioni/
 * dispositivi). Nessuna rete e nessun token in questo file.
 *
 * Stato onesto: l'autenticazione Supabase NON e' ancora collegata — serve la
 * chiave per-progetto (stesso prerequisito della sync reale, setup da
 * decidere con Nicola). Finche' non e' collegata, nessun accesso viene
 * simulato: lo stato dichiara il non-collegamento e le sole operazioni
 * possibili sono le validazioni locali e la gestione della preferenza
 * «resta collegato». Le regole locali sono un pre-controllo dichiarato:
 * l'autorita' finale su credenziali e sessioni resta il server.
 */
enum class AuthConnection { NOT_CONNECTED }

data class AccountCapability(
    val label: String,
    /** true solo se la funzione e' realmente eseguibile in app. */
    val available: Boolean,
    val statusText: String,
)

private const val NOT_CONNECTED_REASON =
    "Richiede l'accesso collegato: chiave per-progetto Supabase non ancora configurata"

/** Catalogo Account/Auth: oggi nessuna voce e' eseguibile, e viene detto. */
val AccountCatalog: List<AccountCapability> = listOf(
    AccountCapability("Accesso con email e password", false, NOT_CONNECTED_REASON),
    AccountCapability("Passkey Android", false, NOT_CONNECTED_REASON),
    AccountCapability("Codici di recupero monouso", false, NOT_CONNECTED_REASON),
    AccountCapability("Reset password via email", false, NOT_CONNECTED_REASON),
    AccountCapability("Cambio password con riconferma", false, NOT_CONNECTED_REASON),
    AccountCapability("Sessioni e dispositivi (revoca)", false, NOT_CONNECTED_REASON),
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
 * Stato Account da soli fatti locali: [session] e' la sessione salvata
 * (o null) e [nowEpochMs] l'istante corrente. Una sessione scaduta viene
 * dichiarata scaduta, mai trattata come accesso attivo; senza collegamento
 * server nessuna sessione viene dichiarata «attiva».
 */
fun buildAccountState(session: StoredSession?, nowEpochMs: Long): AccountUiState {
    val sessionText = when {
        session == null -> "Nessuna sessione salvata su questo dispositivo"
        session.isValidAt(nowEpochMs) ->
            "Sessione salvata per ${session.email}, non ancora verificata dal server (accesso non collegato)"
        else -> "Sessione salvata per ${session.email} scaduta: serve un nuovo accesso"
    }
    return AccountUiState(
        connection = AuthConnection.NOT_CONNECTED,
        statusText = "Accesso non ancora collegato: serve la chiave per-progetto Supabase (setup da decidere)",
        sessionText = sessionText,
        capabilities = AccountCatalog,
    )
}
