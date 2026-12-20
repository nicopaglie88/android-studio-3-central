package it.evoluzione.evo4.ui.misurepers

/**
 * Logica pura dei VALORI delle misure personalizzate (collegamento al
 * motore dati, preparazione): le definizioni stanno in MisurePersLogic,
 * qui si registrano i valori misurati.
 *
 * Regole oneste:
 * - un valore entra SOLO se la sua definizione esiste ed e' attiva e se
 *   supera validateMeasureValue (tipo/intervallo/decimali): ogni rifiuto
 *   e' dichiarato col motivo, nessun valore inventato o corretto in
 *   silenzio;
 * - registrazione idempotente per clientId: un replay dello stesso
 *   clientId non crea duplicati (dichiarato nel risultato);
 * - piu' valori per lo stesso codice+giorno restano tutti nello storico;
 *   la vista giornaliera (quella che il motore dati sincronizza) usa
 *   l'ultimo registrato (recordedAt maggiore, a parita' clientId
 *   maggiore in ordine lessicografico: regola deterministica);
 * - il payload per il motore dati e' deterministico (codice, giorno) e
 *   contiene solo punti giornalieri: e' una PREPARAZIONE locale, nessun
 *   invio al backend avviene in questo file (sync reale = chiave
 *   per-progetto, blocco noto dichiarato nello stato);
 * - persistenza tollerante: righe corrotte o con clientId duplicato
 *   saltate/tenute una volta, mai valori inventati.
 * Nessuna rete, nessun Android API in questo file.
 */

data class CustomMeasureValue(
    val clientId: String,
    val code: String,
    /** Giorno in epoch day (LocalDate.toEpochDay). */
    val epochDay: Long,
    val value: Double,
    val recordedAtEpochMs: Long,
)

data class AddValueResult(
    val values: List<CustomMeasureValue>,
    val reason: String?,
    val added: Boolean,
)

/**
 * Registra un valore da input testuale (virgola italiana ammessa via
 * validateMeasureValue). Rifiuti dichiarati: clientId vuoto, giorno o
 * istante non validi, codice sconosciuto, definizione disattivata e
 * ogni motivo di validateMeasureValue.
 */
fun addMeasureValue(
    values: List<CustomMeasureValue>,
    defs: List<CustomMeasureDef>,
    clientId: String,
    code: String,
    epochDay: Long,
    input: String,
    recordedAtEpochMs: Long,
): AddValueResult {
    val id = clientId.trim()
    if (id.isEmpty()) return AddValueResult(values, "Identificativo mancante: valore non registrato", false)
    if (values.any { it.clientId == id }) {
        return AddValueResult(values, "Valore gia' registrato con questo identificativo: nessun duplicato", false)
    }
    if (epochDay <= 0L || epochDay > 100000L) {
        return AddValueResult(values, "Giorno non valido: valore non registrato", false)
    }
    if (recordedAtEpochMs <= 0L) {
        return AddValueResult(values, "Istante di registrazione non valido: valore non registrato", false)
    }
    val target = code.trim().lowercase()
    val def = defs.firstOrNull { it.code == target }
        ?: return AddValueResult(values, "Misura non trovata: valore non registrato", false)
    val (v, reason) = validateMeasureValue(def, input)
    if (v == null) return AddValueResult(values, reason, false)
    val rec = CustomMeasureValue(id, def.code, epochDay, v, recordedAtEpochMs)
    return AddValueResult(values + rec, null, true)
}

/** Storico di una misura: giorno decrescente, poi registrazione decrescente. */
fun historyFor(values: List<CustomMeasureValue>, code: String): List<CustomMeasureValue> {
    val target = code.trim().lowercase()
    return values.filter { it.code == target }
        .sortedWith(compareByDescending<CustomMeasureValue> { it.epochDay }
            .thenByDescending { it.recordedAtEpochMs }
            .thenByDescending { it.clientId })
}

/** Ultimo valore registrato per una misura, o null se nessuno (mai inventato). */
fun latestValue(values: List<CustomMeasureValue>, code: String): CustomMeasureValue? =
    historyFor(values, code).firstOrNull()

/**
 * Vista giornaliera: un solo punto per codice+giorno, l'ultimo
 * registrato secondo la regola deterministica dichiarata sopra.
 */
fun dailyPoints(values: List<CustomMeasureValue>): List<CustomMeasureValue> {
    val best = mutableMapOf<Pair<String, Long>, CustomMeasureValue>()
    for (v in values) {
        val key = v.code to v.epochDay
        val cur = best[key]
        if (cur == null || v.recordedAtEpochMs > cur.recordedAtEpochMs ||
            (v.recordedAtEpochMs == cur.recordedAtEpochMs && v.clientId > cur.clientId)
        ) {
            best[key] = v
        }
    }
    return best.values.sortedWith(compareBy({ it.code }, { it.epochDay }))
}

