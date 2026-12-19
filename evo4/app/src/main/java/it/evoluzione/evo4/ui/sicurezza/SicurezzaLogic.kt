package it.evoluzione.evo4.ui.sicurezza

import java.security.MessageDigest

/**
 * Logica pura dell'area «Sicurezza / Blocco app» (checklist P0-36
 * impronta/PIN locale e blocco di apertura, P1-06 blocco distinto da
 * logout con cache conservata/cancellata solo su richiesta, P1-36
 * impostazioni Account e sicurezza).
 *
 * Regole oneste:
 * - il blocco e' OPT-IN: di fabbrica nessun blocco attivo;
 * - il PIN non viene MAI conservato in chiaro: si conserva solo
 *   l'hash SHA-256 di (salt + PIN); il salt e' generato dal chiamante
 *   (Android: SecureRandom) e passato qui, questa logica non usa
 *   casualita' propria;
 * - PIN valido: 4-6 cifre numeriche; rifiutati PIN banali (tutte le
 *   cifre uguali, sequenza completa crescente o decrescente);
 * - biometria: questa logica non la dichiara mai disponibile da sola —
 *   la disponibilita' e' un fatto del dispositivo passato dal chiamante;
 *   metodo BIOMETRIA senza disponibilita' reale = blocco non attivo,
 *   dichiarato, mai «attivo» finto;
 * - blocco NON e' logout (P1-06): bloccare conserva sessione e cache;
 *   la cancellazione della cache e' un'azione separata ed esplicita,
 *   mai effetto collaterale del blocco o dello sblocco;
 * - tentativi: dopo MAX_FAILED_ATTEMPTS errori scatta un'attesa
 *   (LOCKOUT_MS) durante la quale anche il PIN giusto viene rifiutato
 *   col motivo dichiarato; un successo azzera il contatore.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class LockMethod { NONE, PIN, BIOMETRIA }

fun lockMethodLabel(method: LockMethod): String = when (method) {
    LockMethod.NONE -> "Nessun blocco"
    LockMethod.PIN -> "PIN"
    LockMethod.BIOMETRIA -> "Impronta / biometria"
}

/** Timeout di blocco automatico al passaggio in background. */
enum class AutoLock(val millis: Long) {
    IMMEDIATO(0L),
    UN_MINUTO(60_000L),
    CINQUE_MINUTI(5 * 60_000L),
    QUINDICI_MINUTI(15 * 60_000L),
}

fun autoLockLabel(autoLock: AutoLock): String = when (autoLock) {
    AutoLock.IMMEDIATO -> "Subito"
    AutoLock.UN_MINUTO -> "Dopo 1 minuto"
    AutoLock.CINQUE_MINUTI -> "Dopo 5 minuti"
    AutoLock.QUINDICI_MINUTI -> "Dopo 15 minuti"
}

const val MAX_FAILED_ATTEMPTS: Int = 5
const val LOCKOUT_MS: Long = 60_000L

data class SicurezzaPrefs(
    val method: LockMethod = LockMethod.NONE,
    /** Hash esadecimale di (salt + PIN); null = nessun PIN impostato. Mai il PIN in chiaro. */
    val pinHashHex: String? = null,
    val pinSaltHex: String? = null,
    val autoLock: AutoLock = AutoLock.UN_MINUTO,
    val failedAttempts: Int = 0,
    /** Epoch ms fino a cui gli sblocchi sono sospesi; 0 = nessuna attesa. */
    val lockoutUntilMs: Long = 0L,
)

/** Ritorna il motivo di rifiuto, o null se il PIN e' accettabile. */
fun validateNewPin(pin: String): String? = when {
    pin.length !in 4..6 -> "Il PIN deve avere da 4 a 6 cifre"
    !pin.all { it.isDigit() } -> "Il PIN deve contenere solo cifre"
    pin.all { it == pin[0] } -> "PIN troppo semplice: tutte le cifre uguali"
    pin.zipWithNext().all { (a, b) -> b - a == 1 } -> "PIN troppo semplice: sequenza crescente"
    pin.zipWithNext().all { (a, b) -> a - b == 1 } -> "PIN troppo semplice: sequenza decrescente"
    else -> null
}

private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

/** Hash deterministico del PIN con salt: e' l'unica forma conservabile del PIN. */
fun hashPin(pin: String, saltHex: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
    return digest.digest("$saltHex:$pin".toByteArray(Charsets.UTF_8)).toHex()
}

/** Confronto in tempo costante dell'hash calcolato con quello conservato. */
fun pinMatches(pin: String, prefs: SicurezzaPrefs): Boolean {
    val stored = prefs.pinHashHex ?: return false
    val salt = prefs.pinSaltHex ?: return false
    val computed = hashPin(pin, salt)
    return MessageDigest.isEqual(
        computed.toByteArray(Charsets.UTF_8),
        stored.toByteArray(Charsets.UTF_8),
    )
}

