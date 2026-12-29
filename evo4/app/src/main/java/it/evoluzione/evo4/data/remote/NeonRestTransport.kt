package it.evoluzione.evo4.data.remote

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Trasporto client via PostgREST del progetto Supabase `evoluzione-database`
 * (ref vpbifqqenekvhgbdeaow, schema `evoluzione`): logica PURA di costruzione
 * richieste e parsing risposte, nessuna dipendenza Android/rete.
 *
 * La chiave per-progetto NON e' nel codice: arriva in [NeonRestConfig]
 * a runtime (setup `custom.supabase-evo`, ancora in sospeso). Senza chiave
 * [NeonRestRequests.build] rifiuta la richiesta e il trasporto non
 * viene usato: MainActivity resta su NotConnectedRemoteDataSource finche'
 * Nicola non completa il setup. Mai chiavi inventate o nel sorgente.
 *
 * L'HTTP vero e' iniettato con [HttpGet]: su Android sara' un client
 * (HttpURLConnection/OkHttp), nei test host un falso con risposte reali.
 * Le tre letture rispecchiano le query canoniche di [RemoteQueries]:
 * daily del giorno con codice parametro, pasti del giorno con voci,
 * change_log oltre il watermark in ordine di id.
 */
data class NeonRestConfig(
    // Lotto 490 (migrazione Neon): la Data API Neon e' l'endpoint
    // PostgREST di default; costruzione URL e parsing invariati.
    val baseUrl: String = NEON_DATA_API_URL,
    val schema: String = "evoluzione",
    val apiKey: String = "",
    /**
     * JWT dell'utente autenticato Neon Auth (lotto 490): la Data API
     * Neon non usa la chiave anon (ruolo anonymous senza grant,
     * verificato dalla linea Migrazione); con [bearerToken] presente
     * l'header apikey NON viene inviato e vale solo il JWT (ruolo
     * authenticated, RLS). Senza JWT resta la chiave storica.
     */
    val bearerToken: String = "",
) {
    /** Collegato solo con una credenziale presente: senza, nessuna richiesta parte. */
    val isConfigured: Boolean get() = apiKey.isNotBlank() || bearerToken.isNotBlank()

    /** True se l'endpoint e' la Data API Neon (niente header apikey). */
    val isNeon: Boolean get() = baseUrl.contains("neon.tech")
}

data class RestRequest(val url: String, val headers: Map<String, String>)

/** Esegue una GET e ritorna il corpo testuale; implementazione iniettata. */
fun interface HttpGet {
    suspend fun get(url: String, headers: Map<String, String>): String
}

object NeonRestRequests {
    private fun headers(config: NeonRestConfig): Map<String, String> {
        require(config.isConfigured) { "Credenziale assente: trasporto non collegato" }
        val bearer = config.bearerToken.ifBlank { config.apiKey }
        val headers = linkedMapOf<String, String>()
        // Su Neon l'apikey non esiste: con JWT utente si invia solo il Bearer.
        if (!config.isNeon || config.bearerToken.isBlank()) {
            if (config.apiKey.isNotBlank()) headers["apikey"] = config.apiKey
        }
        headers["Authorization"] = "Bearer $bearer"
        headers["Accept"] = "application/json"
        headers["Accept-Profile"] = config.schema
        return headers
    }

    private fun base(config: NeonRestConfig): String = config.baseUrl.trimEnd('/')

