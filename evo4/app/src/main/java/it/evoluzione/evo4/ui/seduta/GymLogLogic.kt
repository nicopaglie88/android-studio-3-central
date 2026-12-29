package it.evoluzione.evo4.ui.seduta

import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Registrazione in palestra (lotto 495, pacchetto Allenamento+Home
 * punto A): pesi della SESSIONE PRECEDENTE a fianco e inserimento
 * rapido dei pesi — logica pura, verificabile su host.
 *
 * Regole:
 * - «precedente» = l'ultima seduta COMPLETATA diversa da questa,
 *   stessa scheda+giornata se la seduta e' da scheda; altrimenti la
 *   piu' recente completata che condivide almeno un esercizio;
 *   mai la seduta stessa, mai bozze/in corso (dati non consolidati);
 * - a fianco si mostrano SOLO i pesi reali registrati allora (serie
 *   completate; se nessuna completata, le serie con un peso scritto);
 * - inserimento rapido: passo fisso 2,5 kg, base = peso attuale della
 *   serie, altrimenti peso precedente corrispondente, altrimenti
 *   target scheda, altrimenti 0; mai sotto zero; arrotondato a 0,5.
 */
const val QUICK_STEP_KG: Double = 2.5

fun previousSessionFor(
    current: WorkoutSessionRecord, all: List<WorkoutSessionRecord>,
): WorkoutSessionRecord? {
    val candidates = all.filter {
        it.id != current.id && it.status == SessionStatus.COMPLETED
    }
    fun key(s: WorkoutSessionRecord) = "${s.sessionDate}|${s.endedAt ?: s.startedAt ?: ""}"
    val sameDay = candidates.filter {
        current.planId != null && it.planId == current.planId &&
            it.planDayPosition == current.planDayPosition
    }
    if (sameDay.isNotEmpty()) return sameDay.maxByOrNull { key(it) }
    val currentNames = current.exercises.map { it.exerciseName.lowercase() }.toSet()
    return candidates.filter { s ->
        s.exercises.any { it.exerciseName.lowercase() in currentNames }
    }.maxByOrNull { key(it) }
}

/**
 * Pesi reali della seduta precedente, per nome esercizio: una lista per esercizio.
 * Lotto 924 (A5/T6-40): se viene passata la seduta CORRENTE, ogni peso
 * e' convertito nella sua convenzione singolo-manubrio (funzione pura
 * in SedutaLogic); senza seduta corrente, lettura grezza storica.
 */
fun previousWeightsByExercise(
    prev: WorkoutSessionRecord?, current: WorkoutSessionRecord? = null,
): Map<String, List<Double>> {
    if (prev == null) return emptyMap()
    val currentFlags = current?.exercises
        ?.associate { it.exerciseName.lowercase() to it.singleDumbbell } ?: emptyMap()
    return prev.exercises.mapNotNull { ex ->
        val completed = ex.sets.filter { it.completed && it.weightKg != null }
        val source = if (completed.isNotEmpty()) completed else ex.sets.filter { it.weightKg != null }
        val currentSingle = currentFlags[ex.exerciseName.lowercase()]
        val weights = source.mapNotNull { it.weightKg }.map { kg ->
            if (currentSingle == null) kg else previousWeightInCurrentConvention(
                kg, ex.singleDumbbell, currentSingle)
        }
        if (weights.isEmpty()) null else ex.exerciseName.lowercase() to weights
    }.toMap()
}

/** Riga «a fianco» per un esercizio: «Prec. 15/12: 40 · 40 · 37,5 kg». Null = niente da mostrare. */
fun previousLine(
    exerciseName: String, prev: WorkoutSessionRecord?,
    current: WorkoutSessionRecord? = null,
): String? {
    if (prev == null) return null
    val weights = previousWeightsByExercise(prev, current)[exerciseName.lowercase()] ?: return null
    val date = prev.sessionDate
    val short = if (date.length >= 10) "${date.substring(8, 10)}/${date.substring(5, 7)}" else date
    val joined = weights.joinToString(" · ") { fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1) }
    return "Prec. $short: $joined kg"
}

/**
 * Peso dopo un tocco rapido (+/-): [steps] passi da 2,5 kg a partire
 * dalla base migliore disponibile. Risultato >= 0, multiplo di 0,5.
 */
fun quickAdjustWeight(currentKg: Double?, previousKg: Double?, targetKg: Double?, steps: Int): Double {
    val base = currentKg ?: previousKg ?: targetKg ?: 0.0
    val raw = (base + steps * QUICK_STEP_KG).coerceAtLeast(0.0)
    return kotlin.math.round(raw * 2) / 2.0
}

/** Peso precedente della serie in posizione [setPosition] per [exerciseName], se esiste. */
fun previousWeightFor(
    exerciseName: String, setPosition: Int, prev: WorkoutSessionRecord?,
    current: WorkoutSessionRecord? = null,
): Double? = previousWeightsByExercise(prev, current)[exerciseName.lowercase()]?.getOrNull(setPosition)
