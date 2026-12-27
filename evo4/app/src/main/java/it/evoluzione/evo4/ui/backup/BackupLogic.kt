package it.evoluzione.evo4.ui.backup

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import java.security.MessageDigest

/**
 * Logica pura Backup/Export (SPEC-HOME §2.8, voce di Altro; requisito EVO:
 * export/import completo e backup verificabile).
 *
 * Export = UN documento JSON deterministico (ordinamenti fissi) con:
 * meta (app/formato/versione/data), conteggi, daily, pasti+voci, schede,
 * sedute e checksum SHA-256 calcolato su tutto il documento che lo precede.
 * La verifica di un testo importato ricontrolla formato, versione e checksum:
 * un file manomesso o troncato NON passa mai per valido. Qui l'esito dice
 * solo se il file e' integro e di EVO 4.0, mai di piu': parsing e merge
 * idempotente dell'import stanno in BackupImportLogic.
 */
const val BACKUP_FORMAT = "evo4-backup"
const val BACKUP_VERSION = 1

data class BackupCounts(
    val dailyValues: Int, val meals: Int, val items: Int,
    val plans: Int, val sessions: Int,
) {
    val isEmpty: Boolean get() = dailyValues == 0 && meals == 0 && plans == 0 && sessions == 0
    val summaryText: String
        get() = "$dailyValues valori giornalieri · $meals pasti ($items voci) · $plans schede · $sessions sedute"
}

data class BackupUiState(
    val headerText: String,
    val counts: BackupCounts,
    /** Documento JSON completo, vuoto solo se non c'e' nulla da esportare. */
    val exportJson: String,
    /** Lotto 690 (gate E37): quanti pasti esistono SOLO in locale (mai saliti sul server). */
    val localOnlyMeals: Int = 0,
    /** Export dedicato dei soli pasti solo-locali (stesso formato+checksum), vuoto se nessuno. */
    val localOnlyExportJson: String = "",
)

/**
 * Lotto 690 (gate E37, anticipo B3/E38) — un pasto e' SOLO-LOCALE quando non
 * e' mai salito sul server: i pasti creati in app nascono con backendId =
 * UUID client ed externalRequestId = stesso UUID (DiarioLogic); quando la
 * sync remota li fonde, la bozza viene sostituita dall'UUID server e
 * l'externalRequestId resta diverso dal backendId. I pasti letti dal server
 * hanno externalRequestId nullo o diverso dal backendId.
 */
fun isLocalOnlyMeal(meal: it.evoluzione.evo4.data.model.FoodMealRecord): Boolean =
    meal.externalRequestId != null && meal.externalRequestId == meal.backendId

/** I soli pasti solo-locali di una lista, ordine invariato. */
fun localOnlyMeals(meals: List<it.evoluzione.evo4.data.model.FoodMealRecord>):
    List<it.evoluzione.evo4.data.model.FoodMealRecord> = meals.filter(::isLocalOnlyMeal)

/** Raggruppa pasti in diari per data (date crescenti, pasti nell'ordine dato). */
fun diariesFromMeals(meals: List<it.evoluzione.evo4.data.model.FoodMealRecord>): List<DayDiary> =
    meals.groupBy { it.mealDate }.toSortedMap().map { (date, dayMeals) -> DayDiary(date, dayMeals) }

/**
 * Diari COMPLETI per l'export: quelli ricavati dagli snapshot piu' ogni pasto
 * presente in Room ma assente da quei diari (per backendId). Prima del lotto
 * 690 l'export prendeva i diari solo dalle date con snapshot daily: un pasto
 * in un giorno senza valori giornalieri restava fuori in silenzio.
 */
fun completeDiaries(
    snapshotDiaries: List<DayDiary>,
    allMeals: List<it.evoluzione.evo4.data.model.FoodMealRecord>,
): List<DayDiary> {
    val present = snapshotDiaries.flatMap { it.meals }.map { it.backendId }.toSet()
    val missing = allMeals.filter { it.backendId !in present }
    if (missing.isEmpty()) return snapshotDiaries
    val byDate = (snapshotDiaries.associate { it.mealDate to it.meals.toMutableList() }).toMutableMap()
    for (meal in missing) byDate.getOrPut(meal.mealDate) { mutableListOf() }.add(meal)
    return byDate.toSortedMap().map { (date, meals) -> DayDiary(date, meals) }
}

data class BackupVerifyResult(
    val ok: Boolean,
    val message: String,
    val counts: BackupCounts? = null,
)