/**
 * Imposta un nuovo PIN: ritorna le prefs aggiornate o, in [SetupPinResult.reason],
 * il motivo del rifiuto (validazione o riconferma diversa) senza modificare nulla.
 */
data class SetupPinResult(val prefs: SicurezzaPrefs, val reason: String?)

fun setupPin(prefs: SicurezzaPrefs, pin: String, confirm: String, saltHex: String): SetupPinResult {
    validateNewPin(pin)?.let { return SetupPinResult(prefs, it) }
    if (pin != confirm) return SetupPinResult(prefs, "La conferma non coincide con il PIN")
    if (saltHex.isBlank()) return SetupPinResult(prefs, "Salt mancante: PIN non impostato")
    return SetupPinResult(
        prefs.copy(
            method = LockMethod.PIN,
            pinHashHex = hashPin(pin, saltHex),
            pinSaltHex = saltHex,
            failedAttempts = 0,
            lockoutUntilMs = 0L,
        ),
        null,
    )
}

/** Il blocco e' davvero attivo solo se il metodo scelto e' utilizzabile. */
fun isLockActive(prefs: SicurezzaPrefs, biometricAvailable: Boolean): Boolean = when (prefs.method) {
    LockMethod.NONE -> false
    LockMethod.PIN -> prefs.pinHashHex != null && prefs.pinSaltHex != null
    LockMethod.BIOMETRIA -> biometricAvailable
}

data class SicurezzaUiState(
    val active: Boolean,
    val statusText: String,
    /** P1-06: il blocco non tocca sessione ne' cache — dichiarato in schermata. */
    val sessionNote: String,
    val prefs: SicurezzaPrefs = SicurezzaPrefs(),
    val biometricAvailable: Boolean = false,
    val savedMessage: String? = null,
)

fun buildSicurezzaState(prefs: SicurezzaPrefs, biometricAvailable: Boolean): SicurezzaUiState {
    val statusText = when {
        prefs.method == LockMethod.NONE ->
            "Blocco app non attivo: l'app si apre senza PIN ne' impronta"
        prefs.method == LockMethod.PIN && prefs.pinHashHex == null ->
            "Metodo PIN scelto ma nessun PIN impostato: blocco non attivo"
        prefs.method == LockMethod.BIOMETRIA && !biometricAvailable ->
            "Biometria non disponibile su questo dispositivo: blocco non attivo"
        else ->
            "Blocco attivo: ${lockMethodLabel(prefs.method)} · blocco automatico ${autoLockLabel(prefs.autoLock).lowercase()}"
    }
    return SicurezzaUiState(
        active = isLockActive(prefs, biometricAvailable),
        statusText = statusText,
        sessionNote = "Bloccare l'app non chiude la sessione e non cancella la cache: " +
            "i dati restano su questo dispositivo; la cache si cancella solo con l'azione dedicata.",
        prefs = prefs,
        biometricAvailable = biometricAvailable,
    )
}

// --- Persistenza locale preferenze (passo 53: schermata) ---

/** Archivio grezzo delle preferenze (in app: SharedPreferences; host: in memoria). */
interface SicurezzaStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Salvataggio: le prefs sono gia' state validate dalle funzioni di
 * setup/disattivazione; qui si persiste la sola serializzazione
 * (mai PIN in chiaro) e si ritorna lo stato da mostrare.
 */
fun saveSicurezzaPrefs(
    store: SicurezzaStore,
    prefs: SicurezzaPrefs,
    biometricAvailable: Boolean,
    message: String = "Preferenze sicurezza salvate su questo dispositivo",
): SicurezzaUiState {
    store.writeRaw(serializePrefs(prefs))
    return buildSicurezzaState(prefs, biometricAvailable).copy(savedMessage = message)
}

/** Serve il blocco all'apertura/rientro, dati ultimo background e istante attuale. */
fun shouldLock(prefs: SicurezzaPrefs, biometricAvailable: Boolean, backgroundSinceMs: Long?, nowMs: Long): Boolean {
    if (!isLockActive(prefs, biometricAvailable)) return false
    val since = backgroundSinceMs ?: return true // mai andata in background in questa sessione: apertura = bloccata
    if (nowMs < since) return true // orologio incoerente: per prudenza blocca
    return nowMs - since >= prefs.autoLock.millis
}

data class UnlockResult(
    val unlocked: Boolean,
    val reason: String,
    val prefs: SicurezzaPrefs,
)

/**
 * Tentativo di sblocco. [pin] usato solo col metodo PIN, [biometricSuccess]
 * solo col metodo BIOMETRIA (esito reale del prompt di sistema, passato dal
 * chiamante: mai dichiarato riuscito da questa logica).
 */
