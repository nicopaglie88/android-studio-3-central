package it.evoluzione.evo4.data.fitbit

/**
 * Parsing puro dei payload Fitbit Web API v1 -> [FitbitDaySummary]
 * (passo 31: nessuna rete, nessun token, nessun OAuth).
 *
 * Il fetcher server futuro (Edge Function, richiede app Fitbit registrata
 * e consenso OAuth di Nicola) scarichera' i 5 endpoint di [FitbitApiPlan]
 * e passera' qui i corpi JSON: questa logica li assembla nel riassunto
 * giornaliero che [FitbitMapping] gia' mappa sui codici backend.
 *
 * Forme ufficiali lette:
 * - activities: summary.steps, summary.floors, summary.restingHeartRate,
 *   summary.distances[] con activity="totalDistance" (unita' account:
 *   metrica = km, dichiarata in FitbitMapping, mai convertita qui);
 * - sleep: summary.totalMinutesAsleep e summary.stages{deep,light,rem,wake};
 *   sonno "classico" senza stages = solo totale, fasi null mai inventate;
 * - weight: weight[] -> ultima pesata del giorno per orario (time);
 * - spo2: lista, voce del giorno -> value.avg;
 * - hrv: lista, voce del giorno -> value.dailyRmssd.
 *
 * Regole oneste: payload assente (endpoint non arrivato/fallito) =
 * endpoint dichiarato in missingEndpoints e campi null, MAI zero;
 * payload malformato = eccezione dichiarata, mai dati parziali inventati;
 * voce di un altro giorno in spo2/hrv = ignorata, mai attribuita al giorno.
 */
data class FitbitAssembledDay(
    val summary: FitbitDaySummary,
    /** Endpoint del piano senza payload utilizzabile, in ordine di piano. */
    val missingEndpoints: List<String>,
)

object FitbitPayloadParsing {

    private fun Map<*, *>.num(key: String): Double? = this[key] as? Double
    private fun Map<*, *>.long(key: String): Long? = (this[key] as? Double)?.toLong()
    private fun Map<*, *>.str(key: String): String? = this[key] as? String
    private fun Map<*, *>.obj(key: String): Map<*, *>? = this[key] as? Map<*, *>
    private fun Map<*, *>.arr(key: String): List<*>? = this[key] as? List<*>

    private fun rootObject(json: String, what: String): Map<*, *> =
        FitbitMiniJson.parse(json) as? Map<*, *>
            ?: throw IllegalArgumentException("Payload Fitbit $what non e' un oggetto")

    fun activities(json: String): FitbitDaySummaryFields {
        val summary = rootObject(json, "activities").obj("summary")
            ?: throw IllegalArgumentException("Payload Fitbit activities senza summary")
        val totalDistance = summary.arr("distances")
            ?.firstOrNull { (it as? Map<*, *>)?.str("activity") == "totalDistance" }
            ?.let { (it as Map<*, *>).num("distance") }
        return FitbitDaySummaryFields(
            steps = summary.long("steps"),
            distanceKm = totalDistance,
            floors = summary.long("floors"),
            restingHrBpm = summary.long("restingHeartRate"),
        )
    }

    fun sleep(json: String): FitbitDaySummaryFields {
        val summary = rootObject(json, "sleep").obj("summary")
            ?: throw IllegalArgumentException("Payload Fitbit sleep senza summary")
        val stages = summary.obj("stages")
        return FitbitDaySummaryFields(
            sleepTotalMin = summary.long("totalMinutesAsleep"),
            sleepDeepMin = stages?.long("deep"),
            sleepLightMin = stages?.long("light"),
            sleepRemMin = stages?.long("rem"),
            sleepWakeMin = stages?.long("wake"),
        )
    }

    fun weight(json: String): FitbitDaySummaryFields {
        val entries = rootObject(json, "weight").arr("weight") ?: emptyList<Any?>()
        val last = entries.filterIsInstance<Map<*, *>>()
            .maxByOrNull { it.str("time") ?: "" }
        return FitbitDaySummaryFields(weightKg = last?.num("weight"))
    }

