package it.evoluzione.evo4.ui.misurepers

/**
 * Logica pura dell'area «Misure personalizzate» (checklist P1-09: misure
 * personalizzate con nome/codice/categoria/unita'/tipo).
 *
 * Regole oneste:
 * - una definizione ha codice stabile in formato backend (minuscole,
 *   cifre e underscore, inizia con lettera, 2-40 caratteri): il codice
 *   NON cambia mai dopo la creazione, perche' i valori storici lo usano
 *   come chiave (stessa semantica dei codici daily_values esistenti);
 * - i codici riservati del backend invariato (peso, acqua, passi, ecc.)
 *   non possono essere riusati: rifiuto dichiarato, mai una definizione
 *   che collide con una misura di sistema;
 * - duplicato di codice (anche con maiuscole diverse in input, il codice
 *   viene normalizzato in minuscolo) = rifiuto dichiarato, nessun doppione;
 * - disattivazione invece di cancellazione: una misura con valori storici
 *   si disattiva (resta leggibile, non accetta nuovi valori), mai
 *   cancellata in questa logica, cosi' lo storico non resta orfano;
 * - validazione valori secondo la definizione: tipo (decimale/intero/
 *   percentuale), intervallo [min,max] dichiarato, decimali massimi;
 *   input italiano con virgola ammesso; fuori range/non numerico =
 *   rifiuto dichiarato con motivo, nessun valore inventato o troncato
 *   in silenzio (l'arrotondamento ai decimali dichiarati e' esplicito
 *   nel risultato);
 * - stato schermata onesto: nessuna definizione = dichiarato vuoto.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class MeasureCategory { CORPO, PRESTAZIONE, RECUPERO, NUTRIZIONE, ALTRO }

enum class MeasureValueType { DECIMALE, INTERO, PERCENTUALE }

data class CustomMeasureDef(
    val code: String,
    val name: String,
    val category: MeasureCategory,
    val unit: String,
    val valueType: MeasureValueType,
    /** Decimali massimi ammessi (0-4); ignorato per INTERO. */
    val decimals: Int = 1,
    val minValue: Double,
    val maxValue: Double,
    val active: Boolean = true,
)

/** Codici gia' usati dal backend invariato: mai riusabili come personalizzati. */
val RESERVED_MEASURE_CODES: Set<String> = setOf(
    "weight_kg", "water_liters", "steps", "steps_cardio", "steps_daily",
    "kcal_in", "kcal_out", "sleep_minutes", "hrv_ms", "resting_hr",
    "spo2_pct", "body_fat_pct", "muscle_mass_kg", "bmi",
)

private val CODE_REGEX = Regex("^[a-z][a-z0-9_]{1,39}$")

data class AddDefResult(val defs: List<CustomMeasureDef>, val reason: String?)

/**
 * Normalizza e valida una definizione. Ritorna la definizione ripulita
 * o null + motivo nel risultato di [addDefinition].
 */
fun normalizeDefinition(def: CustomMeasureDef): Pair<CustomMeasureDef?, String?> {
    val code = def.code.trim().lowercase()
    if (!CODE_REGEX.matches(code)) {
        return null to "Codice non valido: minuscole, cifre e underscore, inizia con lettera, 2-40 caratteri"
    }
    if (code in RESERVED_MEASURE_CODES) {
        return null to "Codice riservato a una misura di sistema: scegline un altro"
    }
    val name = def.name.trim()
    if (name.isEmpty()) return null to "Nome mancante: definizione non creata"
    if (name.length > 60) return null to "Nome troppo lungo (massimo 60 caratteri): definizione non creata"
    val unit = def.unit.trim()
    if (unit.isEmpty()) return null to "Unita' mancante: definizione non creata"
    if (unit.length > 10) return null to "Unita' troppo lunga (massimo 10 caratteri): definizione non creata"
    if (def.minValue.isNaN() || def.maxValue.isNaN() || def.minValue.isInfinite() || def.maxValue.isInfinite()) {
        return null to "Intervallo non valido: definizione non creata"
    }
    if (def.minValue >= def.maxValue) return null to "Intervallo non valido: il minimo deve essere minore del massimo"
    if (def.valueType == MeasureValueType.PERCENTUALE && (def.minValue < 0.0 || def.maxValue > 100.0)) {
        return null to "Percentuale fuori intervallo 0-100: definizione non creata"
    }
    val decimals = if (def.valueType == MeasureValueType.INTERO) 0 else def.decimals
    if (decimals < 0 || decimals > 4) return null to "Decimali non validi (0-4): definizione non creata"
    return def.copy(code = code, name = name, unit = unit, decimals = decimals) to null
}