    /** Data ISO semplice: nessun encoding necessario per yyyy-MM-dd e interi. */
    private fun requireIsoDate(date: String) {
        require(date.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Data non ISO: $date" }
    }

    fun dailyByDate(config: NeonRestConfig, recordDate: String): RestRequest {
        requireIsoDate(recordDate)
        val select = "record_date,value_numeric,unit,source,parameters!inner(code)"
        val url = "${base(config)}/daily_values?select=$select" +
            "&record_date=eq.$recordDate&order=record_date"
        return RestRequest(url, headers(config))
    }

    fun mealsByDate(config: NeonRestConfig, mealDate: String): RestRequest {
        requireIsoDate(mealDate)
        val select = "id,meal_date,meal_type,source,notes,external_request_id,created_at," +
            "food_items(food_name,quantity,quantity_unit,calories_kcal,protein_g," +
            "carbohydrate_g,fat_g,fiber_g,brand)"
        val url = "${base(config)}/food_meals?select=$select" +
            "&meal_date=eq.$mealDate&order=meal_type"
        return RestRequest(url, headers(config))
    }

    /**
     * Storico pasti completo per il catalogo alimenti (passo 361): nessuna
     * data, ordine per data/tipo, tetto [limit] pasti dichiarato.
     */
    fun mealsHistory(config: NeonRestConfig, limit: Int = 500): RestRequest {
        require(limit in 1..2000) { "Limite storico pasti fuori range: $limit" }
        val select = "id,meal_date,meal_type,source,notes,external_request_id,created_at," +
            "food_items(food_name,quantity,quantity_unit,calories_kcal,protein_g," +
            "carbohydrate_g,fat_g,fiber_g,brand)"
        val url = "${base(config)}/food_meals?select=$select" +
            "&order=meal_date,meal_type&limit=$limit"
        return RestRequest(url, headers(config))
    }

    /**
     * Una pagina dello storico pasti (passo 365): stessa selezione e stesso
     * ordine di [mealsHistory], con limit/offset PostgREST espliciti.
     */
    fun mealsHistoryPage(config: NeonRestConfig, limit: Int, offset: Int): RestRequest {
        require(limit in 1..100) { "Limite pagina storico fuori range: $limit" }
        require(offset >= 0) { "Offset pagina storico negativo: $offset" }
        val select = "id,meal_date,meal_type,source,notes,external_request_id,created_at," +
            "food_items(food_name,quantity,quantity_unit,calories_kcal,protein_g," +
            "carbohydrate_g,fat_g,fiber_g,brand)"
        val url = "${base(config)}/food_meals?select=$select" +
            "&order=meal_date,meal_type&limit=$limit&offset=$offset"
        return RestRequest(url, headers(config))
    }

    /**
     * Database alimenti verificato (lotto 867, E67-b): nessuna data,
     * ordine per nome, tetto [limit] dichiarato. I valori alla fonte
     * sono per 100 g (voce USDA yogurt 61 kcal/100 g, verificata).
     */
    fun verifiedFoods(config: NeonRestConfig, limit: Int = 500): RestRequest {
        require(limit in 1..2000) { "Limite food_database fuori range: $limit" }
        val select = "name,brand,barcode,calories_kcal,protein_g,carbohydrate_g,fat_g,fiber_g"
        val url = "${base(config)}/food_database?select=$select" +
            "&order=name&limit=$limit"
        return RestRequest(url, headers(config))
    }

    fun changeLogAfter(config: NeonRestConfig, watermark: Watermark, limit: Int = 500): RestRequest {
        require(limit in 1..5000) { "Limite change_log fuori range: $limit" }
        val select = "id,changed_at,table_name,operation,row_id"
        val url = "${base(config)}/change_log?select=$select" +
            "&id=gt.${watermark.lastId}&order=id&limit=$limit"
        return RestRequest(url, headers(config))
    }
}

/** Parsing delle risposte PostgREST nei modelli locali. Campi assenti/null restano null: mai valori inventati. */
object NeonRestParsing {

    fun dailyValues(json: String): List<DailyValueRecord> {
        val rows = MiniJson.parse(json) as? List<*> ?: throw IllegalArgumentException("Risposta daily non e' un array")
        return rows.map { raw ->
            val row = raw as? Map<*, *> ?: throw IllegalArgumentException("Riga daily non e' un oggetto")
            val params = row["parameters"] as? Map<*, *>
                ?: throw IllegalArgumentException("Riga daily senza parameters annidato")
            DailyValueRecord(
                parameterCode = params.str("code") ?: throw IllegalArgumentException("Riga daily senza parameters.code"),
                recordDate = row.str("record_date") ?: throw IllegalArgumentException("Riga daily senza record_date"),
                valueNumeric = row.num("value_numeric"),
                unit = row.str("unit"),
                source = row.str("source") ?: throw IllegalArgumentException("Riga daily senza source"),
            )
        }
    }

