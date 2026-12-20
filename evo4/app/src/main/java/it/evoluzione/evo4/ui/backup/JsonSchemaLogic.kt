package it.evoluzione.evo4.ui.backup

/**
 * Logica pura EXPORT JSON CON SCHEMA/VERSIONE (checklist P1-25:
 * «Export JSON con schema/versione»). Il backup JSON esiste gia'
 * in [buildExport] con meta formato/versione e checksum SHA-256
 * (verifica di integrita' in [verifyExport]); P1-25 aggiunge lo
 * SCHEMA DICHIARATO del documento e la VALIDAZIONE STRUTTURALE
 * contro quello schema, che [verifyExport] non fa: un file con
 * checksum valido ma struttura diversa da quella dichiarata
 * (campo obbligatorio mancante, tipo diverso, conteggi che non
 * tornano con le sezioni) NON viene dato per conforme.
 *
 * Regole oneste e deterministiche:
 * - lo schema e' SOLO quello dichiarato in questo file per il
 *   formato [BACKUP_FORMAT] versione [BACKUP_VERSION], costruito
 *   per rispecchiare campo per campo cio' che [buildExport]
 *   emette davvero: nessun campo inventato, nessuno omesso;
 * - [buildJsonSchemaDocument] rende lo schema come documento
 *   JSON deterministico (stesso schema = stesso testo), cosi'
 *   puo' essere mostrato, salvato e confrontato;
 * - la validazione usa un parser JSON minimo interno: testo
 *   non JSON = rifiuto dichiarato, mai corretto o interpretato;
 * - campo OBBLIGATORIO mancante o di tipo diverso da quello
 *   dichiarato = errore motivato con percorso (es.
 *   meals[0].items[1].kcal); null e' ammesso SOLO dove lo
 *   schema dichiara il tipo nullable, mai altrove;
 * - campi NON dichiarati nello schema = conteggiati e
 *   segnalati come sconosciuti, mai accettati in silenzio e
 *   mai trattati come dati noti (non sono errori: una versione
 *   futura potrebbe aggiungerli, ma qui restano dichiarati
 *   come non coperti dallo schema v1);
 * - costanti dichiarate: app deve essere «evo4», format deve
 *   essere [BACKUP_FORMAT] e version deve essere esattamente
 *   [BACKUP_VERSION]: valori diversi = errore dichiarato, mai
 *   una compatibilita' presunta con altre versioni;
 * - CONTEGGI incrociati: i conteggi dichiarati in «counts»
 *   devono tornare ESATTAMENTE con le sezioni presenti
 *   (dailyValues = elementi di daily, meals = elementi di
 *   meals, items = somma delle voci dei pasti, plans e
 *   sessions analoghi): conteggi diversi = errore dichiarato;
 * - il checksum qui e' controllato SOLO come tipo (stringa di
 *   64 caratteri esadecimali): l'integrita' crittografica resta
 *   compito di [verifyExport], mai presunta da questa logica.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Versione dello schema dichiarato (distinta dalla versione del formato dati). */
const val BACKUP_SCHEMA_VERSION: Int = 1

/** Nome dichiarato del documento schema. */
const val BACKUP_SCHEMA_NAME: String = "evo4-backup-schema"

/** Tipi di campo dichiarati nello schema; le varianti OR_NULL ammettono anche JSON null. */
enum class JsonFieldType {
    STRING, NUMBER, INTEGER, BOOLEAN, OBJECT, ARRAY,
    STRING_OR_NULL, NUMBER_OR_NULL, INTEGER_OR_NULL,
}

/**
 * Campo dichiarato dello schema. Per OBJECT, [fields] dichiara i
 * campi dell'oggetto; per ARRAY di oggetti, [itemFields] dichiara
 * i campi di ogni elemento.
 */
data class JsonFieldSpec(
    val name: String,
    val type: JsonFieldType,
    val required: Boolean = true,
    val fields: List<JsonFieldSpec> = emptyList(),
    val itemFields: List<JsonFieldSpec> = emptyList(),
)

