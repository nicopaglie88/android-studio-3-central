package it.evoluzione.evo4.ui.backup

import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.model.defaultSingleDumbbell

/**
 * Import del backup EVO 4.0 (passo successivo dichiarato in BackupLogic):
 * parsing del documento SOLO dopo verifyExport (formato/versione/checksum),
 * poi piano di merge idempotente calcolato in puro contro i dati esistenti:
 * - daily: chiave naturale (code, date) — uguale = saltato, diverso = aggiornato;
 * - pasti: chiave primaria backendId, dedup su externalRequestId (un pasto
 *   locale con id diverso ma stesso externalRequestId viene sostituito,
 *   mai duplicato — stessa semantica di EvoRepository.syncMeals);
 * - schede/sedute: chiave UUID client — uguale = saltata, diversa = aggiornata.
 * Applicare due volte lo stesso backup: la seconda volta e' tutto saltato.
 * Nessun dato viene inventato: campi assenti nel documento restano null.
 */

// --- Mini parser JSON (solo cio' che serve al formato di export, nessuna dipendenza) ---

private class JsonParser(private val text: String) {
    private var pos = 0

    fun parseRoot(): Any? {
        val v = parseValue()
        skipWs()
        if (pos != text.length) fail("contenuto extra dopo il documento")
        return v
    }

    private fun fail(msg: String): Nothing = throw IllegalArgumentException("JSON non valido: $msg (pos $pos)")

    private fun skipWs() { while (pos < text.length && text[pos].isWhitespace()) pos++ }

    private fun parseValue(): Any? {
        skipWs()
        if (pos >= text.length) fail("fine inattesa")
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
        if (!text.startsWith(lit, pos)) fail("atteso $lit")
        pos += lit.length
    }

    private fun parseObject(): Map<String, Any?> {
        pos++ // {
        val out = LinkedHashMap<String, Any?>()
        skipWs()
        if (pos < text.length && text[pos] == '}') { pos++; return out }
        while (true) {
            skipWs()
            if (pos >= text.length || text[pos] != '"') fail("attesa chiave oggetto")
            val key = parseString()
            skipWs()
            if (pos >= text.length || text[pos] != ':') fail("atteso ':'")
            pos++
            out[key] = parseValue()
            skipWs()
            if (pos >= text.length) fail("oggetto non chiuso")
            when (text[pos]) {
                ',' -> pos++
                '}' -> { pos++; return out }
                else -> fail("atteso ',' o '}'")
            }
        }
    }

    private fun parseArray(): List<Any?> {
        pos++ // [
        val out = ArrayList<Any?>()
        skipWs()
        if (pos < text.length && text[pos] == ']') { pos++; return out }
        while (true) {
            out.add(parseValue())
            skipWs()
            if (pos >= text.length) fail("array non chiuso")
            when (text[pos]) {
                ',' -> pos++
                ']' -> { pos++; return out }
                else -> fail("atteso ',' o ']'")
            }
        }
    }

    private fun parseString(): String {
        pos++ // "
        val sb = StringBuilder()
        while (true) {
            if (pos >= text.length) fail("stringa non chiusa")
            when (val c = text[pos++]) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (pos >= text.length) fail("escape troncato")
                    when (val e = text[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'u' -> {
                            if (pos + 4 > text.length) fail("escape unicode troncato")
                            sb.append(text.substring(pos, pos + 4).toIntOrNull(16)?.toChar() ?: fail("escape unicode non valido"))
                            pos += 4
                        }
                        else -> fail("escape non valido: \\$e")
                    }
                }
                else -> sb.append(c)
            }
        }
    }

    private fun parseNumber(): Double {
        val start = pos
        while (pos < text.length && text[pos] in "-+0123456789.eE") pos++
        if (start == pos) fail("numero atteso")
        return text.substring(start, pos).toDoubleOrNull() ?: fail("numero non valido")
    }
}

// --- Accessori tipizzati sul parse tree ---

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.obj(key: String): Map<String, Any?> =
    this[key] as? Map<String, Any?> ?: throw IllegalArgumentException("campo oggetto assente o non valido: $key")