private fun esc(s: String): String = buildString {
    append('"')
    for (c in s) when (c) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
    }
    append('"')
}

private fun num(v: Double?): String = when {
    v == null -> "null"
    v == v.toLong().toDouble() && kotlin.math.abs(v) < 1e15 -> v.toLong().toString()
    else -> v.toString()
}

private fun str(v: String?): String = v?.let(::esc) ?: "null"

fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** Costruisce il documento di export deterministico dai soli dati locali. */
fun buildExport(
    snapshots: List<DaySnapshot>,
    diaries: List<DayDiary>,
    plans: List<WorkoutPlanRecord>,
    sessions: List<WorkoutSessionRecord>,
    exportedAt: String,
): BackupUiState = buildExportInternal(snapshots, diaries, plans, sessions, exportedAt, true)

private fun buildExportInternal(
    snapshots: List<DaySnapshot>,
    diaries: List<DayDiary>,
    plans: List<WorkoutPlanRecord>,
    sessions: List<WorkoutSessionRecord>,
    exportedAt: String,
    withLocalOnlyDoc: Boolean,
): BackupUiState {
    val daily = snapshots.flatMap { it.values.values }
        .sortedWith(compareBy({ it.recordDate }, { it.parameterCode }))
    val meals = diaries.flatMap { it.meals }
        .sortedWith(compareBy({ it.mealDate }, { it.backendId }))
    val counts = BackupCounts(
        dailyValues = daily.size,
        meals = meals.size,
        items = meals.sumOf { it.items.size },
        plans = plans.size,
        sessions = sessions.size,
    )
    val localOnly = localOnlyMeals(meals)
    if (counts.isEmpty) {
        return BackupUiState(
            "Nessun dato locale da esportare: il backup si popola con la prima sync o il primo inserimento",
            counts, "")
    }
    val sb = StringBuilder()
    sb.append("{\"app\":\"evo4\",\"format\":\"$BACKUP_FORMAT\",\"version\":$BACKUP_VERSION")
    sb.append(",\"exportedAt\":").append(esc(exportedAt))
    sb.append(",\"counts\":{\"dailyValues\":${counts.dailyValues},\"meals\":${counts.meals}")
    sb.append(",\"items\":${counts.items},\"plans\":${counts.plans},\"sessions\":${counts.sessions}}")
    sb.append(",\"daily\":[")
    sb.append(daily.joinToString(",") { r ->
        "{\"code\":${esc(r.parameterCode)},\"date\":${esc(r.recordDate)},\"value\":${num(r.valueNumeric)}" +
            ",\"unit\":${str(r.unit)},\"source\":${esc(r.source)}}"
    })
    sb.append("],\"meals\":[")
    sb.append(meals.joinToString(",") { m ->
        val items = m.items.joinToString(",") { i ->
            "{\"name\":${esc(i.foodName)},\"qty\":${num(i.quantity)},\"unit\":${str(i.quantityUnit)}" +
                ",\"kcal\":${num(i.caloriesKcal)},\"p\":${num(i.proteinG)},\"c\":${num(i.carbohydrateG)}" +
                ",\"f\":${num(i.fatG)},\"fiber\":${num(i.fiberG)},\"brand\":${str(i.brand)}}"
        }
        "{\"id\":${esc(m.backendId)},\"date\":${esc(m.mealDate)},\"type\":${esc(m.mealType)}" +
            ",\"source\":${esc(m.source)},\"notes\":${str(m.notes)},\"ext\":${str(m.externalRequestId)},\"items\":[$items]}"
    })
    sb.append("],\"plans\":[")
    sb.append(plans.sortedWith(compareBy({ it.name }, { it.id })).joinToString(",") { p ->
        val days = p.days.sortedBy { it.position }.joinToString(",") { d ->
            val ex = d.exercises.sortedBy { it.position }.joinToString(",") { e ->
                "{\"pos\":${e.position},\"name\":${esc(e.exerciseName)},\"sets\":${e.targetSets}" +
                    ",\"reps\":${str(e.targetReps)},\"kg\":${num(e.targetWeightKg)},\"rest\":${e.restSeconds ?: "null"},\"notes\":${str(e.notes)}}"
            }
            "{\"pos\":${d.position},\"label\":${esc(d.label)},\"exercises\":[$ex]}"
        }
        "{\"id\":${esc(p.id)},\"name\":${esc(p.name)},\"notes\":${str(p.notes)},\"active\":${p.isActive}" +
            ",\"createdAt\":${esc(p.createdAt)},\"updatedAt\":${esc(p.updatedAt)},\"days\":[$days]}"
    })
    sb.append("],\"sessions\":[")
    sb.append(sessions.sortedWith(compareBy({ it.sessionDate }, { it.id })).joinToString(",") { s ->
        val ex = s.exercises.sortedBy { it.position }.joinToString(",") { e ->
            val sets = e.sets.sortedBy { it.position }.joinToString(",") { set ->
                "{\"pos\":${set.position},\"reps\":${set.reps ?: "null"},\"kg\":${num(set.weightKg)},\"done\":${set.completed},\"rpe\":${num(set.rpe)}}"
            }
            "{\"pos\":${e.position},\"name\":${esc(e.exerciseName)},\"rest\":${e.restSeconds ?: "null"},\"notes\":${str(e.notes)},\"sets\":[$sets]}"
        }
        "{\"id\":${esc(s.id)},\"planId\":${str(s.planId)},\"dayPos\":${s.planDayPosition ?: "null"},\"dayLabel\":${str(s.planDayLabel)}" +
            ",\"date\":${esc(s.sessionDate)},\"startedAt\":${str(s.startedAt)},\"endedAt\":${str(s.endedAt)},\"status\":\"${s.status.name}\",\"notes\":${str(s.notes)},\"exercises\":[$ex]}"
    })
    sb.append("]")
    val payload = sb.toString()
    val json = "$payload,\"checksum\":\"${sha256Hex(payload)}\"}"
    val header = buildString {
        append("Backup locale pronto: ${counts.summaryText}")
        if (localOnly.isNotEmpty()) {
            append(" · di cui ${localOnly.size} pasti solo su questo telefono (non sul server): sono inclusi in questo export")
        }
    }
    val localOnlyJson = if (!withLocalOnlyDoc || localOnly.isEmpty()) "" else buildExportInternal(
        emptyList(), diariesFromMeals(localOnly), emptyList(), emptyList(), exportedAt, false,
    ).exportJson
    return BackupUiState(header, counts, json, localOnly.size, localOnlyJson)
}

