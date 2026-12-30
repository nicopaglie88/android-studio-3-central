package it.evoluzione.evo4.data.sync

import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.defaultSingleDumbbell
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.remote.NeonHttpRequest
import it.evoluzione.evo4.data.remote.NeonRestConfig

/**
 * Ripristino (pull) schede/sedute da Neon — lotto 502.
 *
 * Direzione opposta ai lotti 498-500: legge le 6 tabelle workout da
 * Neon e ricostruisce i record locali, cosi' dopo un accesso su un
 * telefono nuovo (o dopo una reinstallazione) Nicola ritrova schede
 * e sedute gia' inviate, senza backup manuale (criterio di
 * accettazione finale del progetto). Logica pura e verificabile su
 * host: costruzione richieste GET, parsing delle risposte PostgREST,
 * assemblaggio scheda->giornate->esercizi e seduta->esercizi->serie,
 * regola di fusione e testi onesti.
 *
 * Regole di onesta':
 * - risposta illeggibile o non-array = parse fallito (null), mai
 *   record inventati o corretti in silenzio;
 * - righe senza chiave obbligatoria (id scheda/seduta, nome, data)
 *   o con stato seduta sconosciuto: saltate e CONTEGGIATE in
 *   skippedRows, dichiarate nel testo di stato;
 * - la fusione importa SOLO id assenti in locale: il locale appena
 *   inviato (lotti 499/500) non viene mai sovrascritto dal pull.
 */
object WorkoutPullLogic {

    /** Richiesta GET di una tabella workout completa. Null senza JWT (nessuna richiesta parte). */
    fun buildFetchRequest(config: NeonRestConfig, table: String): NeonHttpRequest? {
        require(table in WorkoutSyncLogic.TABLES_IN_ORDER) { "Tabella workout non ammessa: $table" }
        if (config.bearerToken.isBlank()) return null
        val base = config.baseUrl.trimEnd('/')
        if (base.isEmpty()) return null
        return NeonHttpRequest(
            method = "GET",
            url = "$base/$table?select=*",
            headers = linkedMapOf(
                "Authorization" to "Bearer ${config.bearerToken}",
                "Accept-Profile" to config.schema,
            ),
            body = null,
        )
    }

    /** Righe di una risposta PostgREST: null se il testo non e' un array JSON di oggetti. */
    fun parseTable(json: String?): List<Map<String, Any?>>? {
        if (json.isNullOrBlank()) return null
        val parsed = runCatching { WorkoutJson.parse(json) }.getOrNull() ?: return null
        val items = parsed as? List<*> ?: return null
        val rows = ArrayList<Map<String, Any?>>(items.size)
        for (item in items) {
            val row = item as? Map<*, *> ?: return null
            val out = LinkedHashMap<String, Any?>()
            for ((k, v) in row) out[k.toString()] = v
            rows += out
        }
        return rows
    }

