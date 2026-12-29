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

/**
 * Lotto 801 (E66, T6-13): testo sync per l'anteprima dal WATERMARK reale
 * applicato su questo dispositivo. Watermark a zero = nessuna sync mai
 * applicata: null (la logica dichiara «mai eseguita», onesto). Con sync
 * applicata dichiara solo la data del watermark: l'id change_log non e'
 * un fatto per l'utente e non viene esposto.
 */
fun diagnosticSyncStatusText(watermarkLastId: Long, watermarkChangedAt: String?): String? =
    diagnosticSyncStatusText(0L, watermarkLastId, watermarkChangedAt)

/**
 * Lotto 927 (A8/T6-42): sede unica del testo sync in Diagnostica.
 * La marca VERA dell'ultimo aggiornamento e' l'istante dell'ultimo giro
 * completato su questo dispositivo ([lastSyncAppliedAtMillis],
 * persistito da EvoluzioneViewModel a giro chiuso): data e ora locali
 * Europe/Rome. La data del watermark change_log e' la data dell'ultima
 * MODIFICA ricevuta dal server, non del giro: senza marca locale (app
 * aggiornata da una versione precedente al lotto) il ripiego la dichiara
 * per quello che e', mai come «ultimo aggiornamento». Nessuna marca e
 * nessun watermark = nessuna sync applicata: null onesto.
 */
fun diagnosticSyncStatusText(
    lastSyncAppliedAtMillis: Long,
    watermarkLastId: Long,
    watermarkChangedAt: String?,
): String? {
    if (lastSyncAppliedAtMillis > 0L) {
        val whenText = java.time.LocalDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(lastSyncAppliedAtMillis),
            java.time.ZoneId.of("Europe/Rome"),
        ).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        return "eseguita su questo dispositivo (ultimo aggiornamento $whenText)"
    }
    if (watermarkLastId <= 0L) return null
    val date = watermarkChangedAt?.trim()?.take(10)?.takeIf { it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
    return if (date != null) "eseguita su questo dispositivo (ultima modifica ricevuta $date)"
    else "eseguita su questo dispositivo"
}

/** Lotto 927: serializzazione della marca locale dell'ultimo giro (millis; <= 0 = assente). */
fun serializeLastSyncAppliedAt(millis: Long): String =
    if (millis > 0L) "lastSyncAppliedAt=$millis" else ""

/** Lotto 927: parse tollerante della marca: contenuto ignoto = marca assente (0). */
fun parseLastSyncAppliedAt(raw: String?): Long {
    if (raw.isNullOrBlank()) return 0L
    val value = raw.split(";").map { it.trim() }
        .firstOrNull { it.startsWith("lastSyncAppliedAt=") }
        ?.removePrefix("lastSyncAppliedAt=")?.toLongOrNull() ?: return 0L
    return if (value > 0L) value else 0L
}

/**
 * Lotto 801 (E66, T6-13): righe fonti per l'anteprima dalle fonti REALI
 * presenti nei dati locali (distinte, ordinate per etichetta). Onesta':
 * «dati presenti su questo dispositivo» — mai «collegata», che sarebbe
 * un fatto sullo stato del canale, non sui dati. Fonte ignota: nome
 * grezzo dichiarato, mai nascosta.
 */
fun diagnosticSourceStatusTexts(rawSources: List<String>): List<String> =
    rawSources.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        .map { raw ->
            val label = when (raw) {
                "google_health" -> "Google Health"
                "health_connect" -> "Health Connect"
                "zepp" -> "Bilancia Zepp"
                "fitbit" -> "Fitbit"
                else -> raw
            }
            "$label: dati presenti su questo dispositivo"
        }
        .sorted()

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
    /** Righe della sezione «Ultima foto alimenti (OCR)» (lotto 620). */
    val ocrLines: List<String> = emptyList(),
    /** Testo di export del record OCR nel formato del banco prove (lotto 654). */
    val ocrExportText: String = "",
    /** Righe della sezione «Ultima chiamata Gemini» (lotto 767, E49-b). */
    val geminiLines: List<String> = emptyList(),
)

fun buildDiagnosticaState(
    facts: DiagnosticFacts,
    prefs: CrashPrefs,
    events: List<CrashEvent>,
    ocrRecord: String? = null,
    geminiRecord: String? = null,
): DiagnosticaUiState {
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
        ocrLines = ocrDiagnosticLines(parseOcrDiagnostic(ocrRecord)),
        ocrExportText = buildOcrExportText(parseOcrDiagnostic(ocrRecord)),
        geminiLines = it.evoluzione.evo4.ui.foodchat.geminiDiagnosticLines(
            it.evoluzione.evo4.ui.foodchat.parseGeminiDiagnostic(geminiRecord)),
    )
}

// --- Ultima foto alimenti: lettura del record OCR (lotto 620, E4-ter) ---

/**
 * Record diagnostico dell'ultima foto alimenti, scritto dal lotto 617
 * (chiave «last_ocr» nelle prefs «evo4_diagnostica») e MAI letto fino
 * a questo lotto: il canale era cieco. Formato scritto da
 * `ocrDiagnosticText` in ChatLabelLogic:
 * prima riga «kind=<TIPO> at=<millis> blocks=<n>», poi per ogni blocco
 * una riga «--- block i ---» seguita dal testo grezzo del blocco.
 */
