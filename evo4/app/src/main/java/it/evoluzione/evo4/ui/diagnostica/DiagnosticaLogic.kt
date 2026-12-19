package it.evoluzione.evo4.ui.diagnostica

/**
 * Logica pura dell'area «Diagnostica» (checklist P1-33 diagnostica locale
 * con anteprima e copia controllata, P1-34 crash reporting opt-in con
 * filtro e nessun invio automatico, P0-47 privacy: nessun dato di salute
 * in log o notifiche).
 *
 * Regole oneste:
 * - l'anteprima contiene SOLO fatti tecnici passati dal chiamante
 *   (versione app/build, versione Android, conteggi locali, stati di
 *   sync/fonti come testi gia' formattati): nessun valore di salute
 *   (peso, kcal, passi, sonno, HRV, SpO2...) entra in questa logica,
 *   per costruzione dell'API — non esiste un campo per passarli;
 * - i testi liberi (es. ultimo errore) passano SEMPRE da
 *   [redactSensitive]: email, token/segreti e sequenze numeriche lunghe
 *   vengono rimossi prima di entrare in anteprima, copia o registro;
 * - la copia e' controllata (P1-33): il testo copiabile e' ESATTAMENTE
 *   l'anteprima mostrata ([buildCopyText] sulle stesse righe), cosi'
 *   l'utente vede prima tutto cio' che verrebbe copiato; nessuna copia
 *   silenziosa e nessun altro contenuto allegato;
 * - il crash reporting e' OPT-IN, default spento (P1-34): con reporting
 *   spento gli eventi NON vengono registrati (rifiuto dichiarato);
 *   con reporting acceso gli eventi sono solo locali, filtrati da
 *   [redactSensitive], deduplicati per id (replay = nessun duplicato)
 *   e NON vengono MAI inviati automaticamente: l'unico canale di uscita
 *   e' la copia manuale dell'anteprima da parte dell'utente;
 * - lo stato non dichiara mai «inviato»: non esiste un invio in questa
 *   logica; dichiara solo registrato/non registrato e il motivo.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Fatti tecnici per l'anteprima: solo cio' che il chiamante dichiara. */
data class DiagnosticFacts(
    val appVersionName: String,
    val versionCode: Long,
    val androidRelease: String,
    val sdkInt: Int,
    val localDays: Int = 0,
    val localPlans: Int = 0,
    /** Stato sync come testo gia' formattato dal chiamante; null = mai eseguita. */
    val syncStatusText: String? = null,
    /** Stati delle fonti come testi gia' formattati; vuota = nessuna fonte dichiarata. */
    val sourceStatusTexts: List<String> = emptyList(),
    /** Ultimo errore tecnico (testo libero): viene SEMPRE redatto. */
    val lastErrorText: String? = null,
)

private val EMAIL_REGEX = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
private val TOKEN_REGEX = Regex("[A-Za-z0-9_\\-]{24,}")
private val LONG_NUMBER_REGEX = Regex("\\d{6,}")

/**
 * Redazione dei testi liberi (P0-47): rimuove email, token/segreti
 * (sequenze alfanumeriche di 24+ caratteri) e sequenze numeriche di 6+
 * cifre (possibili identificativi/valori), sostituendoli con un segnaposto
 * dichiarato. Il testo senza elementi sensibili resta invariato.
 */
fun redactSensitive(text: String?): String {
    if (text.isNullOrBlank()) return ""
    var out = EMAIL_REGEX.replace(text.trim(), "[email rimossa]")
    out = TOKEN_REGEX.replace(out, "[segreto rimosso]")
    out = LONG_NUMBER_REGEX.replace(out, "[numero rimosso]")
    return out
}

/** Righe dell'anteprima diagnostica: deterministiche, dai soli fatti tecnici. */
fun previewLines(facts: DiagnosticFacts, crashEnabled: Boolean, crashEventCount: Int): List<String> {
    val lines = mutableListOf<String>()
    lines += "App: EVO 4.0 ${facts.appVersionName.trim().ifBlank { "versione sconosciuta" }} (build ${facts.versionCode})"
    lines += "Android: ${facts.androidRelease.trim().ifBlank { "?" }} (API ${facts.sdkInt})"
    lines += "Dati locali: ${facts.localDays.coerceAtLeast(0)} giorni · ${facts.localPlans.coerceAtLeast(0)} schede"
    lines += "Sync: ${facts.syncStatusText?.trim()?.takeIf { it.isNotEmpty() } ?: "mai eseguita su questo dispositivo"}"
    if (facts.sourceStatusTexts.isEmpty()) {
        lines += "Fonti: nessuna fonte dichiarata"
    } else {
        facts.sourceStatusTexts.forEach { lines += "Fonte: ${redactSensitive(it)}" }
    }
    val error = redactSensitive(facts.lastErrorText)
    lines += if (error.isEmpty()) "Ultimo errore: nessuno registrato" else "Ultimo errore: $error"
    lines += "Segnalazioni errori: ${if (crashEnabled) "attive su questo dispositivo" else "non attive"} · eventi locali: ${crashEventCount.coerceAtLeast(0)}"
    lines += "Privacy: questa anteprima non contiene valori di salute, email o segreti; " +
        "i testi liberi sono filtrati prima della copia"
    lines += "Invio: nessun invio automatico; la copia avviene solo se la fai tu da questa schermata"
    return lines
}

