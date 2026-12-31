package it.evoluzione.evo4.ui.scheda

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.defaultSingleDumbbell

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
        singleDumbbell = defaultSingleDumbbell(clean),
    )
    val days = plan.days.map { if (it.position == dayPosition) it.copy(exercises = it.exercises + exercise) else it }
    return plan.copy(days = days, updatedAt = nowIso)
}

/**
 * Lotto 994 (scheda n. 39): interruttore singolo/doppio per esercizio
 * nella scheda. ON = il peso inserito e' PER LATO e il volume conta
 * x2 (manubri, per gamba, cavo a un braccio — flag persistito
 * [PlanExerciseRecord.singleDumbbell], lotto 889); OFF = peso unico
 * x1 (bilanciere e simili). L'impostazione vive nel record della
 * scheda: resta per le schede future e si eredita in seduta via
 * fromPlanDay. No-op (record invariato) se la posizione e' assente
 * o il valore e' gia' quello chiesto: nessuna scrittura inutile.
 * Default alla creazione: defaultSingleDumbbell per nome (addExercise);
 * il bulgaro NON e' preimpostato x2 — semantica scheda 35 (lotto 979,
 * volume x1 e marcatore per-gamba), scostamento dichiarato nel
 * manifesto 994: l'interruttore resta disponibile anche li'.
 */
fun setExercisePerSide(
    plan: WorkoutPlanRecord, dayPosition: Int, exercisePosition: Int,
    on: Boolean, nowIso: String,
): WorkoutPlanRecord {
    val day = plan.days.firstOrNull { it.position == dayPosition } ?: return plan
    val exercise = day.exercises.firstOrNull { it.position == exercisePosition } ?: return plan
    if (exercise.singleDumbbell == on) return plan
    val days = plan.days.map {
        if (it.position == dayPosition)
            it.copy(exercises = it.exercises.map { e ->
                if (e.position == exercisePosition) e.copy(singleDumbbell = on) else e
            })
        else it
    }
    return plan.copy(days = days, updatedAt = nowIso)
}

/**
 * Lotto 994 (scheda n. 39): descrizione breve su una riga dello stato
 * dell'interruttore, resa accanto al nome esercizio nell'editor.
 */
fun perSideLabel(ex: PlanExerciseRecord): String =
    if (ex.singleDumbbell) "Peso per lato · volume ×2" else "Peso unico · volume ×1"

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
/**
 * Lotto 973 (scheda n. 31): il TAP sulla card di una scheda in lista
 * la ATTIVA se non e' gia' l'attiva (e disattiva l'attuale, via
 * [activateOnly]); sulla scheda gia' attiva il tap resta la sola
 * selezione per la modifica. Decisione pura del gesto, qui, cosi'
 * la schermata non la reimplementa.
 */
fun planTapShouldActivate(plan: WorkoutPlanRecord): Boolean = !plan.isActive

/**
 * Lotto 983 (E122, scheda n. 38): bersaglio dello swipe orizzontale
 * nella vista Schede — la scheda ADIACENTE a quella selezionata
 * nell'ordine della lista (goNext = successiva, altrimenti
 * precedente). Ai bordi STOP: nessun giro completo, ritorna null.
 * Null anche con selezione assente/sconosciuta o meno di due schede.
 * Lo swipe cambia SOLA la selezione (vista/modifica): l'attivazione
 * resta il tap in lista (lotto 973) o «Rendi attiva» — semantica
 * dichiarata nel manifesto 983.
 */
fun swipePlanTargetId(plans: List<WorkoutPlanRecord>, selectedId: String?, goNext: Boolean): String? {
    if (plans.size < 2 || selectedId == null) return null
    val index = plans.indexOfFirst { it.id == selectedId }
    if (index < 0) return null
    val target = if (goNext) index + 1 else index - 1
    return plans.getOrNull(target)?.id
}

/**
 * Lotto 983: mappa del trascinamento orizzontale alla direzione —
 * dx negativo (swipe verso sinistra) = scheda successiva (true),
 * dx positivo = precedente (false); sotto la soglia nessun cambio
 * (null), a protezione dei tocchi incerti.
 */
fun swipeGoNextForDrag(totalDxPx: Float, thresholdPx: Float): Boolean? = when {
    totalDxPx <= -thresholdPx -> true
    totalDxPx >= thresholdPx -> false
    else -> null
}

fun activateOnly(plans: List<WorkoutPlanRecord>, planId: String, nowIso: String): List<WorkoutPlanRecord> =
    plans.mapNotNull { plan ->
        val shouldBeActive = plan.id == planId
        if (plan.isActive == shouldBeActive) null
        else plan.copy(isActive = shouldBeActive, updatedAt = nowIso)
    }.takeIf { changed -> plans.any { it.id == planId } && changed.isNotEmpty() } ?: emptyList()

/**
 * Riepilogo testuale di una SCHEDA per la lista editor (lotto 533):
 * "4 giornate · 30 esercizi · 69 serie" — i conteggi per singola scheda
 * rendono enumerabile a vista il contenuto di ogni import (mai solo il
 * totale complessivo, che confonde piu' schede con un raddoppio).
 */
fun planSummary(plan: WorkoutPlanRecord): String =
    "${plan.days.size} giornate · ${plan.days.sumOf { it.exercises.size }} esercizi · " +
        "${plan.days.sumOf { day -> day.exercises.sumOf { it.targetSets } }} serie"

/** Esito puro dell'eliminazione di una scheda (lotto 533). */
data class DeletePlanOutcome(
    val found: Boolean,
    val deletedWasActive: Boolean,
    /** Schede restanti dopo l'eliminazione. */
    val remaining: List<WorkoutPlanRecord>,
    /** Record cambiati da persistere (nuova attiva, se serve). */
    val changedToSave: List<WorkoutPlanRecord>,
    /** Scheda da selezionare dopo l'eliminazione (null = nessuna resta). */
    val newSelectedId: String?,
)

/**
 * Eliminazione scheda (lotto 533, dal collaudo in palestra del
 * 2026-12-25: le schede non si potevano eliminare dall'interfaccia):
 * id assente = nessun cambiamento. Se la scheda eliminata era l'attiva
 * e ne restano altre, la prima restante diventa attiva (mai due attive,
 * mai zero attive con schede presenti). La cancellazione fisica e la
 * persistenza restano al ViewModel/repository.
 */
fun plansAfterDelete(plans: List<WorkoutPlanRecord>, planId: String, nowIso: String): DeletePlanOutcome {
    val target = plans.firstOrNull { it.id == planId }
        ?: return DeletePlanOutcome(false, false, plans, emptyList(), plans.firstOrNull { it.isActive }?.id ?: plans.firstOrNull()?.id)
    val remaining = plans.filter { it.id != planId }
    if (!target.isActive || remaining.isEmpty()) {
        return DeletePlanOutcome(true, target.isActive, remaining, emptyList(), remaining.firstOrNull { it.isActive }?.id ?: remaining.firstOrNull()?.id)
    }
    val promoted = remaining.first().copy(isActive = true, updatedAt = nowIso)
    return DeletePlanOutcome(true, true, listOf(promoted) + remaining.drop(1), listOf(promoted), promoted.id)
}

/** Riepilogo testuale di una giornata per la lista editor: "2 esercizi · 7 serie target". */
fun daySummary(day: PlanDayRecord): String =
    "${day.exercises.size} esercizi · ${day.exercises.sumOf { it.targetSets }} serie target"