    fun foodMeals(json: String): List<FoodMealRecord> {
        val rows = MiniJson.parse(json) as? List<*> ?: throw IllegalArgumentException("Risposta pasti non e' un array")
        return rows.map { raw ->
            val row = raw as? Map<*, *> ?: throw IllegalArgumentException("Riga pasto non e' un oggetto")
            val itemsRaw = row["food_items"] as? List<*> ?: emptyList<Any?>()
            val items = itemsRaw.map { itemRaw ->
                val item = itemRaw as? Map<*, *> ?: throw IllegalArgumentException("Voce pasto non e' un oggetto")
                FoodItemRecord(
                    foodName = item.str("food_name") ?: throw IllegalArgumentException("Voce senza food_name"),
                    quantity = item.num("quantity"),
                    quantityUnit = item.str("quantity_unit"),
                    caloriesKcal = item.num("calories_kcal"),
                    proteinG = item.num("protein_g"),
                    carbohydrateG = item.num("carbohydrate_g"),
                    fatG = item.num("fat_g"),
                    fiberG = item.num("fiber_g"),
                    brand = item.str("brand"),
                )
            }
            FoodMealRecord(
                backendId = row.str("id") ?: throw IllegalArgumentException("Pasto senza id"),
                mealDate = row.str("meal_date") ?: throw IllegalArgumentException("Pasto senza meal_date"),
                mealType = row.str("meal_type") ?: throw IllegalArgumentException("Pasto senza meal_type"),
                source = row.str("source") ?: throw IllegalArgumentException("Pasto senza source"),
                notes = row.str("notes"),
                externalRequestId = row.str("external_request_id"),
                createdAt = row.str("created_at"),
                items = items,
            )
        }
    }

    /**
     * Righe food_database -> voci per 100 g: quantity fissata a
     * 100.0 «g» perche' i valori alla fonte sono per 100 g. Nome
     * assente = riga rifiutata (errore dichiarato); kcal/macro
     * assenti restano null, mai inventati.
     */
    fun verifiedFoods(json: String): List<FoodItemRecord> {
        val rows = MiniJson.parse(json) as? List<*> ?: throw IllegalArgumentException("Risposta food_database non e' un array")
        return rows.map { raw ->
            val row = raw as? Map<*, *> ?: throw IllegalArgumentException("Riga food_database non e' un oggetto")
            FoodItemRecord(
                foodName = row.str("name") ?: throw IllegalArgumentException("Riga food_database senza name"),
                quantity = 100.0, quantityUnit = "g",
                caloriesKcal = row.num("calories_kcal"),
                proteinG = row.num("protein_g"),
                carbohydrateG = row.num("carbohydrate_g"),
                fatG = row.num("fat_g"),
                fiberG = row.num("fiber_g"),
                brand = row.str("brand"),
            )
        }
    }

    fun changeLog(json: String): List<ChangeLogEntry> {
        val rows = MiniJson.parse(json) as? List<*> ?: throw IllegalArgumentException("Risposta change_log non e' un array")
        return rows.map { raw ->
            val row = raw as? Map<*, *> ?: throw IllegalArgumentException("Riga change_log non e' un oggetto")
            ChangeLogEntry(
                id = row.num("id")?.toLong() ?: throw IllegalArgumentException("change_log senza id"),
                changedAt = row.str("changed_at") ?: "",
                tableName = row.str("table_name") ?: throw IllegalArgumentException("change_log senza table_name"),
                operation = row.str("operation") ?: throw IllegalArgumentException("change_log senza operation"),
                rowId = row.str("row_id"),
            )
        }.sortedBy { it.id }
    }