private fun extractInt(text: String, key: String): Int? =
    Regex("\"$key\"\\s*:\\s*(-?\\d+)").find(text)?.groupValues?.get(1)?.toIntOrNull()

/**
 * Verifica integrita' e provenienza di un documento di backup incollato:
 * formato, versione e checksum SHA-256 devono tornare tutti; i conteggi
 * dichiarati vengono restituiti solo se la verifica passa.
 */
fun verifyExport(text: String): BackupVerifyResult {
    val t = text.trim()
    if (t.isEmpty()) return BackupVerifyResult(false, "Nessun testo da verificare")
    if (!t.startsWith("{") || !t.endsWith("}")) return BackupVerifyResult(false, "Il testo non e' un documento JSON completo")
    if (!t.contains("\"format\":\"$BACKUP_FORMAT\"")) return BackupVerifyResult(false, "Formato non riconosciuto: non e' un backup EVO 4.0")
    val version = extractInt(t, "version")
    if (version != BACKUP_VERSION) return BackupVerifyResult(false, "Versione backup non supportata: ${version ?: "assente"} (attesa $BACKUP_VERSION)")
    val marker = ",\"checksum\":\""
    val idx = t.lastIndexOf(marker)
    if (idx < 0) return BackupVerifyResult(false, "Checksum assente: integrita' non verificabile")
    val given = t.substring(idx + marker.length).removeSuffix("\"}")
    if (given.length != 64 || given.any { it !in '0'..'9' && it !in 'a'..'f' }) {
        return BackupVerifyResult(false, "Checksum malformato")
    }
    val payload = t.substring(0, idx)
    if (sha256Hex(payload) != given) return BackupVerifyResult(false, "Checksum non valido: file modificato o troncato, import rifiutato")
    val counts = BackupCounts(
        dailyValues = extractInt(t, "dailyValues") ?: -1,
        meals = extractInt(t, "meals") ?: -1,
        items = extractInt(t, "items") ?: -1,
        plans = extractInt(t, "plans") ?: -1,
        sessions = extractInt(t, "sessions") ?: -1,
    )
    if (listOf(counts.dailyValues, counts.meals, counts.items, counts.plans, counts.sessions).any { it < 0 }) {
        return BackupVerifyResult(false, "Conteggi del backup mancanti o non validi")
    }
    return BackupVerifyResult(true, "Backup integro e valido: ${counts.summaryText}", counts)
}
