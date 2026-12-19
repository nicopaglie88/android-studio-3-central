package it.evoluzione.evo4.ui.scheda

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord

/**
 * Logica pura di creazione/modifica schede — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole:
 * - nome scheda e label giornata obbligatori (vuoti = operazione rifiutata,
 *   record invariato: mai salvare una scheda senza nome);
 * - esercizio: nome obbligatorio, serie target 1..20 (fuori range = rifiutato);
 * - peso target, se presente, deve essere >= 0; reps resta testo libero
 *   (range "8-10", "AMRAP"...), come nel modello;
 * - posizioni sempre rinumerate contigue 0..n-1 dopo ogni aggiunta/rimozione,
 *   cosi' PK Room (planId, dayPosition, position) restano stabili e senza buchi;
 * - ogni modifica riuscita aggiorna updatedAt; la creazione usa l'UUID passato
 *   dal chiamante (UUID client = PK e chiave di idempotenza, pattern pasti).
 */
const val MAX_TARGET_SETS: Int = 20

fun createPlan(id: String, name: String, nowIso: String, makeActive: Boolean): WorkoutPlanRecord? {
    val clean = name.trim()
    if (clean.isEmpty()) return null
    return WorkoutPlanRecord(
        id = id, name = clean, notes = null, isActive = makeActive,
        createdAt = nowIso, updatedAt = nowIso, days = emptyList(),
    )
}

fun renamePlan(plan: WorkoutPlanRecord, name: String, nowIso: String): WorkoutPlanRecord {
    val clean = name.trim()
    if (clean.isEmpty() || clean == plan.name) return plan
    return plan.copy(name = clean, updatedAt = nowIso)
}

fun addDay(plan: WorkoutPlanRecord, label: String, nowIso: String): WorkoutPlanRecord {
    val clean = label.trim()
    if (clean.isEmpty()) return plan
    val day = PlanDayRecord(position = plan.days.size, label = clean, exercises = emptyList())
    return plan.copy(days = plan.days + day, updatedAt = nowIso)
}

fun removeDay(plan: WorkoutPlanRecord, dayPosition: Int, nowIso: String): WorkoutPlanRecord {
    if (plan.days.none { it.position == dayPosition }) return plan
    val kept = plan.days.filter { it.position != dayPosition }
        .mapIndexed { i, d -> d.copy(position = i) }
    return plan.copy(days = kept, updatedAt = nowIso)
}

fun addExercise(
    plan: WorkoutPlanRecord, dayPosition: Int, name: String, targetSets: Int,
    targetReps: String?, targetWeightKg: Double?, restSeconds: Int?, nowIso: String,
): WorkoutPlanRecord {
    val clean = name.trim()
    if (clean.isEmpty() || targetSets !in 1..MAX_TARGET_SETS) return plan
    if (targetWeightKg != null && targetWeightKg < 0.0) return plan
    if (restSeconds != null && restSeconds < 0) return plan
    val day = plan.days.firstOrNull { it.position == dayPosition } ?: return plan
    val exercise = PlanExerciseRecord(
        position = day.exercises.size, exerciseName = clean, targetSets = targetSets,
        targetReps = targetReps?.trim()?.takeIf { it.isNotEmpty() },
        targetWeightKg = targetWeightKg, restSeconds = restSeconds, notes = null,
    )
    val days = plan.days.map { if (it.position == dayPosition) it.copy(exercises = it.exercises + exercise) else it }
    return plan.copy(days = days, updatedAt = nowIso)
}

fun removeExercise(
    plan: WorkoutPlanRecord, dayPosition: Int, exercisePosition: Int, nowIso: String,
): WorkoutPlanRecord {
    val day = plan.days.firstOrNull { it.position == dayPosition } ?: return plan
    if (day.exercises.none { it.position == exercisePosition }) return plan
    val days = plan.days.map {
        if (it.position == dayPosition)
            it.copy(exercises = it.exercises.filter { e -> e.position != exercisePosition }
                .mapIndexed { i, e -> e.copy(position = i) })
        else it
    }
    return plan.copy(days = days, updatedAt = nowIso)
}

/**
 * Rende [planId] l'unica scheda attiva della lista: ritorna SOLO le schede
 * cambiate (da persistere), cosi' non esistono mai due attive insieme.
 * Id sconosciuto o gia' unica attiva = lista vuota (nessuna scrittura).
 */
fun activateOnly(plans: List<WorkoutPlanRecord>, planId: String, nowIso: String): List<WorkoutPlanRecord> =
    plans.mapNotNull { plan ->
        val shouldBeActive = plan.id == planId
        if (plan.isActive == shouldBeActive) null
        else plan.copy(isActive = shouldBeActive, updatedAt = nowIso)
    }.takeIf { changed -> plans.any { it.id == planId } && changed.isNotEmpty() } ?: emptyList()

/** Riepilogo testuale di una giornata per la lista editor: "2 esercizi · 7 serie target". */
fun daySummary(day: PlanDayRecord): String =
    "${day.exercises.size} esercizi · ${day.exercises.sumOf { it.targetSets }} serie target"