private fun obj(name: String, fields: List<JsonFieldSpec>) =
    JsonFieldSpec(name, JsonFieldType.OBJECT, fields = fields)

private fun arrObj(name: String, itemFields: List<JsonFieldSpec>) =
    JsonFieldSpec(name, JsonFieldType.ARRAY, itemFields = itemFields)

private fun f(name: String, type: JsonFieldType) = JsonFieldSpec(name, type)

/** Schema dichiarato dei campi di primo livello del backup EVO 4.0 v1 (specchio di [buildExport]). */
val BACKUP_ROOT_FIELDS: List<JsonFieldSpec> = listOf(
    f("app", JsonFieldType.STRING),
    f("format", JsonFieldType.STRING),
    f("version", JsonFieldType.INTEGER),
    f("exportedAt", JsonFieldType.STRING),
    obj(
        "counts", listOf(
            f("dailyValues", JsonFieldType.INTEGER),
            f("meals", JsonFieldType.INTEGER),
            f("items", JsonFieldType.INTEGER),
            f("plans", JsonFieldType.INTEGER),
            f("sessions", JsonFieldType.INTEGER),
        )
    ),
    arrObj(
        "daily", listOf(
            f("code", JsonFieldType.STRING),
            f("date", JsonFieldType.STRING),
            f("value", JsonFieldType.NUMBER_OR_NULL),
            f("unit", JsonFieldType.STRING_OR_NULL),
            f("source", JsonFieldType.STRING),
        )
    ),
    arrObj(
        "meals", listOf(
            f("id", JsonFieldType.STRING),
            f("date", JsonFieldType.STRING),
            f("type", JsonFieldType.STRING),
            f("source", JsonFieldType.STRING),
            f("notes", JsonFieldType.STRING_OR_NULL),
            f("ext", JsonFieldType.STRING_OR_NULL),
            arrObj(
                "items", listOf(
                    f("name", JsonFieldType.STRING),
                    f("qty", JsonFieldType.NUMBER_OR_NULL),
                    f("unit", JsonFieldType.STRING_OR_NULL),
                    f("kcal", JsonFieldType.NUMBER_OR_NULL),
                    f("p", JsonFieldType.NUMBER_OR_NULL),
                    f("c", JsonFieldType.NUMBER_OR_NULL),
                    f("f", JsonFieldType.NUMBER_OR_NULL),
                    f("fiber", JsonFieldType.NUMBER_OR_NULL),
                    f("brand", JsonFieldType.STRING_OR_NULL),
                )
            ),
        )
    ),
    arrObj(
        "plans", listOf(
            f("id", JsonFieldType.STRING),
            f("name", JsonFieldType.STRING),
            f("notes", JsonFieldType.STRING_OR_NULL),
            f("active", JsonFieldType.BOOLEAN),
            f("createdAt", JsonFieldType.STRING),
            f("updatedAt", JsonFieldType.STRING),
            arrObj(
                "days", listOf(
                    f("pos", JsonFieldType.INTEGER),
                    f("label", JsonFieldType.STRING),
                    arrObj(
                        "exercises", listOf(
                            f("pos", JsonFieldType.INTEGER),
                            f("name", JsonFieldType.STRING),
                            f("sets", JsonFieldType.INTEGER),
                            f("reps", JsonFieldType.STRING_OR_NULL),
                            f("kg", JsonFieldType.NUMBER_OR_NULL),
                            f("rest", JsonFieldType.INTEGER_OR_NULL),
                            f("notes", JsonFieldType.STRING_OR_NULL),
                        )
                    ),
                )
            ),
        )
    ),
    arrObj(
        "sessions", listOf(
            f("id", JsonFieldType.STRING),
            f("planId", JsonFieldType.STRING_OR_NULL),
            f("dayPos", JsonFieldType.INTEGER_OR_NULL),
            f("dayLabel", JsonFieldType.STRING_OR_NULL),
            f("date", JsonFieldType.STRING),
            f("startedAt", JsonFieldType.STRING_OR_NULL),
            f("endedAt", JsonFieldType.STRING_OR_NULL),
            f("status", JsonFieldType.STRING),
            f("notes", JsonFieldType.STRING_OR_NULL),
            arrObj(
                "exercises", listOf(
                    f("pos", JsonFieldType.INTEGER),
                    f("name", JsonFieldType.STRING),
                    f("rest", JsonFieldType.INTEGER_OR_NULL),
                    f("notes", JsonFieldType.STRING_OR_NULL),
                    arrObj(
                        "sets", listOf(
                            f("pos", JsonFieldType.INTEGER),
                            f("reps", JsonFieldType.INTEGER_OR_NULL),
                            f("kg", JsonFieldType.NUMBER_OR_NULL),
                            f("done", JsonFieldType.BOOLEAN),
                            f("rpe", JsonFieldType.NUMBER_OR_NULL),
                        )
                    ),
                )
            ),
        )
    ),
    f("checksum", JsonFieldType.STRING),
)