@Suppress("UNCHECKED_CAST")
private fun Map<String, Any?>.arr(key: String): List<Map<String, Any?>> =
    (this[key] as? List<*>)?.map { it as? Map<String, Any?> ?: throw IllegalArgumentException("elemento non oggetto in $key") }
        ?: throw IllegalArgumentException("campo lista assente o non valido: $key")

private fun Map<String, Any?>.str(key: String): String =
    this[key] as? String ?: throw IllegalArgumentException("campo testo assente o non valido: $key")

private fun Map<String, Any?>.strOrNull(key: String): String? = this[key] as String?
private fun Map<String, Any?>.numOrNull(key: String): Double? = (this[key] as? Number)?.toDouble()
private fun Map<String, Any?>.intOrNull(key: String): Int? = (this[key] as? Number)?.toInt()
private fun Map<String, Any?>.bool(key: String): Boolean =
    this[key] as? Boolean ?: throw IllegalArgumentException("campo booleano assente o non valido: $key")

// --- Parsing del documento verificato ---

data class ParsedBackup(
    val daily: List<DailyValueRecord>,
    val meals: List<FoodMealRecord>,
    val plans: List<WorkoutPlanRecord>,
    val sessions: List<WorkoutSessionRecord>,
)

data class BackupParseResult(val ok: Boolean, val message: String, val parsed: ParsedBackup? = null)

fun parseBackup(text: String): BackupParseResult {
    val verify = verifyExport(text)
    if (!verify.ok) return BackupParseResult(false, verify.message)
    return try {
        @Suppress("UNCHECKED_CAST")
        val root = JsonParser(text.trim()).parseRoot() as? Map<String, Any?>
            ?: return BackupParseResult(false, "Documento non e' un oggetto JSON")
        val daily = root.arr("daily").map { o ->
            DailyValueRecord(o.str("code"), o.str("date"), o.numOrNull("value"), o.strOrNull("unit"), o.str("source"))
        }
        val meals = root.arr("meals").map { o ->
            FoodMealRecord(
                backendId = o.str("id"), mealDate = o.str("date"), mealType = o.str("type"),
                source = o.str("source"), notes = o.strOrNull("notes"), externalRequestId = o.strOrNull("ext"),
                items = o.arr("items").map { i ->
                    FoodItemRecord(i.str("name"), i.numOrNull("qty"), i.strOrNull("unit"), i.numOrNull("kcal"),
                        i.numOrNull("p"), i.numOrNull("c"), i.numOrNull("f"), i.numOrNull("fiber"), i.strOrNull("brand"))
                })
        }
        val plans = root.arr("plans").map { o ->
            WorkoutPlanRecord(
                id = o.str("id"), name = o.str("name"), notes = o.strOrNull("notes"), isActive = o.bool("active"),
                createdAt = o.str("createdAt"), updatedAt = o.str("updatedAt"),
                days = o.arr("days").map { d ->
                    PlanDayRecord(d.intOrNull("pos") ?: 0, d.str("label"),
                        d.arr("exercises").map { e ->
                            PlanExerciseRecord(e.intOrNull("pos") ?: 0, e.str("name"), e.intOrNull("sets") ?: 0,
                                e.strOrNull("reps"), e.numOrNull("kg"), e.intOrNull("rest"), e.strOrNull("notes"),
                                defaultSingleDumbbell(e.str("name")))
                        })
                })
        }
        val sessions = root.arr("sessions").map { o ->
            WorkoutSessionRecord(
                id = o.str("id"), planId = o.strOrNull("planId"), planDayPosition = o.intOrNull("dayPos"),
                planDayLabel = o.strOrNull("dayLabel"), sessionDate = o.str("date"),
                startedAt = o.strOrNull("startedAt"), endedAt = o.strOrNull("endedAt"),
                status = SessionStatus.valueOf(o.str("status")), notes = o.strOrNull("notes"),
                exercises = o.arr("exercises").map { e ->
                    SessionExerciseRecord(e.intOrNull("pos") ?: 0, e.str("name"), e.intOrNull("rest"), e.strOrNull("notes"),
                        singleDumbbell = defaultSingleDumbbell(e.str("name")),
                        sets = e.arr("sets").map { s ->
                            ExerciseSetRecord(s.intOrNull("pos") ?: 0, s.intOrNull("reps"), s.numOrNull("kg"),
                                s.bool("done"), s.numOrNull("rpe"))
                        })
                })
        }
        val declared = verify.counts!!
        if (daily.size != declared.dailyValues || meals.size != declared.meals ||
            meals.sumOf { it.items.size } != declared.items || plans.size != declared.plans ||
            sessions.size != declared.sessions
        ) {
            return BackupParseResult(false, "Conteggi dichiarati diversi dal contenuto: import rifiutato")
        }
        BackupParseResult(true, "Backup letto: ${declared.summaryText}", ParsedBackup(daily, meals, plans, sessions))
    } catch (e: Exception) {
        BackupParseResult(false, "Import rifiutato: ${e.message}")
    }
}