data class OcrDiagnostic(
    /** Classificazione assegnata alla foto (LABEL, PACKAGING, FREE_TEXT, LABEL_UNREADABLE). */
    val kind: String,
    val atMillis: Long,
    /** Blocchi OCR grezzi, nell'ordine restituito da ML Kit. */
    val blocks: List<String>,
)

/**
 * Parse tollerante del record: assente, vuoto o intestazione illeggibile
 * = null (la schermata dichiara «nessuna foto registrata», mai un
 * record inventato). Blocchi dichiarati ma assenti = lista vuota,
 * dichiarata tale dalle righe.
 */
fun parseOcrDiagnostic(raw: String?): OcrDiagnostic? {
    if (raw.isNullOrBlank()) return null
    val lines = raw.lines()
    val head = Regex("""kind=([A-Z_]+)\s+at=(\d+)\s+blocks=(\d+)""").find(lines.firstOrNull()?.trim() ?: "")
        ?: return null
    val blocks = mutableListOf<String>()
    var current: StringBuilder? = null
    for (line in lines.drop(1)) {
        if (Regex("""--- block \d+ ---""").matches(line.trim())) {
            current?.let { blocks += it.toString().trimEnd('\n') }
            current = StringBuilder()
        } else {
            current?.append(line)?.append('\n')
        }
    }
    current?.let { blocks += it.toString().trimEnd('\n') }
    return OcrDiagnostic(
        kind = head.groupValues[1],
        atMillis = head.groupValues[2].toLongOrNull() ?: 0L,
        blocks = blocks,
    )
}

/**
 * Righe mostrate nella sezione OCR. Le righe dei blocchi sono mostrate
 * VERBATIM, senza [redactSensitive]: qui i numeri SONO il dato
 * diagnostico (valori dell'etichetta) e redigerli distruggerebbe il
 * canale; il testo resta solo su questo dispositivo, in una sezione
 * tecnica, e non viene mai inviato — come il resto della Diagnostica.
 */
fun ocrDiagnosticLines(diag: OcrDiagnostic?): List<String> {
    if (diag == null) {
        return listOf("Ultima foto alimenti: nessuna foto registrata su questo dispositivo")
    }
    val whenText = if (diag.atMillis > 0L) {
        java.time.LocalDateTime.ofInstant(
            java.time.Instant.ofEpochMilli(diag.atMillis),
            java.time.ZoneId.systemDefault(),
        ).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
    } else "istante sconosciuto"
    val lines = mutableListOf<String>()
    lines += "Classificazione: ${diag.kind} · $whenText · ${diag.blocks.size} blocchi OCR"
    if (diag.blocks.isEmpty()) {
        lines += "Nessun blocco OCR registrato per questa foto"
    } else {
        diag.blocks.forEachIndexed { i, block ->
            lines += "— Blocco ${i + 1} —"
            if (block.isBlank()) lines += "(blocco vuoto)" else lines += block
        }
    }
    return lines
}

/**
 * Export testuale del record OCR (lotto 654, banco prove OCR Categoria A):
 * ri-serializza il record parsato ESATTAMENTE nel formato scritto da
 * `ocrDiagnosticText` (ChatLabelLogic) — intestazione «kind=… at=…
 * blocks=n» e sezioni «--- block i ---» — cosi' il testo esportato si
 * puo' salvare nel banco (`evo-ocr-bench/export-diagnostica/`) e
 * ri-parsare senza perdite (roundtrip identico). Record assente =
 * riga onesta «nessuna foto registrata», mai un record inventato.
 * Come il resto della Diagnostica: solo locale, nessun invio.
 */
fun buildOcrExportText(diag: OcrDiagnostic?): String {
    if (diag == null) return "Ultima foto alimenti: nessuna foto registrata su questo dispositivo"
    val sb = StringBuilder()
    sb.append("kind=").append(diag.kind).append(" at=").append(diag.atMillis)
    sb.append(" blocks=").append(diag.blocks.size).append('\n')
    diag.blocks.forEachIndexed { i, b -> sb.append("--- block ").append(i).append(" ---\n").append(b).append('\n') }
    return sb.toString().trimEnd('\n')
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
/** Lotto 770: record tecnici da conservare nello stato dopo un salvataggio (OCR + Gemini). */
data class DiagnosticRecords(
    val ocrRecord: String? = null,
    val geminiRecord: String? = null,
)

fun saveCrashPrefs(
    store: DiagnosticaStore,
    prefs: CrashPrefs,
    facts: DiagnosticFacts,
    events: List<CrashEvent>,
    message: String = "Preferenza segnalazioni salvata su questo dispositivo",
    records: DiagnosticRecords = DiagnosticRecords(),
): DiagnosticaUiState {
    store.writeRaw(serializeCrashPrefs(prefs))
    // Lotto 770: anche il record Gemini passa allo stato (prima veniva
    // ricevuto e perso: la sezione spariva dopo un salvataggio).
    return buildDiagnosticaState(facts, prefs, events, records.ocrRecord, records.geminiRecord)
        .copy(savedMessage = message)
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