/** Aggiunge una definizione: duplicato di codice = rifiuto dichiarato. */
fun addDefinition(defs: List<CustomMeasureDef>, def: CustomMeasureDef): AddDefResult {
    val (clean, reason) = normalizeDefinition(def)
    if (clean == null) return AddDefResult(defs, reason)
    if (defs.any { it.code == clean.code }) {
        return AddDefResult(defs, "Codice gia' in uso: nessuna definizione duplicata")
    }
    return AddDefResult(defs + clean, null)
}

data class DefsResult(val defs: List<CustomMeasureDef>, val reason: String?)

/**
 * Attiva/disattiva una misura. La disattivazione conserva la definizione
 * e lo storico: rifiuto dichiarato se il codice non esiste.
 */
fun setDefinitionActive(defs: List<CustomMeasureDef>, code: String, active: Boolean): DefsResult {
    val target = code.trim().lowercase()
    if (defs.none { it.code == target }) {
        return DefsResult(defs, "Misura non trovata: stato non modificato")
    }
    return DefsResult(defs.map { if (it.code == target) it.copy(active = active) else it }, null)
}

// --- Validazione valori secondo la definizione ---

data class ValueResult(val value: Double?, val reason: String?)

/**
 * Valida un input (virgola italiana ammessa) contro la definizione:
 * misura disattivata, non numerico, intero richiesto, troppi decimali
 * (rifiutato, mai troncato in silenzio) e fuori intervallo sono rifiuti
 * dichiarati. Ok = valore numerico esatto come inserito.
 */
fun validateMeasureValue(def: CustomMeasureDef, input: String): ValueResult {
    if (!def.active) return ValueResult(null, "Misura disattivata: nessun nuovo valore accettato")
    val raw = input.trim().replace(',', '.')
    if (raw.isEmpty()) return ValueResult(null, "Valore mancante")
    val v = raw.toDoubleOrNull()
    if (v == null || v.isNaN() || v.isInfinite()) return ValueResult(null, "Valore non numerico")
    if (def.valueType == MeasureValueType.INTERO && v != kotlin.math.floor(v)) {
        return ValueResult(null, "La misura richiede un valore intero")
    }
    val dot = raw.substringAfter('.', "")
    if (def.valueType != MeasureValueType.INTERO && dot.length > def.decimals) {
        return ValueResult(null, "Troppi decimali: massimo ${def.decimals} per questa misura")
    }
    if (v < def.minValue || v > def.maxValue) {
        return ValueResult(null, "Valore fuori intervallo ${def.minValue}-${def.maxValue} ${def.unit}")
    }
    return ValueResult(v, null)
}

// --- Ricerca / filtro deterministico ---

fun filterDefinitions(
    defs: List<CustomMeasureDef>,
    category: MeasureCategory? = null,
    query: String = "",
    activeOnly: Boolean = false,
): List<CustomMeasureDef> {
    val q = query.trim().lowercase()
    return defs.filter { d ->
        (category == null || d.category == category) &&
            (!activeOnly || d.active) &&
            (q.isEmpty() || d.name.lowercase().contains(q) || d.code.contains(q))
    }.sortedWith(compareBy({ it.category.ordinal }, { it.name.lowercase() }))
}

// --- Stato schermata ---

data class MisurePersUiState(
    val statusText: String,
    val totalCount: Int,
    val activeCount: Int,
    val countsByCategory: Map<MeasureCategory, Int>,
    val definitions: List<CustomMeasureDef>,
    val visibleDefinitions: List<CustomMeasureDef>,
    val noteText: String,
    val filterCategory: MeasureCategory? = null,
    val filterQuery: String = "",
    val activeOnly: Boolean = false,
    val savedMessage: String? = null,
    /** Valori misurati (passo 73): reali locali, mai simulati. */
    val values: List<CustomMeasureValue> = emptyList(),
    val valuesState: MisurePersValuesState = buildValuesState(emptyList()),
    val selectedValueCode: String? = null,
    val historyValues: List<CustomMeasureValue> = emptyList(),
)