private fun jsonEsc(s: String): String = buildString {
    append('"')
    for (c in s) when (c) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        else -> append(c)
    }
    append('"')
}

private fun typeName(type: JsonFieldType): String = when (type) {
    JsonFieldType.STRING -> "string"
    JsonFieldType.NUMBER -> "number"
    JsonFieldType.INTEGER -> "integer"
    JsonFieldType.BOOLEAN -> "boolean"
    JsonFieldType.OBJECT -> "object"
    JsonFieldType.ARRAY -> "array"
    JsonFieldType.STRING_OR_NULL -> "string|null"
    JsonFieldType.NUMBER_OR_NULL -> "number|null"
    JsonFieldType.INTEGER_OR_NULL -> "integer|null"
}

private fun appendFieldSpec(sb: StringBuilder, spec: JsonFieldSpec) {
    sb.append("{\"name\":").append(jsonEsc(spec.name))
    sb.append(",\"type\":").append(jsonEsc(typeName(spec.type)))
    sb.append(",\"required\":").append(spec.required)
    if (spec.fields.isNotEmpty()) {
        sb.append(",\"fields\":[")
        spec.fields.forEachIndexed { i, child ->
            if (i > 0) sb.append(',')
            appendFieldSpec(sb, child)
        }
        sb.append(']')
    }
    if (spec.itemFields.isNotEmpty()) {
        sb.append(",\"items\":[")
        spec.itemFields.forEachIndexed { i, child ->
            if (i > 0) sb.append(',')
            appendFieldSpec(sb, child)
        }
        sb.append(']')
    }
    sb.append('}')
}

/**
 * Documento schema deterministico del backup v1: stesso schema
 * dichiarato = stesso testo, campo per campo.
 */
fun buildJsonSchemaDocument(): String {
    val sb = StringBuilder()
    sb.append("{\"schema\":").append(jsonEsc(BACKUP_SCHEMA_NAME))
    sb.append(",\"schemaVersion\":").append(BACKUP_SCHEMA_VERSION)
    sb.append(",\"appliesTo\":{\"format\":").append(jsonEsc(BACKUP_FORMAT))
    sb.append(",\"version\":").append(BACKUP_VERSION).append('}')
    sb.append(",\"fields\":[")
    BACKUP_ROOT_FIELDS.forEachIndexed { i, spec ->
        if (i > 0) sb.append(',')
        appendFieldSpec(sb, spec)
    }
    sb.append("]}")
    return sb.toString()
}

// ---------- Parser JSON minimo (solo per la validazione strutturale) ----------

sealed interface JsonValue {
    data class Obj(val entries: List<Pair<String, JsonValue>>) : JsonValue {
        operator fun get(key: String): JsonValue? = entries.firstOrNull { it.first == key }?.second
    }

    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val raw: String) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    object Null : JsonValue
}

private class SchemaJsonParser(private val text: String) {
    private var pos = 0

    fun parseDocument(): JsonValue? {
        val v = parseValue() ?: return null
        skipWs()
        return if (pos == text.length) v else null
    }

    private fun skipWs() {
        while (pos < text.length && text[pos] in " \t\n\r") pos++
    }