/**
 * Testo di copia controllata (P1-33): e' l'unione delle stesse righe
 * mostrate in anteprima — cio' che vedi e' esattamente cio' che copi.
 */
fun buildCopyText(lines: List<String>): String = lines.joinToString("\n")

// --- Crash reporting opt-in (P1-34) ---

data class CrashPrefs(val enabled: Boolean = false)

data class CrashEvent(
    val id: String,
    val atMs: Long,
    /** Tipo tecnico dell'errore (es. nome eccezione), redatto. */
    val type: String,
    /** Messaggio tecnico, SEMPRE redatto prima della registrazione. */
    val message: String,
)

data class CrashRecordResult(val events: List<CrashEvent>, val reason: String?)

/**
 * Registra un evento SOLO con reporting opt-in attivo: spento = rifiuto
 * dichiarato e nessun evento conservato. Id vuoto/istante non valido =
 * rifiuto dichiarato. Replay dello stesso id = nessun duplicato,
 * dichiarato. Tipo e messaggio sono redatti prima della registrazione.
 */
fun recordCrashEvent(events: List<CrashEvent>, prefs: CrashPrefs, id: String, atMs: Long, type: String, message: String): CrashRecordResult {
    if (!prefs.enabled) return CrashRecordResult(events, "Segnalazioni non attive: evento non registrato")
    if (id.isBlank()) return CrashRecordResult(events, "Identificativo evento mancante: evento non registrato")
    if (atMs <= 0L) return CrashRecordResult(events, "Istante evento non valido: evento non registrato")
    if (events.any { it.id == id.trim() }) return CrashRecordResult(events, "Evento gia' registrato: nessun duplicato")
    val event = CrashEvent(id.trim(), atMs, redactSensitive(type).ifBlank { "Errore" }, redactSensitive(message))
    return CrashRecordResult(events + event, null)
}

/** Svuota il registro locale: ritorna lista vuota; nessun invio avviene. */
fun clearCrashEvents(): List<CrashEvent> = emptyList()

// --- Stato schermata ---

data class DiagnosticaUiState(
    val statusText: String,
    val preview: List<String>,
    val copyText: String,
    val crashEnabled: Boolean,
    val crashEventCount: Int,
    val noteText: String,
    val prefs: CrashPrefs = CrashPrefs(),
    val events: List<CrashEvent> = emptyList(),
    val savedMessage: String? = null,
)

fun buildDiagnosticaState(facts: DiagnosticFacts, prefs: CrashPrefs, events: List<CrashEvent>): DiagnosticaUiState {
    val preview = previewLines(facts, prefs.enabled, events.size)
    val statusText = if (prefs.enabled) {
        "Segnalazioni errori attive: gli eventi restano su questo dispositivo, nessun invio automatico"
    } else {
        "Segnalazioni errori non attive: nessun evento viene registrato su questo dispositivo"
    }
    return DiagnosticaUiState(
        statusText = statusText,
        preview = preview,
        copyText = buildCopyText(preview),
        crashEnabled = prefs.enabled,
        crashEventCount = events.size,
        noteText = "La diagnostica serve a descrivere un problema tecnico: mostra solo versione, " +
            "stati e conteggi. Non contiene valori di salute e non viene mai inviata da sola.",
        prefs = prefs,
        events = events,
    )
}

// --- Persistenza locale preferenze (passo 61: schermata) ---

/** Archivio grezzo delle preferenze (in app: SharedPreferences; host: in memoria). */
interface DiagnosticaStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Salvataggio: persiste SOLO la serializzazione del flag opt-in (gli
 * eventi restano in memoria di sessione, mai scritti) e ritorna lo
 * stato da mostrare col messaggio dichiarato.
 */
fun saveCrashPrefs(
    store: DiagnosticaStore,
    prefs: CrashPrefs,
    facts: DiagnosticFacts,
    events: List<CrashEvent>,
    message: String = "Preferenza segnalazioni salvata su questo dispositivo",
): DiagnosticaUiState {
    store.writeRaw(serializeCrashPrefs(prefs))
    return buildDiagnosticaState(facts, prefs, events).copy(savedMessage = message)
}

// --- Persistenza locale delle preferenze ---

/** Serializzazione deterministica: solo il flag opt-in, nessun evento. */
fun serializeCrashPrefs(prefs: CrashPrefs): String =
    if (prefs.enabled) "crashEnabled=1" else ""

/** Parse tollerante: qualsiasi contenuto diverso dal flag noto = default spento, mai attivo a meta'. */
fun parseCrashPrefs(raw: String?): CrashPrefs {
    if (raw.isNullOrBlank()) return CrashPrefs()
    return CrashPrefs(enabled = raw.split(";").any { it.trim() == "crashEnabled=1" })
}