// --- Piano di merge idempotente ---

data class BackupImportPlan(
    val dailyToWrite: List<DailyValueRecord>,
    val mealsToWrite: List<FoodMealRecord>,
    /** Id locali da rimuovere prima di scrivere: pasto fuso via externalRequestId con id diverso. */
    val mealIdsToDelete: List<String>,
    val plansToWrite: List<WorkoutPlanRecord>,
    val sessionsToWrite: List<WorkoutSessionRecord>,
    val inserted: Int, val updated: Int, val skipped: Int,
) {
    val summaryText: String
        get() = "Import applicato: $inserted nuovi, $updated aggiornati, $skipped gia' presenti (nessun duplicato)"
}

fun planImport(
    existingDaily: List<DailyValueRecord>,
    existingMeals: List<FoodMealRecord>,
    existingPlans: List<WorkoutPlanRecord>,
    existingSessions: List<WorkoutSessionRecord>,
    parsed: ParsedBackup,
): BackupImportPlan {
    var inserted = 0; var updated = 0; var skipped = 0

    val dailyByKey = existingDaily.associateBy { it.naturalKey }
    val dailyToWrite = parsed.daily.filter { incoming ->
        val existing = dailyByKey[incoming.naturalKey]
        when {
            existing == null -> { inserted++; true }
            existing == incoming -> { skipped++; false }
            else -> { updated++; true }
        }
    }

    val mealsById = existingMeals.associateBy { it.backendId }
    val mealsByExt = existingMeals.mapNotNull { m -> m.externalRequestId?.let { it to m } }.toMap()
    val mealsToWrite = ArrayList<FoodMealRecord>()
    val mealIdsToDelete = ArrayList<String>()
    for (incoming in parsed.meals) {
        val byId = mealsById[incoming.backendId]
        val byExt = incoming.externalRequestId?.let { mealsByExt[it] }
        when {
            byId != null && byId == incoming -> skipped++
            byId != null -> { updated++; mealsToWrite.add(incoming) }
            byExt != null && byExt == incoming.copy(backendId = byExt.backendId) -> skipped++
            byExt != null -> { updated++; mealIdsToDelete.add(byExt.backendId); mealsToWrite.add(incoming) }
            else -> { inserted++; mealsToWrite.add(incoming) }
        }
    }

    val plansById = existingPlans.associateBy { it.id }
    val plansToWrite = parsed.plans.filter { incoming ->
        val existing = plansById[incoming.id]
        when {
            existing == null -> { inserted++; true }
            existing == incoming -> { skipped++; false }
            else -> { updated++; true }
        }
    }

    val sessionsById = existingSessions.associateBy { it.id }
    val sessionsToWrite = parsed.sessions.filter { incoming ->
        val existing = sessionsById[incoming.id]
        when {
            existing == null -> { inserted++; true }
            existing == incoming -> { skipped++; false }
            else -> { updated++; true }
        }
    }

    return BackupImportPlan(dailyToWrite, mealsToWrite, mealIdsToDelete, plansToWrite, sessionsToWrite,
        inserted, updated, skipped)
}