    private fun parseValue(): JsonValue? {
        skipWs()
        if (pos >= text.length) return null
        return when (text[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()?.let { JsonValue.Str(it) }
            't' -> parseLiteral("true", JsonValue.Bool(true))
            'f' -> parseLiteral("false", JsonValue.Bool(false))
            'n' -> parseLiteral("null", JsonValue.Null)
            else -> parseNumber()
        }
    }

    private fun parseLiteral(word: String, value: JsonValue): JsonValue? =
        if (text.startsWith(word, pos)) {
            pos += word.length
            value
        } else null

    private fun parseObject(): JsonValue? {
        pos++ // '{'
        val entries = mutableListOf<Pair<String, JsonValue>>()
        skipWs()
        if (pos < text.length && text[pos] == '}') {
            pos++
            return JsonValue.Obj(entries)
        }
        while (true) {
            skipWs()
            val key = parseString() ?: return null
            skipWs()
            if (pos >= text.length || text[pos] != ':') return null
            pos++
            val value = parseValue() ?: return null
            entries += key to value
            skipWs()
            if (pos >= text.length) return null
            when (text[pos]) {
                ',' -> pos++
                '}' -> {
                    pos++
                    return JsonValue.Obj(entries)
                }
                else -> return null
            }
        }
    }

    private fun parseArray(): JsonValue? {
        pos++ // '['
        val items = mutableListOf<JsonValue>()
        skipWs()
        if (pos < text.length && text[pos] == ']') {
            pos++
            return JsonValue.Arr(items)
        }
        while (true) {
            val value = parseValue() ?: return null
            items += value
            skipWs()
            if (pos >= text.length) return null
            when (text[pos]) {
                ',' -> pos++
                ']' -> {
                    pos++
                    return JsonValue.Arr(items)
                }
                else -> return null
            }
        }
    }

    private fun parseString(): String? {
        if (pos >= text.length || text[pos] != '"') return null
        pos++
        val sb = StringBuilder()
        while (pos < text.length) {
            val c = text[pos]
            when {
                c == '"' -> {
                    pos++
                    return sb.toString()
                }
                c == '\\' -> {
                    pos++
                    if (pos >= text.length) return null
                    when (text[pos]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 >= text.length) return null
                            val hex = text.substring(pos + 1, pos + 5)
                            val code = hex.toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            pos += 4
                        }
                        else -> return null
                    }
                    pos++
                }
                c < ' ' -> return null
                else -> {
                    sb.append(c)
                    pos++
                }
            }
        }
        return null
    }

    private fun parseNumber(): JsonValue? {
        val start = pos
        if (pos < text.length && text[pos] == '-') pos++
        while (pos < text.length && text[pos].isDigit()) pos++
        if (pos < text.length && text[pos] == '.') {
            pos++
            while (pos < text.length && text[pos].isDigit()) pos++
        }
        if (pos < text.length && (text[pos] == 'e' || text[pos] == 'E')) {
            pos++
            if (pos < text.length && (text[pos] == '+' || text[pos] == '-')) pos++
            while (pos < text.length && text[pos].isDigit()) pos++
        }
        val raw = text.substring(start, pos)
        if (raw.isEmpty() || raw == "-") return null
        return JsonValue.Num(raw)
    }
}

/** Parsa un testo JSON con il parser minimo interno: null se il testo non e' JSON valido, mai corretto. */
fun parseJsonDocument(text: String): JsonValue? {
    val t = text.trim()
    if (t.isEmpty()) return null
    return SchemaJsonParser(t).parseDocument()
}

// ---------- Validazione strutturale contro lo schema dichiarato ----------

data class JsonSchemaValidation(
    /** True solo se il documento rispetta interamente lo schema dichiarato (a meno di campi sconosciuti segnalati). */
    val valid: Boolean,
    /** Errori motivati con percorso, in ordine di lettura del documento. */
    val errors: List<String>,
    /** Campi presenti ma NON dichiarati nello schema v1: conteggiati e segnalati, mai trattati come noti. */
    val unknownFields: Int,
    /** Record di sezione controllati (elementi degli array di primo livello). */
    val checkedRecords: Int,
    val statusText: String,
)

private class SchemaValidator {
    val errors = mutableListOf<String>()
    var unknownFields = 0
    var checkedRecords = 0

