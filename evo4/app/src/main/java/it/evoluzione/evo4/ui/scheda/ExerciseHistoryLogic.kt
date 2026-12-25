package it.evoluzione.evo4.ui.scheda

import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Dettaglio esercizio e STORICO per esercizio nell'apertura scheda
 * (Nicola, collaudo in palestra sulla 837, 2026-12-25 07:27):
 * - la riga esercizio dell'editor mostrava solo «serie×reps» (+ kg se
 *   presenti): mancava il dettaglio PAUSA pur presente nei dati
 *   (restSeconds, letto dai PDF) — [exerciseRowText] lo include
 *   sempre quando presente, insieme a peso target e note;
 * - lo storico per esercizio NON esisteva in apertura scheda:
 *   [historyFor] raccoglie dalle sedute COMPLETATE le prestazioni
 *   passate dello stesso esercizio (nome normalizzato: maiuscole e
 *   spazi non contano), dalla piu' recente, solo serie completate;
 *   mai dati inventati: esercizio mai eseguito = storico vuoto e la
 *   schermata non mostra nulla.
 * Logica pura, verificabile su host.
 */

/** Riga completa di un esercizio di scheda: nome — serie × reps · pausa · kg · note. */
fun exerciseRowText(ex: PlanExerciseRecord): String {
    val sb = StringBuilder(ex.exerciseName)
    sb.append(" — ").append(ex.targetSets).append("×").append(ex.targetReps?.takeIf { it.isNotBlank() } ?: "N/D")
    ex.restSeconds?.let { sb.append(" · pausa ").append(it).append("s") }
    ex.targetWeightKg?.let { sb.append(" · ").append(fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1)).append(" kg") }
    ex.notes?.takeIf { it.isNotBlank() }?.let { sb.append(" · ").append(it) }
    return sb.toString()
}

data class ExerciseHistoryEntry(
    /** Data della seduta (yyyy-MM-dd). */
    val dateIso: String,
    /** Giornata di scheda della seduta, se registrata. */
    val dayLabel: String?,
    /** Serie completate dell'esercizio in quella seduta. */
    val completedSets: Int,
    /** Peso massimo tra le serie completate; null se mai pesi registrati. */
    val bestWeightKg: Double?,
    /** Volume (reps × kg) delle serie completate. */
    val volumeKg: Double,
)

/** Nome esercizio normalizzato per il confronto storico. */
fun normalizeExerciseName(name: String): String = name.trim().lowercase()

/** Storico di [exerciseName] dalle sedute completate, piu' recente prima, max [maxEntries]. */
fun historyFor(
    exerciseName: String,
    sessions: List<WorkoutSessionRecord>,
    maxEntries: Int = 3,
): List<ExerciseHistoryEntry> {
    val key = normalizeExerciseName(exerciseName)
    if (key.isEmpty()) return emptyList()
    return sessions
        .filter { it.status == SessionStatus.COMPLETED }
        .sortedWith(compareByDescending<WorkoutSessionRecord> { it.sessionDate }.thenByDescending { it.endedAt ?: "" })
        .mapNotNull { s ->
            val ex = s.exercises.firstOrNull { normalizeExerciseName(it.exerciseName) == key }
                ?: return@mapNotNull null
            val done = ex.sets.filter { it.completed }
            if (done.isEmpty()) return@mapNotNull null
            ExerciseHistoryEntry(
                dateIso = s.sessionDate,
                dayLabel = s.planDayLabel,
                completedSets = done.size,
                bestWeightKg = done.mapNotNull { it.weightKg }.maxOrNull(),
                volumeKg = ex.volumeKg,
            )
        }
        .take(maxEntries)
}

/** Riga di storico leggibile: «20/12 · max 62,5 kg · 4 serie · vol 1.980 kg» (parti assenti omesse). */
fun historyLine(entry: ExerciseHistoryEntry): String {
    val parts = mutableListOf<String>()
    // Data in formato italiano breve gg/mm dai campi ISO (nessun parsing data).
    val d = entry.dateIso
    parts += if (d.length >= 10) "${d.substring(8, 10)}/${d.substring(5, 7)}" else d
    entry.bestWeightKg?.let { parts += "max ${fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1)} kg" }
    parts += "${entry.completedSets} serie"
    if (entry.volumeKg > 0.0) parts += "vol ${fmtDecIT(entry.volumeKg, if (entry.volumeKg % 1.0 == 0.0) 0 else 1)} kg"
    return parts.joinToString(" · ")
}