    /**
     * Assembla schede e sedute dai corpi delle 6 tabelle.
     * Null se anche una sola tabella e' illeggibile: il pull e'
     * tutto-o-niente, un ripristino parziale non viene applicato.
     */
    fun assemble(bodiesByTable: Map<String, String>): WorkoutPullData? {
        val tables = LinkedHashMap<String, List<Map<String, Any?>>>()
        for (table in WorkoutSyncLogic.TABLES_IN_ORDER) {
            tables[table] = parseTable(bodiesByTable[table]) ?: return null
        }
        var skipped = 0

        val exercisesByDay = tables.getValue("workout_plan_exercises")
            .groupBy { (it["plan_id"] as? String).orEmpty() to intOf(it["day_position"]) }
        val daysByPlan = tables.getValue("workout_plan_days")
            .groupBy { (it["plan_id"] as? String).orEmpty() }
        val plans = ArrayList<WorkoutPlanRecord>()
        for (row in tables.getValue("workout_plans")) {
            val id = row["id"] as? String
            val name = row["name"] as? String
            if (id.isNullOrBlank() || name.isNullOrBlank()) { skipped++; continue }
            val days = daysByPlan[id].orEmpty()
                .sortedBy { intOf(it["position"]) }
                .map { day ->
                    val dayPos = intOf(day["position"])
                    val exercises = exercisesByDay[id to dayPos].orEmpty()
                        .sortedBy { intOf(it["position"]) }
                        .mapNotNull { ex ->
                            val exName = ex["exercise_name"] as? String
                            if (exName.isNullOrBlank()) { skipped++; null } else PlanExerciseRecord(
                                position = intOf(ex["position"]),
                                exerciseName = exName,
                                targetSets = intOf(ex["target_sets"]),
                                targetReps = ex["target_reps"] as? String,
                                targetWeightKg = numOf(ex["target_weight_kg"]),
                                restSeconds = intOrNullOf(ex["rest_seconds"]),
                                notes = ex["notes"] as? String,
                                singleDumbbell = defaultSingleDumbbell(exName),
                            )
                        }
                    PlanDayRecord(dayPos, day["label"] as? String ?: "", exercises)
                }
            plans += WorkoutPlanRecord(
                id = id, name = name, notes = row["notes"] as? String,
                isActive = row["is_active"] as? Boolean ?: false,
                createdAt = row["created_at"] as? String ?: "",
                updatedAt = row["updated_at"] as? String ?: "",
                days = days,
            )
        }

        val setsByExercise = tables.getValue("workout_sets")
            .groupBy { (it["session_id"] as? String).orEmpty() to intOf(it["exercise_position"]) }
        val sessionExercisesBySession = tables.getValue("workout_session_exercises")
            .groupBy { (it["session_id"] as? String).orEmpty() }
        val sessions = ArrayList<WorkoutSessionRecord>()
        var manualRows = 0
        for (row in tables.getValue("workout_sessions")) {
            // Righe del canale manuale E107 (lotto 967, fratello della
            // fuga T6-45): le possiede il pull manuale, NON sono sedute
            // Pesi — saltate senza contarle come corrotte, con conteggio
            // separato dichiarato (manualRows).
            val notes = row["notes"] as? String
            if (notes != null && notes.startsWith("${ManualSessionSyncLogic.NOTES_PREFIX}|")) {
                manualRows++
                continue
            }
            val id = row["id"] as? String
            val date = row["session_date"] as? String
            val status = (row["status"] as? String)?.let {
                runCatching { SessionStatus.valueOf(it) }.getOrNull()
            }
            if (id.isNullOrBlank() || date.isNullOrBlank() || status == null) { skipped++; continue }
            val exercises = sessionExercisesBySession[id].orEmpty()
                .sortedBy { intOf(it["position"]) }
                .mapNotNull { ex ->
                    val exName = ex["exercise_name"] as? String
                    if (exName.isNullOrBlank()) { skipped++; null } else {
                        val exPos = intOf(ex["position"])
                        val sets = setsByExercise[id to exPos].orEmpty()
                            .sortedBy { intOf(it["position"]) }
                            .map { set -> ExerciseSetRecord(
                                position = intOf(set["position"]),
                                reps = intOrNullOf(set["reps"]),
                                weightKg = numOf(set["weight_kg"]),
                                completed = set["completed"] as? Boolean ?: false,
                                rpe = numOf(set["rpe"]),
                            ) }
                        SessionExerciseRecord(
                            position = exPos, exerciseName = exName,
                            restSeconds = intOrNullOf(ex["rest_seconds"]),
                            notes = ex["notes"] as? String, sets = sets,
                            singleDumbbell = defaultSingleDumbbell(exName),
                        )
                    }
                }
            sessions += WorkoutSessionRecord(
                id = id, planId = row["plan_id"] as? String,
                planDayPosition = intOrNullOf(row["plan_day_position"]),
                planDayLabel = row["plan_day_label"] as? String,
                sessionDate = date,
                startedAt = row["started_at"] as? String,
                endedAt = row["ended_at"] as? String,
                status = status, notes = row["notes"] as? String,
                exercises = exercises,
                // Lotto 980 (scheda n. 8 punto C, criterio 7): il
                // risultato E78 salvato sul server torna in locale dopo
                // reinstallazione/login — in lettura vince il risultato
                // app salvato alla chiusura. Colonne assenti (righe
                // pre-DDL) = null, comportamento invariato.
                presunteKcal = numOf(row["presunte_kcal"]),
                presunteTesto = row["presunte_testo"] as? String,
            )
        }
        return WorkoutPullData(plans, sessions, skipped, manualRows)
    }