    fun validateObject(obj: JsonValue.Obj, specs: List<JsonFieldSpec>, path: String) {
        val known = specs.map { it.name }.toSet()
        for ((key, _) in obj.entries) {
            if (key !in known) unknownFields++
        }
        for (spec in specs) {
            val value = obj[spec.name]
            val fieldPath = if (path.isEmpty()) spec.name else "$path.${spec.name}"
            if (value == null) {
                if (spec.required) errors += "$fieldPath: campo obbligatorio dichiarato mancante"
                continue
            }
            validateValue(value, spec, fieldPath)
        }
    }

    private fun isInteger(raw: String): Boolean = raw.matches(Regex("-?\\d+"))

    private fun typeError(spec: JsonFieldSpec, path: String, found: String) {
        errors += "$path: tipo $found, atteso ${typeName(spec.type)} dichiarato"
    }

    fun validateValue(value: JsonValue, spec: JsonFieldSpec, path: String) {
        when (spec.type) {
            JsonFieldType.STRING ->
                if (value !is JsonValue.Str) typeError(spec, path, foundName(value))
            JsonFieldType.NUMBER ->
                if (value !is JsonValue.Num) typeError(spec, path, foundName(value))
            JsonFieldType.INTEGER ->
                if (value !is JsonValue.Num || !isInteger(value.raw)) typeError(spec, path, foundName(value))
            JsonFieldType.BOOLEAN ->
                if (value !is JsonValue.Bool) typeError(spec, path, foundName(value))
            JsonFieldType.STRING_OR_NULL ->
                if (value !is JsonValue.Str && value !is JsonValue.Null) typeError(spec, path, foundName(value))
            JsonFieldType.NUMBER_OR_NULL ->
                if (value !is JsonValue.Num && value !is JsonValue.Null) typeError(spec, path, foundName(value))
            JsonFieldType.INTEGER_OR_NULL ->
                if (value !is JsonValue.Null && (value !is JsonValue.Num || !isInteger(value.raw))) typeError(spec, path, foundName(value))
            JsonFieldType.OBJECT -> {
                if (value !is JsonValue.Obj) typeError(spec, path, foundName(value))
                else validateObject(value, spec.fields, path)
            }
            JsonFieldType.ARRAY -> {
                if (value !is JsonValue.Arr) typeError(spec, path, foundName(value))
                else if (spec.itemFields.isNotEmpty()) {
                    value.items.forEachIndexed { i, item ->
                        val itemPath = "$path[$i]"
                        if (item !is JsonValue.Obj) {
                            errors += "$itemPath: elemento non oggetto, atteso oggetto dichiarato"
                        } else {
                            if (path in TOP_LEVEL_SECTIONS) checkedRecords++
                            validateObject(item, spec.itemFields, itemPath)
                        }
                    }
                }
            }
        }
    }

    private fun foundName(value: JsonValue): String = when (value) {
        is JsonValue.Obj -> "object"
        is JsonValue.Arr -> "array"
        is JsonValue.Str -> "string"
        is JsonValue.Num -> if (isInteger(value.raw)) "integer" else "number"
        is JsonValue.Bool -> "boolean"
        JsonValue.Null -> "null"
    }

    companion object {
        val TOP_LEVEL_SECTIONS = setOf("daily", "meals", "plans", "sessions")
    }
}

private fun intField(obj: JsonValue.Obj, name: String): Int? =
    (obj[name] as? JsonValue.Num)?.raw?.toIntOrNull()

private fun arraySize(obj: JsonValue.Obj, name: String): Int? =
    (obj[name] as? JsonValue.Arr)?.items?.size

/**
 * Valida un documento di export contro lo schema dichiarato v1:
 * struttura, tipi, campi obbligatori, costanti formato/versione
 * e conteggi incrociati con le sezioni. L'integrita' (checksum)
 * resta di [verifyExport]: qui il checksum e' solo controllato
 * come tipo dichiarato.
 */