    fun spo2(json: String, dateIso: String): FitbitDaySummaryFields {
        val rows = FitbitMiniJson.parse(json) as? List<*>
            ?: throw IllegalArgumentException("Payload Fitbit spo2 non e' una lista")
        val row = rows.filterIsInstance<Map<*, *>>()
            .firstOrNull { (it.str("dateTime") ?: "").startsWith(dateIso) }
        return FitbitDaySummaryFields(spo2AvgPercent = row?.obj("value")?.num("avg"))
    }

    fun hrv(json: String, dateIso: String): FitbitDaySummaryFields {
        val rows = FitbitMiniJson.parse(json) as? List<*>
            ?: throw IllegalArgumentException("Payload Fitbit hrv non e' una lista")
        val row = rows.filterIsInstance<Map<*, *>>()
            .firstOrNull { (it.str("dateTime") ?: "").startsWith(dateIso) }
        return FitbitDaySummaryFields(hrvDailyRmssdMs = row?.obj("value")?.num("dailyRmssd"))
    }

    /**
     * Assembla il giorno dai payload per-endpoint (chiave = percorso di
     * [FitbitApiPlan.endpointsFor]). Data non ISO = rifiuto. Endpoint
     * assente dalla mappa = dichiarato mancante, campi null.
     */
    fun assemble(dateIso: String, payloadsByEndpoint: Map<String, String>): FitbitAssembledDay {
        require(FitbitMapping.isIsoDate(dateIso)) { "Data non ISO: $dateIso" }
        val endpoints = FitbitApiPlan.endpointsFor(dateIso)
        val missing = mutableListOf<String>()
        fun payload(index: Int): String? {
            val body = payloadsByEndpoint[endpoints[index]]
            if (body == null) missing += endpoints[index]
            return body
        }
        val a = payload(0)?.let { activities(it) } ?: FitbitDaySummaryFields()
        val s = payload(1)?.let { sleep(it) } ?: FitbitDaySummaryFields()
        val w = payload(2)?.let { weight(it) } ?: FitbitDaySummaryFields()
        val o = payload(3)?.let { spo2(it, dateIso) } ?: FitbitDaySummaryFields()
        val h = payload(4)?.let { hrv(it, dateIso) } ?: FitbitDaySummaryFields()
        return FitbitAssembledDay(
            summary = FitbitDaySummary(
                recordDate = dateIso,
                steps = a.steps, distanceKm = a.distanceKm, floors = a.floors,
                restingHrBpm = a.restingHrBpm,
                sleepTotalMin = s.sleepTotalMin, sleepDeepMin = s.sleepDeepMin,
                sleepLightMin = s.sleepLightMin, sleepRemMin = s.sleepRemMin,
                sleepWakeMin = s.sleepWakeMin,
                weightKg = w.weightKg, spo2AvgPercent = o.spo2AvgPercent,
                hrvDailyRmssdMs = h.hrvDailyRmssdMs,
            ),
            missingEndpoints = missing,
        )
    }
}

/** Campi parziali da un singolo endpoint; null = endpoint senza quel dato. */
data class FitbitDaySummaryFields(
    val steps: Long? = null,
    val distanceKm: Double? = null,
    val floors: Long? = null,
    val restingHrBpm: Long? = null,
    val sleepTotalMin: Long? = null,
    val sleepDeepMin: Long? = null,
    val sleepLightMin: Long? = null,
    val sleepRemMin: Long? = null,
    val sleepWakeMin: Long? = null,
    val weightKg: Double? = null,
    val spo2AvgPercent: Double? = null,
    val hrvDailyRmssdMs: Double? = null,
)

// --- Mini parser JSON (stesso pattern di SupabaseRestTransport, nessuna dipendenza) ---

private object FitbitMiniJson {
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
            pos++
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
                            'f' -> sb.append('\u000C')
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