    /** Il pull parte solo dopo un invio completo o con locale vuoto: mai sopra un invio parziale/fallito. */
    fun pullAllowed(pushOutcome: WorkoutSyncOutcome?): Boolean =
        pushOutcome == WorkoutSyncOutcome.SENT || pushOutcome == WorkoutSyncOutcome.EMPTY

    /** Schede da importare: solo id assenti in locale (il locale non si sovrascrive mai). */
    fun plansToApply(localIds: Set<String>, pulled: List<WorkoutPlanRecord>): List<WorkoutPlanRecord> =
        pulled.filter { it.id !in localIds }

    /** Sedute da importare: solo id assenti in locale. */
    fun sessionsToApply(localIds: Set<String>, pulled: List<WorkoutSessionRecord>): List<WorkoutSessionRecord> =
        pulled.filter { it.id !in localIds }

    /** Testo di stato per Evoluzione: «ripristinato» solo per cio' che e' stato davvero importato. */
    fun statusText(result: WorkoutPullResult): String {
        val base = when (result.outcome) {
            WorkoutPullOutcome.NO_SESSION ->
                "Ripristino schede e sedute NON eseguito: nessuna sessione attiva."
            WorkoutPullOutcome.FAILED ->
                "Ripristino schede e sedute NON riuscito (tabella ${result.failedTable ?: "?"}, HTTP ${result.httpStatus ?: "rete"}): nulla importato dal server, dati locali invariati."
            WorkoutPullOutcome.FETCHED ->
                if (result.plansApplied > 0 || result.sessionsApplied > 0)
                    "Schede e sedute ripristinate da Neon: ${result.plansApplied} schede e ${result.sessionsApplied} sedute nuove importate sul telefono."
                else
                    "Schede e sedute: nessun elemento nuovo da ripristinare da Neon (${result.plansFetched} schede e ${result.sessionsFetched} sedute sul server" +
                        (if (result.manualSessionsFetched > 0) ", di cui ${result.manualSessionsFetched} sessioni libere" else "") +
                        ", gia' presenti in locale)."
        }
        return if (result.skippedRows > 0)
            base + " Righe server illeggibili saltate: ${result.skippedRows}, mai inventate."
        else base
    }

    private fun intOf(value: Any?): Int = (value as? Number)?.toInt() ?: 0
    private fun intOrNullOf(value: Any?): Int? = (value as? Number)?.toInt()
    private fun numOf(value: Any?): Double? = (value as? Number)?.toDouble()
}

/**
 * Record ricostruiti dal pull + conteggio righe saltate dichiarate.
 * `manualRows` (lotto 967): righe workout_sessions del canale manuale
 * E107 saltate dal pull Pesi perche' di un altro canale — conteggio
 * separato, NON sono righe corrotte (skippedRows).
 */
data class WorkoutPullData(
    val plans: List<WorkoutPlanRecord>,
    val sessions: List<WorkoutSessionRecord>,
    val skippedRows: Int,
    val manualRows: Int = 0,
)

enum class WorkoutPullOutcome { NO_SESSION, FAILED, FETCHED }

data class WorkoutPullResult(
    val outcome: WorkoutPullOutcome,
    val plans: List<WorkoutPlanRecord> = emptyList(),
    val sessions: List<WorkoutSessionRecord> = emptyList(),
    val plansApplied: Int = 0,
    val sessionsApplied: Int = 0,
    val skippedRows: Int = 0,
    val failedTable: String? = null,
    val httpStatus: Int? = null,
    /**
     * Righe workout_sessions del canale manuale E107 presenti sul
     * server (lotto 969, T6-45 seconda meta'): non sono sedute Pesi
     * (sessions) ma contano nel TOTALE delle sedute sul server —
     * senza, il testo di ripristino dichiarava «2 sedute» con 3 righe
     * reali. Il pull Pesi le conta in WorkoutPullData.manualRows e il
     * client le propaga qui.
     */
    val manualSessionsFetched: Int = 0,
) {
    val plansFetched: Int get() = plans.size
    /** Totale sedute sul server: sedute Pesi + sessioni libere E107. */
    val sessionsFetched: Int get() = sessions.size + manualSessionsFetched
}

// --- Mini parser JSON (stesso pattern di NeonRestTransport, nessuna dipendenza) ---

private object WorkoutJson {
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