fun validateExportAgainstSchema(text: String): JsonSchemaValidation {
    val parsed = parseJsonDocument(text)
        ?: return JsonSchemaValidation(
            false,
            listOf("documento: testo non JSON valido, validazione rifiutata e mai corretta"),
            0, 0,
            "Documento non JSON valido: nessuna conformita' allo schema dichiarata",
        )
    val root = parsed as? JsonValue.Obj
        ?: return JsonSchemaValidation(
            false,
            listOf("documento: radice non oggetto, atteso oggetto dichiarato"),
            0, 0,
            "Radice del documento non oggetto: nessuna conformita' allo schema dichiarata",
        )
    val validator = SchemaValidator()
    validator.validateObject(root, BACKUP_ROOT_FIELDS, "")

    // Costanti dichiarate: app / format / version.
    (root["app"] as? JsonValue.Str)?.let {
        if (it.value != "evo4") validator.errors += "app: valore «${it.value}», atteso «evo4» dichiarato"
    }
    (root["format"] as? JsonValue.Str)?.let {
        if (it.value != BACKUP_FORMAT) validator.errors += "format: valore «${it.value}», atteso «$BACKUP_FORMAT» dichiarato"
    }
    (root["version"] as? JsonValue.Num)?.let {
        if (it.raw.toIntOrNull() != BACKUP_VERSION) {
            validator.errors += "version: valore ${it.raw}, atteso $BACKUP_VERSION dichiarato (nessuna compatibilita' presunta)"
        }
    }
    // Checksum: solo tipo dichiarato (64 esadecimali); integrita' = verifyExport.
    (root["checksum"] as? JsonValue.Str)?.let {
        if (it.value.length != 64 || it.value.any { c -> c !in '0'..'9' && c !in 'a'..'f' }) {
            validator.errors += "checksum: non e' una stringa di 64 caratteri esadecimali come dichiarato (integrita' non valutata qui)"
        }
    }
    // Conteggi incrociati con le sezioni presenti.
    val counts = root["counts"] as? JsonValue.Obj
    if (counts != null) {
        fun cross(countName: String, section: String, actual: Int?) {
            val declared = intField(counts, countName)
            if (declared != null && actual != null && declared != actual) {
                validator.errors += "counts.$countName: dichiarati $declared ma la sezione $section ne contiene $actual"
            }
        }
        cross("dailyValues", "daily", arraySize(root, "daily"))
        cross("meals", "meals", arraySize(root, "meals"))
        cross("plans", "plans", arraySize(root, "plans"))
        cross("sessions", "sessions", arraySize(root, "sessions"))
        val mealsArr = root["meals"] as? JsonValue.Arr
        val declaredItems = intField(counts, "items")
        if (mealsArr != null && declaredItems != null) {
            val actualItems = mealsArr.items.sumOf { meal ->
                ((meal as? JsonValue.Obj)?.get("items") as? JsonValue.Arr)?.items?.size ?: 0
            }
            if (declaredItems != actualItems) {
                validator.errors += "counts.items: dichiarate $declaredItems ma i pasti ne contengono $actualItems"
            }
        }
    }

    val valid = validator.errors.isEmpty()
    val statusText = when {
        !valid ->
            "Documento NON conforme allo schema $BACKUP_SCHEMA_NAME v$BACKUP_SCHEMA_VERSION: ${validator.errors.size} errori dichiarati; l'integrita' del checksum resta da verificare con la verifica backup"
        validator.unknownFields > 0 ->
            "Documento conforme allo schema $BACKUP_SCHEMA_NAME v$BACKUP_SCHEMA_VERSION (${validator.checkedRecords} record controllati) con ${validator.unknownFields} campi non dichiarati nello schema v1, segnalati e mai trattati come noti; l'integrita' del checksum resta da verificare con la verifica backup"
        else ->
            "Documento conforme allo schema $BACKUP_SCHEMA_NAME v$BACKUP_SCHEMA_VERSION: ${validator.checkedRecords} record controllati, nessun campo sconosciuto; l'integrita' del checksum resta da verificare con la verifica backup"
    }
    return JsonSchemaValidation(valid, validator.errors, validator.unknownFields, validator.checkedRecords, statusText)
}