    private fun Map<*, *>.str(key: String): String? = this[key] as? String
    private fun Map<*, *>.num(key: String): Double? = (this[key] as? Number)?.toDouble()
}

/** Trasporto completo: costruisce la richiesta, la esegue via [http], parsa la risposta. */
class NeonRestTransport(
    private val config: NeonRestConfig,
    private val http: HttpGet,
) : RemoteDataSource {
    override suspend fun fetchDailyValues(recordDate: String): List<DailyValueRecord> {
        val req = NeonRestRequests.dailyByDate(config, recordDate)
        return NeonRestParsing.dailyValues(http.get(req.url, req.headers))
    }

    override suspend fun fetchFoodMeals(mealDate: String): List<FoodMealRecord> {
        val req = NeonRestRequests.mealsByDate(config, mealDate)
        return NeonRestParsing.foodMeals(http.get(req.url, req.headers))
    }

    override suspend fun fetchAllFoodMeals(limit: Int): List<FoodMealRecord> {
        val req = NeonRestRequests.mealsHistory(config, limit)
        return NeonRestParsing.foodMeals(http.get(req.url, req.headers))
    }

    override suspend fun fetchFoodMealsPage(limit: Int, offset: Int): List<FoodMealRecord> {
        val req = NeonRestRequests.mealsHistoryPage(config, limit, offset)
        return NeonRestParsing.foodMeals(http.get(req.url, req.headers))
    }

    override suspend fun fetchChangeLogAfter(watermark: Watermark, limit: Int): List<ChangeLogEntry> {
        val req = NeonRestRequests.changeLogAfter(config, watermark, limit)
        return NeonRestParsing.changeLog(http.get(req.url, req.headers))
    }

    override suspend fun fetchVerifiedFoods(limit: Int): List<FoodItemRecord> {
        val req = NeonRestRequests.verifiedFoods(config, limit)
        return NeonRestParsing.verifiedFoods(http.get(req.url, req.headers))
    }
}

// --- Mini parser JSON (stesso pattern di BackupImportLogic, nessuna dipendenza) ---

private object MiniJson {
    fun parse(text: String): Any? {
        val p = Parser(text)
        val v = p.parseValue()
        p.skipWs()
        if (!p.atEnd()) throw IllegalArgumentException("JSON: contenuto extra")
        return v
    }

    private class Parser(private val text: String) {
        private var pos = 0
        fun atEnd(): Boolean = pos >= text.length
        fun skipWs() { while (pos < text.length && text[pos].isWhitespace()) pos++ }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= text.length) throw IllegalArgumentException("JSON: fine inattesa")
            return when (text[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { expect("true"); true }
                'f' -> { expect("false"); false }
                'n' -> { expect("null"); null }
                else -> parseNumber()
            }
        }

        private fun expect(lit: String) {
            if (!text.startsWith(lit, pos)) throw IllegalArgumentException("JSON: atteso $lit")
            pos += lit.length
        }

        private fun parseObject(): Map<String, Any?> {
            pos++
            val out = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < text.length && text[pos] == '}') { pos++; return out }
            while (true) {
                skipWs()
                if (pos >= text.length || text[pos] != '"') throw IllegalArgumentException("JSON: attesa chiave")
                val key = parseString()
                skipWs()
                if (pos >= text.length || text[pos] != ':') throw IllegalArgumentException("JSON: atteso ':'")
                pos++
                out[key] = parseValue()
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("JSON: oggetto non chiuso")
                when (text[pos]) {
                    ',' -> pos++
                    '}' -> { pos++; return out }
                    else -> throw IllegalArgumentException("JSON: atteso ',' o '}'")
                }
            }
        }

        private fun parseArray(): List<Any?> {
            pos++
            val out = ArrayList<Any?>()
            skipWs()
            if (pos < text.length && text[pos] == ']') { pos++; return out }
            while (true) {
                out.add(parseValue())
                skipWs()
                if (pos >= text.length) throw IllegalArgumentException("JSON: array non chiuso")
                when (text[pos]) {
                    ',' -> pos++
                    ']' -> { pos++; return out }
                    else -> throw IllegalArgumentException("JSON: atteso ',' o ']'")
                }
            }
        }

        private fun parseString(): String {
            pos++ // "
            val sb = StringBuilder()
            while (pos < text.length) {
                val c = text[pos++]
                when (c) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= text.length) throw IllegalArgumentException("JSON: escape incompleto")
                        when (val e = text[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) throw IllegalArgumentException("JSON: escape \\u incompleto")
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> throw IllegalArgumentException("JSON: escape non valido \\$e")
                        }
                    }
                    else -> sb.append(c)
                }
            }
            throw IllegalArgumentException("JSON: stringa non chiusa")
        }

        private fun parseNumber(): Double {
            val start = pos
            if (pos < text.length && text[pos] == '-') pos++
            while (pos < text.length && (text[pos].isDigit() || text[pos] in ".eE+-")) pos++
            if (start == pos) throw IllegalArgumentException("JSON: numero atteso")
            return text.substring(start, pos).toDouble()
        }
    }
}