/** Punto pronto per il motore dati: codice stabile + giorno + valore giornaliero. */
data class MeasureSyncPoint(val code: String, val epochDay: Long, val value: Double)

/** Payload deterministico per il motore dati (preparazione locale, nessun invio qui). */
fun buildSyncPayload(values: List<CustomMeasureValue>): List<MeasureSyncPoint> =
    dailyPoints(values).map { MeasureSyncPoint(it.code, it.epochDay, it.value) }

// --- Stato valori ---

data class MisurePersValuesState(
    val statusText: String,
    val totalValues: Int,
    val codesWithValues: Int,
    val dailyPointCount: Int,
    val syncNote: String,
)

fun buildValuesState(values: List<CustomMeasureValue>): MisurePersValuesState {
    val points = dailyPoints(values)
    return MisurePersValuesState(
        statusText = if (values.isEmpty()) {
            "Nessun valore misurato registrato"
        } else {
            "${values.size} valori registrati per ${values.map { it.code }.distinct().size} misure"
        },
        totalValues = values.size,
        codesWithValues = values.map { it.code }.distinct().size,
        dailyPointCount = points.size,
        syncNote = "I valori sono conservati su questo dispositivo e preparati per il motore dati; " +
            "la sincronizzazione col backend non e' ancora attiva per queste misure.",
    )
}

// --- Schermata valori (passo 73) ---

/** Archivio grezzo dei valori (in app: SharedPreferences; host: in memoria). */
interface MisurePersValuesStore {
    fun readValuesRaw(): String?
    fun writeValuesRaw(raw: String)
}

/**
 * Salvataggio valori: persiste la serializzazione completa dei valori e
 * ritorna lo stato schermata (definizioni + valori) col messaggio
 * dichiarato, filtro e misura selezionata preservati.
 */
fun persistMeasureValues(
    store: MisurePersValuesStore,
    values: List<CustomMeasureValue>,
    defs: List<CustomMeasureDef>,
    category: MeasureCategory? = null,
    query: String = "",
    activeOnly: Boolean = false,
    selectedValueCode: String? = null,
    message: String = "Valore salvato su questo dispositivo",
): MisurePersUiState {
    store.writeValuesRaw(serializeMeasureValues(values))
    return buildMisurePersState(defs, category, query, activeOnly, values, selectedValueCode)
        .copy(savedMessage = message)
}

/** Giorno ISO (yyyy-MM-dd) o italiano (dd/MM/yyyy) -> epoch day, o null se non valido. */
fun parseMeasureDay(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val date = runCatching { java.time.LocalDate.parse(t) }.getOrNull()
        ?: runCatching {
            java.time.LocalDate.parse(t, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        }.getOrNull()
        ?: return null
    val day = date.toEpochDay()
    return if (day in 1L..100000L) day else null
}

/** Epoch day -> dd/MM/yyyy per la schermata. */
fun formatMeasureDay(epochDay: Long): String =
    java.time.LocalDate.ofEpochDay(epochDay)
        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

/** Valore senza zeri inutili: 82.0 -> "82", 82.5 -> "82,5" (virgola italiana). */
fun formatMeasureValue(value: Double): String =
    if (value == kotlin.math.floor(value) && !value.isInfinite()) {
        value.toLong().toString()
    } else {
        value.toString().replace('.', ',').trimEnd('0').trimEnd(',')
    }

// --- Persistenza locale valori (serializzazione tollerante) ---

private val VALUE_CODE_REGEX = Regex("^[a-z][a-z0-9_]{1,39}$")

/**
 * Serializzazione deterministica, un valore per riga:
 * clientId|code|epochDay|valore|recordedAtEpochMs.
 */
fun serializeMeasureValues(values: List<CustomMeasureValue>): String =
    values.joinToString("\n") { v ->
        listOf(
            v.clientId.replace("|", " ").replace("\n", " ").trim(),
            v.code,
            v.epochDay.toString(),
            v.value.toString(),
            v.recordedAtEpochMs.toString(),
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, codici non in formato backend,
 * numeri non validi o giorni/istanti fuori range saltati; clientId
 * duplicati tenuti una sola volta; mai valori inventati.
 */
fun parseMeasureValues(raw: String?): List<CustomMeasureValue> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<CustomMeasureValue>()
    val seen = mutableSetOf<String>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 5) return@forEach
        val id = p[0].trim()
        val code = p[1].trim().lowercase()
        val day = p[2].trim().toLongOrNull() ?: return@forEach
        val value = p[3].trim().toDoubleOrNull() ?: return@forEach
        val recorded = p[4].trim().toLongOrNull() ?: return@forEach
        if (id.isEmpty() || !VALUE_CODE_REGEX.matches(code)) return@forEach
        if (day <= 0L || day > 100000L || recorded <= 0L) return@forEach
        if (value.isNaN() || value.isInfinite()) return@forEach
        if (!seen.add(id)) return@forEach
        out += CustomMeasureValue(id, code, day, value, recorded)
    }
    return out
}