fun buildMisurePersState(
    defs: List<CustomMeasureDef>,
    category: MeasureCategory? = null,
    query: String = "",
    activeOnly: Boolean = false,
    values: List<CustomMeasureValue> = emptyList(),
    selectedValueCode: String? = null,
): MisurePersUiState {
    val active = defs.count { it.active }
    val statusText = when {
        defs.isEmpty() -> "Nessuna misura personalizzata definita"
        active == 0 -> "${defs.size} misure personalizzate, tutte disattivate: lo storico resta leggibile"
        else -> "${defs.size} misure personalizzate, $active attive"
    }
    val selected = selectedValueCode?.trim()?.lowercase()?.takeIf { code -> defs.any { it.code == code } }
        ?: defs.firstOrNull()?.code
    return MisurePersUiState(
        statusText = statusText,
        totalCount = defs.size,
        activeCount = active,
        countsByCategory = MeasureCategory.entries.associateWith { c -> defs.count { it.category == c } },
        definitions = defs,
        visibleDefinitions = filterDefinitions(defs, category, query, activeOnly),
        noteText = "Il codice di una misura non cambia dopo la creazione, perche' i valori " +
            "storici lo usano come chiave. Una misura che non usi piu' si disattiva: " +
            "lo storico resta leggibile e nessun valore va perso.",
        filterCategory = category,
        filterQuery = query,
        activeOnly = activeOnly,
        values = values,
        valuesState = buildValuesState(values),
        selectedValueCode = selected,
        historyValues = if (selected == null) emptyList() else historyFor(values, selected),
    )
}

// --- Persistenza locale definizioni (passo 69: schermata) ---

/** Archivio grezzo delle definizioni (in app: SharedPreferences; host: in memoria). */
interface MisurePersStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * Salvataggio: persiste la serializzazione completa delle definizioni
 * (soli metadati, nessun valore misurato) e ritorna lo stato da mostrare
 * col messaggio dichiarato, filtro corrente preservato.
 */
fun persistDefinitions(
    store: MisurePersStore,
    defs: List<CustomMeasureDef>,
    category: MeasureCategory? = null,
    query: String = "",
    activeOnly: Boolean = false,
    message: String = "Definizioni salvate su questo dispositivo",
    values: List<CustomMeasureValue> = emptyList(),
    selectedValueCode: String? = null,
): MisurePersUiState {
    store.writeRaw(serializeDefinitions(defs))
    return buildMisurePersState(defs, category, query, activeOnly, values, selectedValueCode)
        .copy(savedMessage = message)
}

fun categoryLabel(category: MeasureCategory): String = when (category) {
    MeasureCategory.CORPO -> "Corpo"
    MeasureCategory.PRESTAZIONE -> "Prestazione"
    MeasureCategory.RECUPERO -> "Recupero"
    MeasureCategory.NUTRIZIONE -> "Nutrizione"
    MeasureCategory.ALTRO -> "Altro"
}

fun valueTypeLabel(type: MeasureValueType): String = when (type) {
    MeasureValueType.DECIMALE -> "Decimale"
    MeasureValueType.INTERO -> "Intero"
    MeasureValueType.PERCENTUALE -> "Percentuale"
}

// --- Persistenza locale (serializzazione tollerante) ---

private fun sanitizeField(s: String): String = s.replace("|", " ").replace("\n", " ").replace(";", " ").trim()

/**
 * Serializzazione deterministica, una definizione per riga:
 * code|name|categoria|unita|tipo|decimali|min|max|attiva.
 * Solo la definizione (metadati), nessun valore misurato.
 */
fun serializeDefinitions(defs: List<CustomMeasureDef>): String =
    defs.joinToString("\n") { d ->
        listOf(
            sanitizeField(d.code),
            sanitizeField(d.name),
            d.category.name,
            sanitizeField(d.unit),
            d.valueType.name,
            d.decimals.toString(),
            d.minValue.toString(),
            d.maxValue.toString(),
            if (d.active) "1" else "0",
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte/invalide saltate (mai inventate),
 * codici duplicati o riservati tenuti una sola volta / esclusi,
 * definizioni che non superano la normalizzazione saltate.
 * Assenza = nessuna definizione.
 */
fun parseDefinitions(raw: String?): List<CustomMeasureDef> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<CustomMeasureDef>()
    val seen = mutableSetOf<String>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 9) return@forEach
        val category = runCatching { MeasureCategory.valueOf(p[2].trim()) }.getOrNull() ?: return@forEach
        val type = runCatching { MeasureValueType.valueOf(p[4].trim()) }.getOrNull() ?: return@forEach
        val decimals = p[5].trim().toIntOrNull() ?: return@forEach
        val min = p[6].trim().toDoubleOrNull() ?: return@forEach
        val max = p[7].trim().toDoubleOrNull() ?: return@forEach
        val candidate = CustomMeasureDef(
            code = p[0], name = p[1], category = category, unit = p[3],
            valueType = type, decimals = decimals, minValue = min, maxValue = max,
            active = p[8].trim() == "1",
        )
        val (clean, _) = normalizeDefinition(candidate)
        if (clean == null || !seen.add(clean.code)) return@forEach
        out += clean
    }
    return out
}