fun attemptUnlock(
    prefs: SicurezzaPrefs,
    biometricAvailable: Boolean,
    nowMs: Long,
    pin: String? = null,
    biometricSuccess: Boolean = false,
): UnlockResult {
    if (!isLockActive(prefs, biometricAvailable)) {
        return UnlockResult(true, "Nessun blocco attivo", prefs)
    }
    if (nowMs < prefs.lockoutUntilMs) {
        val seconds = (prefs.lockoutUntilMs - nowMs + 999) / 1000
        return UnlockResult(false, "Troppi tentativi: riprova tra $seconds secondi", prefs)
    }
    val ok = when (prefs.method) {
        LockMethod.PIN -> pin != null && pinMatches(pin, prefs)
        LockMethod.BIOMETRIA -> biometricSuccess
        LockMethod.NONE -> true
    }
    return if (ok) {
        UnlockResult(true, "Sbloccato", prefs.copy(failedAttempts = 0, lockoutUntilMs = 0L))
    } else {
        val attempts = prefs.failedAttempts + 1
        if (attempts >= MAX_FAILED_ATTEMPTS) {
            UnlockResult(
                false,
                "Tentativo $attempts di $MAX_FAILED_ATTEMPTS: blocco tentativi per ${LOCKOUT_MS / 1000} secondi",
                prefs.copy(failedAttempts = 0, lockoutUntilMs = nowMs + LOCKOUT_MS),
            )
        } else {
            UnlockResult(
                false,
                "Credenziale non riconosciuta (tentativo $attempts di $MAX_FAILED_ATTEMPTS)",
                prefs.copy(failedAttempts = attempts),
            )
        }
    }
}

/** Disattiva il blocco: richiede il PIN corretto se il metodo e' PIN. */
fun disableLock(prefs: SicurezzaPrefs, pin: String? = null, biometricSuccess: Boolean = false): SetupPinResult {
    val allowed = when (prefs.method) {
        LockMethod.NONE -> true
        LockMethod.PIN -> pin != null && pinMatches(pin, prefs)
        LockMethod.BIOMETRIA -> biometricSuccess
    }
    if (!allowed) return SetupPinResult(prefs, "Credenziale non riconosciuta: blocco non modificato")
    return SetupPinResult(
        prefs.copy(method = LockMethod.NONE, pinHashHex = null, pinSaltHex = null, failedAttempts = 0, lockoutUntilMs = 0L),
        null,
    )
}

/**
 * Serializzazione tollerante delle sole preferenze non di default
 * (metodo, hash+salt, timeout). I contatori tentativi/attesa NON si
 * serializzano: sono stato di sessione, un riavvio non deve prolungare
 * ne' azzerare in silenzio un'attesa gia' dichiarata all'utente — al
 * riavvio il contatore riparte da zero, comportamento dichiarato qui.
 */
fun serializePrefs(prefs: SicurezzaPrefs): String {
    val parts = mutableListOf<String>()
    if (prefs.method != LockMethod.NONE) parts += "method=${prefs.method.name}"
    if (prefs.pinHashHex != null && prefs.pinSaltHex != null) {
        parts += "hash=${prefs.pinHashHex}"
        parts += "salt=${prefs.pinSaltHex}"
    }
    if (prefs.autoLock != AutoLock.UN_MINUTO) parts += "auto=${prefs.autoLock.name}"
    return parts.joinToString(";")
}

fun parsePrefs(raw: String?): SicurezzaPrefs {
    if (raw.isNullOrBlank()) return SicurezzaPrefs()
    var method = LockMethod.NONE
    var hash: String? = null
    var salt: String? = null
    var auto = AutoLock.UN_MINUTO
    for (part in raw.split(";")) {
        val kv = part.split("=", limit = 2)
        if (kv.size != 2) continue
        when (kv[0]) {
            "method" -> method = runCatching { LockMethod.valueOf(kv[1]) }.getOrDefault(LockMethod.NONE)
            "hash" -> hash = kv[1].takeIf { it.matches(Regex("[0-9a-f]{64}")) }
            "salt" -> salt = kv[1].takeIf { it.isNotBlank() }
            "auto" -> auto = runCatching { AutoLock.valueOf(kv[1]) }.getOrDefault(AutoLock.UN_MINUTO)
        }
    }
    // PIN dichiarato senza hash/salt completi = metodo non utilizzabile, mai attivo a meta'.
    if (method == LockMethod.PIN && (hash == null || salt == null)) method = LockMethod.NONE
    return SicurezzaPrefs(method = method, pinHashHex = hash, pinSaltHex = salt, autoLock = auto)
}