// ---------- Stato schermata Schema JSON (passo 144) ----------

/**
 * Stato schermata Schema JSON (P1-25): lo schema mostrato e' SOLO
 * il documento deterministico [buildJsonSchemaDocument]; il
 * documento da validare e' SOLO quello DICHIARATO in questa
 * schermata e salvato in locale; la validazione e' derivata dalla
 * logica pura [validateExportAgainstSchema] sul solo documento
 * dichiarato. Nessun documento dichiarato = nessuna validazione
 * eseguita e nessuna conformita' presunta, dichiarato.
 * L'integrita' del checksum resta compito della verifica backup
 * ([verifyExport]), mai presunta da questa schermata.
 */
data class JsonSchemaUiState(
    /** Documento schema deterministico dichiarato v1, sempre lo stesso testo. */
    val schemaDocument: String,
    /** Documento DICHIARATO in schermata da validare, testo esatto mai corretto; vuoto = nessuno dichiarato. */
    val declaredDocument: String,
    /** Validazione derivata dal solo documento dichiarato; null se nessun documento e' dichiarato. */
    val validation: JsonSchemaValidation?,
    val savedMessage: String? = null,
) {
    val hasDeclaredDocument: Boolean get() = declaredDocument.isNotBlank()
    val statusText: String
        get() = validation?.statusText
            ?: "Nessun documento dichiarato: nessuna validazione strutturale eseguita e nessuna conformita' allo schema presunta; lo schema dichiarato e' $BACKUP_SCHEMA_NAME v$BACKUP_SCHEMA_VERSION per il formato $BACKUP_FORMAT v$BACKUP_VERSION"
}

/** Stato schermata dal solo documento dichiarato: nessun documento inventato, validazione mai presunta senza documento. */
fun buildJsonSchemaUiState(declaredDocument: String): JsonSchemaUiState =
    JsonSchemaUiState(
        schemaDocument = buildJsonSchemaDocument(),
        declaredDocument = declaredDocument,
        validation = if (declaredDocument.isBlank()) null else validateExportAgainstSchema(declaredDocument),
    )

data class JsonSchemaSetResult(
    val document: String,
    val reason: String?,
)

/**
 * Dichiara il documento da validare: testo vuoto (o di soli spazi)
 * = rifiuto dichiarato senza modifiche, mai un documento vuoto
 * salvato come dichiarato; il testo accettato e' conservato
 * ESATTO, mai corretto, formattato o interpretato prima della
 * validazione — un documento non conforme viene salvato e la
 * validazione ne dichiara gli errori, mai nascosti.
 */
fun setJsonSchemaDeclaredDocument(current: String, text: String): JsonSchemaSetResult {
    if (text.isBlank()) {
        return JsonSchemaSetResult(current, "Documento vuoto: dichiarazione rifiutata, nessun documento vuoto viene salvato come dichiarato")
    }
    return JsonSchemaSetResult(text, null)
}

/** Rimuove il documento dichiarato: nessun documento presente = rifiuto dichiarato, nessuna modifica. */
fun clearJsonSchemaDeclaredDocument(current: String): JsonSchemaSetResult {
    if (current.isBlank()) {
        return JsonSchemaSetResult(current, "Nessun documento dichiarato presente: rimozione rifiutata")
    }
    return JsonSchemaSetResult("", null)
}

interface JsonSchemaStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Salvataggio: persiste il solo documento dichiarato (testo esatto) e restituisce lo stato schermata aggiornato. */
fun persistJsonSchemaData(
    store: JsonSchemaStore,
    declaredDocument: String,
    message: String = "Documento dichiarato salvato su questo dispositivo",
): JsonSchemaUiState {
    store.writeRaw(declaredDocument)
    return buildJsonSchemaUiState(declaredDocument).copy(savedMessage = message)
}

/**
 * Lettura del documento dichiarato persistito: il testo salvato E'
 * il documento, restituito esatto e mai corretto; assente = nessun
 * documento dichiarato (stringa vuota), mai un documento inventato.
 */
fun parseJsonSchemaDeclaredDocument(text: String?): String = text ?: ""
