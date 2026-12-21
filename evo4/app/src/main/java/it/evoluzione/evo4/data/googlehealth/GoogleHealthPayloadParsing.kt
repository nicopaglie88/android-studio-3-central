package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.fitbit.FitbitMapping
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Parsing puro dei payload Google Health API v4 -> [GoogleHealthDaySummary]
 * (passo 236: nessuna rete, nessun token, nessun OAuth qui).
 *
 * Il fetcher server (Supabase Edge Function, passi 241-242) scarica
 * con [GoogleHealthApiPlan] le risposte `list` dei tipi dato (e le
 * risposte `dailyRollUp` per i tipi rollup-only), archivia i corpi
 * GREZZI su Supabase e passa qui le pagine: questa logica li assembla
 * nel riassunto giornaliero che [GoogleHealthMapping] mappa sui codici
 * backend. Elaborazione EVO separata e ricalcolabile dai grezzi.
 *
 * Forme ufficiali lette (verificate il 2026-12-21 sul riferimento REST
 * v4 developers.google.com/health/reference/rest/v4/users.dataTypes.dataPoints):
 * - risposta list: { "dataPoints": [ DataPoint ], "nextPageToken": ... };
 *   DataPoint ha UN solo campo tipo valorizzato (unione esclusiva);
 * - steps: { interval, count } con count int64 serializzato come
 *   STRINGA; distance: { interval, millimeters } int64 stringa -> km;
 * - floors e' ROLLUP-ONLY (passo 242/243): niente list; la risposta
 *   dailyRollUp e' { "rollupDataPoints": [ DailyRollupDataPoint ],
 *   "nextPageToken" } con DailyRollupDataPoint = { civilStartTime
 *   { date, time }, civilEndTime, floors { countSum int64 STRINGA } }
 *   (forma verificata il 2026-12-21 sulla pagina ufficiale del metodo
 *   dailyRollUp e su FloorsRollupValue: countSum = «Sum of the floors
 *   count» della finestra civile);
 * - interval/session: startTime/endTime RFC 3339 (Z) + startUtcOffset/
 *   endUtcOffset in secondi ("3600s") + civilStartTime/civilEndTime
 *   { date: {year, month, day}, time } in tempo civile dell'utente;
 * - weight: { sampleTime { physicalTime, utcOffset, civilTime },
 *   weightGrams } numero in grammi -> kg, ultima pesata del giorno;
 * - daily-resting-heart-rate: { date, beatsPerMinute } int64 stringa;
 * - daily-heart-rate-variability: { date,
 *   averageHeartRateVariabilityMilliseconds } numero (RMSSD medio);
 * - daily-oxygen-saturation: { date, averagePercentage } numero;
 * - sleep: { interval, stages[], metadata { mainSleep, nap },
 *   summary { minutesAsleep, minutesAwake, stagesSummary[{type, minutes}] } }
 *   con tipi fase AWAKE/LIGHT/DEEP/REM/ASLEEP/RESTLESS.
 *
 * Regole oneste:
 * - attribuzione al giorno SEMPRE in tempo civile (civilStartTime/
 *   civilTime; ripiego: istante + offset dichiarato nel payload), mai
 *   UTC grezzo: un punto delle 00:30 locali non finisce nel giorno prima;
 * - steps/distanza giornalieri = somma EVO dei punti intraday del
 *   giorno civile (i grezzi restano la fonte, non i rollup Google);
 * - piani (floors) = UNICA eccezione dichiarata: Google non espone
 *   punti grezzi per floors, il valore giornaliero e' il countSum del
 *   DailyRollupDataPoint di quel giorno civile (aggregato Google,
 *   archiviato tale e quale dal fetcher); duplicati identici dello
 *   stesso giorno (stesso punto ri-archiviato) contano UNA volta,
 *   valori in conflitto per lo stesso giorno = eccezione dichiarata,
 *   mai una somma che raddoppierebbe il totale;
 * - sonno: giorno = data civile di FINE sessione (stessa convenzione
 *   Health Connect: la notte appartiene al giorno in cui ci si sveglia);
 *   tra le sessioni che finiscono nel giorno si usano quelle marcate
 *   mainSleep; se nessuna e' marcata, la piu' lunga per minutesAsleep —
 *   i pisolini (nap) non gonfiano mai il sonno principale in silenzio;
 *   fasi dal summary ufficiale; summary assente = fasi calcolate dai
 *   segmenti stages (durate reali), totale = somma fasi non-AWAKE;
 *   fasi ASLEEP/RESTLESS del sonno «classico» non hanno codici fase
 *   backend: contano nel totale via minutesAsleep, mai spacciate per
 *   light/deep/rem;
 * - tipo dato assente dalla mappa (fetcher non l'ha scaricato) =
 *   dichiarato in missingDataTypes e campi null, MAI zero;
 * - payload malformato = eccezione dichiarata, mai dati parziali inventati;
 * - punti di altri giorni = ignorati, mai attribuiti al giorno.
 */
data class GoogleHealthAssembledDay(
    val summary: GoogleHealthDaySummary,
    /** Tipi dato del piano senza payload utilizzabile, in ordine di piano. */
    val missingDataTypes: List<String>,
)

object GoogleHealthPayloadParsing {

    private fun Map<*, *>.num(key: String): Double? = this[key] as? Double
    private fun Map<*, *>.str(key: String): String? = this[key] as? String
    private fun Map<*, *>.bool(key: String): Boolean? = this[key] as? Boolean
    private fun Map<*, *>.obj(key: String): Map<*, *>? = this[key] as? Map<*, *>
    private fun Map<*, *>.arr(key: String): List<*>? = this[key] as? List<*>

    /** int64 Google: serializzato come stringa JSON; accettato anche come numero, mai indovinato. */
    private fun Map<*, *>.int64(key: String): Long? =
        (this[key] as? String)?.toLongOrNull() ?: (this[key] as? Double)?.toLong()

    private fun rootObject(json: String, what: String): Map<*, *> =
        GoogleHealthMiniJson.parse(json) as? Map<*, *>
            ?: throw IllegalArgumentException("Payload Google Health $what non e' un oggetto")

    /** Tutte le pagine list di un tipo -> i suoi DataPoint (oggetti) in ordine. */
    fun dataPoints(pages: List<String>, dataType: String): List<Map<*, *>> =
        pages.flatMap { page ->
            val root = rootObject(page, dataType)
            (root.arr("dataPoints") ?: emptyList<Any?>()).filterIsInstance<Map<*, *>>()
        }

    /** Tutte le pagine dailyRollUp di un tipo -> i suoi DailyRollupDataPoint in ordine. */
    fun rollupDataPoints(pages: List<String>, dataType: String): List<Map<*, *>> =
        pages.flatMap { page ->
            val root = rootObject(page, dataType)
            (root.arr("rollupDataPoints") ?: emptyList<Any?>()).filterIsInstance<Map<*, *>>()
        }

    private fun isoDate(year: Double?, month: Double?, day: Double?): String? {
        if (year == null || month == null || day == null) return null
        val y = year.toInt(); val m = month.toInt(); val d = day.toInt()
        if (y !in 1..9999 || m !in 1..12 || d !in 1..31) return null
        return "%04d-%02d-%02d".format(y, m, d)
    }

    private fun dateObj(obj: Map<*, *>?): String? =
        obj?.let { isoDate(it.num("year"), it.num("month"), it.num("day")) }

    private fun instant(text: String?): Instant? {
        if (text == null) return null
        return runCatching { Instant.parse(text) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(text).toInstant() }.getOrNull()
    }

    private fun offsetSeconds(text: String?): Long? =
        text?.removeSuffix("s")?.toDoubleOrNull()?.toLong()

    /**
     * Data civile di un intervallo/campione: prima la data civile
     * dichiarata (civilStartTime/civilTime), ripiego istante fisico +
     * offset dichiarato. Mai la data UTC grezza.
     */
    private fun civilDateOf(container: Map<*, *>, civilKey: String, timeKey: String, offsetKey: String): String? {
        dateObj(container.obj(civilKey)?.obj("date"))?.let { return it }
        val inst = instant(container.str(timeKey)) ?: return null
        val off = offsetSeconds(container.str(offsetKey)) ?: 0L
        return LocalDate.ofInstant(inst, ZoneOffset.ofTotalSeconds(off.toInt())).toString()
    }

    private fun intervalStartDate(point: Map<*, *>): String? =
        point.obj("interval")?.let { civilDateOf(it, "civilStartTime", "startTime", "startUtcOffset") }

    private fun intervalEndDate(point: Map<*, *>): String? =
        point.obj("interval")?.let { civilDateOf(it, "civilEndTime", "endTime", "endUtcOffset") }

    /** Somma int64 dei punti intervallo che INIZIANO nel giorno civile dato. */
    private fun sumIntervalField(points: List<Map<*, *>>, field: String, valueKey: String, dateIso: String): Long? {
        var total = 0L; var found = false
        for (p in points) {
            val body = p.obj(field) ?: continue
            if (intervalStartDate(body) != dateIso) continue
            val v = body.int64(valueKey) ?: continue
            total += v; found = true
        }
        return if (found) total else null
    }

    fun steps(points: List<Map<*, *>>, dateIso: String): Long? =
        sumIntervalField(points, "steps", "count", dateIso)

    /**
     * Piani del giorno dai DailyRollupDataPoint (passo 243): il punto
     * del giorno civile [dateIso] (data da civilStartTime.date, mai
     * UTC) porta floors.countSum int64-stringa, totale Google della
     * finestra di 1 giorno. Duplicati identici = stesso punto
     * ri-archiviato, contano una volta; due valori DIVERSI per lo
     * stesso giorno = conflitto dichiarato (eccezione), mai sommati.
     * Punto senza campo floors (altro tipo rollup, es. totalCalories)
     * = ignorato: total-calories resta non mappato.
     */
    fun floors(points: List<Map<*, *>>, dateIso: String): Long? {
        var value: Long? = null
        for (p in points) {
            if (dateObj(p.obj("civilStartTime")?.obj("date")) != dateIso) continue
            val v = p.obj("floors")?.int64("countSum") ?: continue
            if (value != null && value != v) {
                throw IllegalArgumentException(
                    "Rollup floors in conflitto per $dateIso: $value vs $v"
                )
            }
            value = v
        }
        return value
    }

    /** Millimetri int64 sommati nel giorno -> km (conversione dichiarata, unica). */
    fun distanceKm(points: List<Map<*, *>>, dateIso: String): Double? =
        sumIntervalField(points, "distance", "millimeters", dateIso)?.let { it / 1_000_000.0 }

    /** Ultima pesata del giorno civile per istante fisico; grammi -> kg. */
    fun weightKg(points: List<Map<*, *>>, dateIso: String): Double? {
        var best: Instant? = null; var bestKg: Double? = null
        for (p in points) {
            val body = p.obj("weight") ?: continue
            val sample = body.obj("sampleTime") ?: continue
            if (civilDateOf(sample, "civilTime", "physicalTime", "utcOffset") != dateIso) continue
            val grams = body.num("weightGrams") ?: continue
            val at = instant(sample.str("physicalTime")) ?: Instant.MIN
            if (best == null || at >= best) { best = at; bestKg = grams / 1_000.0 }
        }
        return bestKg
    }

    private fun dailyDate(body: Map<*, *>): String? = dateObj(body.obj("date"))

    fun restingHrBpm(points: List<Map<*, *>>, dateIso: String): Long? =
        points.firstNotNullOfOrNull { p ->
            val body = p.obj("dailyRestingHeartRate") ?: return@firstNotNullOfOrNull null
            if (dailyDate(body) == dateIso) body.int64("beatsPerMinute") else null
        }

    fun spo2AvgPercent(points: List<Map<*, *>>, dateIso: String): Double? =
        points.firstNotNullOfOrNull { p ->
            val body = p.obj("dailyOxygenSaturation") ?: return@firstNotNullOfOrNull null
            if (dailyDate(body) == dateIso) body.num("averagePercentage") else null
        }

    fun hrvDailyRmssdMs(points: List<Map<*, *>>, dateIso: String): Double? =
        points.firstNotNullOfOrNull { p ->
            val body = p.obj("dailyHeartRateVariability") ?: return@firstNotNullOfOrNull null
            if (dailyDate(body) == dateIso) body.num("averageHeartRateVariabilityMilliseconds") else null
        }

    /** Campi sonno di UNA sessione scelta: dal summary ufficiale o, in sua assenza, dai segmenti. */
    private data class SleepFields(
        val totalMin: Long? = null, val deepMin: Long? = null, val lightMin: Long? = null,
        val remMin: Long? = null, val wakeMin: Long? = null,
    )

    private fun stageMinutes(session: Map<*, *>): Map<String, Long> {
        val out = mutableMapOf<String, Long>()
        for (raw in session.arr("stages") ?: emptyList<Any?>()) {
            val stage = raw as? Map<*, *> ?: continue
            val type = stage.str("type") ?: continue
            val start = instant(stage.str("startTime")) ?: continue
            val end = instant(stage.str("endTime")) ?: continue
            val min = Duration.between(start, end).toMinutes()
            if (min > 0) out[type] = (out[type] ?: 0L) + min
        }
        return out
    }

    private fun sleepFieldsOf(sessionBody: Map<*, *>): SleepFields {
        val summary = sessionBody.obj("summary")
        if (summary != null) {
            var deep: Long? = null; var light: Long? = null; var rem: Long? = null
            for (raw in summary.arr("stagesSummary") ?: emptyList<Any?>()) {
                val row = raw as? Map<*, *> ?: continue
                when (row.str("type")) {
                    "DEEP" -> deep = row.int64("minutes")
                    "LIGHT" -> light = row.int64("minutes")
                    "REM" -> rem = row.int64("minutes")
                }
            }
            return SleepFields(
                totalMin = summary.int64("minutesAsleep"),
                deepMin = deep, lightMin = light, remMin = rem,
                wakeMin = summary.int64("minutesAwake"),
            )
        }
        val byStage = stageMinutes(sessionBody)
        val asleep = listOf("LIGHT", "DEEP", "REM", "ASLEEP", "RESTLESS")
            .sumOf { byStage[it] ?: 0L }
        return SleepFields(
            totalMin = if (byStage.isEmpty()) null else asleep,
            deepMin = byStage["DEEP"], lightMin = byStage["LIGHT"], remMin = byStage["REM"],
            wakeMin = byStage["AWAKE"],
        )
    }

    /**
     * Sonno del giorno: sessioni che FINISCONO nel giorno civile; scelte
     * quelle mainSleep, altrimenti la piu' lunga. Piu' sessioni scelte
     * (non atteso) = campi sommati, mai una scelta silenziosa.
     */
    private fun sleep(points: List<Map<*, *>>, dateIso: String): SleepFields {
        val ending = points.mapNotNull { p ->
            val body = p.obj("sleep") ?: return@mapNotNull null
            if (intervalEndDate(body) == dateIso) body else null
        }
        if (ending.isEmpty()) return SleepFields()
        val main = ending.filter { it.obj("metadata")?.bool("mainSleep") == true }
        val chosen = when {
            main.isNotEmpty() -> main
            else -> listOf(ending.maxByOrNull { sleepFieldsOf(it).totalMin ?: Long.MIN_VALUE } ?: return SleepFields())
        }
        val fields = chosen.map { sleepFieldsOf(it) }
        fun sum(f: (SleepFields) -> Long?): Long? =
            fields.mapNotNull(f).takeIf { it.isNotEmpty() }?.sum()
        return SleepFields(
            totalMin = sum { it.totalMin }, deepMin = sum { it.deepMin },
            lightMin = sum { it.lightMin }, remMin = sum { it.remMin }, wakeMin = sum { it.wakeMin },
        )
    }

    /**
     * Assembla il giorno dalle pagine per tipo dato (chiave = tipo di
     * [GoogleHealthApiPlan.DATA_TYPES]). Data non ISO = rifiuto. Tipo
     * assente o senza pagine = dichiarato mancante, campi null.
     */
    fun assemble(dateIso: String, pagesByDataType: Map<String, List<String>>): GoogleHealthAssembledDay {
        require(FitbitMapping.isIsoDate(dateIso)) { "Data non ISO: $dateIso" }
        val missing = mutableListOf<String>()
        fun points(dataType: String): List<Map<*, *>> {
            val pages = pagesByDataType[dataType]
            if (pages.isNullOrEmpty()) { missing += dataType; return emptyList() }
            return dataPoints(pages, dataType)
        }
        fun rollupPoints(dataType: String): List<Map<*, *>> {
            val pages = pagesByDataType[dataType]
            if (pages.isNullOrEmpty()) { missing += dataType; return emptyList() }
            return rollupDataPoints(pages, dataType)
        }
        val stepsPts = points("steps")
        val distancePts = points("distance")
        // floors: pagine dailyRollUp (rollupDataPoints), NON list (passo 243).
        val floorsPts = rollupPoints("floors")
        val sleepPts = points("sleep")
        val restingPts = points("daily-resting-heart-rate")
        val weightPts = points("weight")
        val spo2Pts = points("daily-oxygen-saturation")
        val hrvPts = points("daily-heart-rate-variability")
        val s = sleep(sleepPts, dateIso)
        return GoogleHealthAssembledDay(
            summary = GoogleHealthDaySummary(
                recordDate = dateIso,
                steps = steps(stepsPts, dateIso),
                distanceKm = distanceKm(distancePts, dateIso),
                floors = floors(floorsPts, dateIso),
                restingHrBpm = restingHrBpm(restingPts, dateIso),
                sleepTotalMin = s.totalMin, sleepDeepMin = s.deepMin,
                sleepLightMin = s.lightMin, sleepRemMin = s.remMin, sleepWakeMin = s.wakeMin,
                weightKg = weightKg(weightPts, dateIso),
                spo2AvgPercent = spo2AvgPercent(spo2Pts, dateIso),
                hrvDailyRmssdMs = hrvDailyRmssdMs(hrvPts, dateIso),
            ),
            missingDataTypes = missing,
        )
    }
}

// --- Mini parser JSON (stesso pattern di FitbitPayloadParsing/SupabaseRestTransport, nessuna dipendenza) ---

private object GoogleHealthMiniJson {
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
                    else -> throw IllegalArgumentException("JSON: atteso ',' o '}'")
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
