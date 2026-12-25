package it.evoluzione.evo4.ui.seduta

import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Logica pura del dettaglio seduta — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole oneste:
 * - progresso e volume contano SOLO le serie completate (come Allenamento);
 * - una seduta COMPLETED e' immutabile: toggle/modifiche la lasciano invariata;
 * - la chiusura richiede almeno una serie completata: chiudere una seduta
 *   vuota non e' consentito (sarebbe un dato falso nello storico); a 0
 *   serie il pulsante principale diventa «Annulla seduta» (lotto 597);
 * - reps/kg null restano N/D nel testo, mai zero inventati.
 */
data class SetRow(
    val exercisePosition: Int,
    val setPosition: Int,
    val label: String,
    val detailText: String,
    val completed: Boolean,
)

data class ExerciseBlock(
    val position: Int,
    val name: String,
    val restText: String?,
    val progressText: String,
    val volumeText: String?,
    val sets: List<SetRow>,
    /** Pesi della sessione precedente a fianco (lotto 495): null = nessun precedente. */
    val previousText: String? = null,
)

/** Azione del pulsante principale a fondo seduta (lotto 597, S2). */
enum class SedutaCloseAction { CLOSE, CANCEL, NONE }

data class SedutaState(
    val session: WorkoutSessionRecord,
    val header: String,
    val progressText: String,
    val volumeText: String?,
    val exercises: List<ExerciseBlock>,
    val canClose: Boolean,
    val closeHint: String,
    val isClosed: Boolean,
    /** Lotto 597 (S2): a 0 serie il pulsante principale ANNULLA la seduta. */
    val closeAction: SedutaCloseAction = SedutaCloseAction.NONE,
    val closeLabel: String = "Chiudi seduta",
)

private fun setDetail(reps: Int?, weightKg: Double?): String {
    val r = reps?.toString() ?: "N/D"
    val w = weightKg?.let { "${fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1)} kg" } ?: "N/D"
    return "$r reps · $w"
}

fun buildSeduta(
    session: WorkoutSessionRecord,
    previous: WorkoutSessionRecord? = null,
): SedutaState {
    val title = session.planDayLabel ?: "Seduta libera"
    val blocks = session.exercises.sortedBy { it.position }.map { ex ->
        ExerciseBlock(
            position = ex.position,
            name = ex.exerciseName,
            previousText = previousLine(ex.exerciseName, previous),
            restText = ex.restSeconds?.let { "recupero ${it}s" },
            progressText = "${ex.completedSets}/${ex.sets.size} serie",
            volumeText = if (ex.volumeKg > 0.0)
                "volume ${fmtDecIT(ex.volumeKg, if (ex.volumeKg % 1.0 == 0.0) 0 else 1)} kg" else null,
            sets = ex.sets.sortedBy { it.position }.map { s ->
                SetRow(ex.position, s.position, "Serie ${s.position + 1}",
                    setDetail(s.reps, s.weightKg), s.completed)
            },
        )
    }
    val closed = session.status == SessionStatus.COMPLETED
    val canClose = !closed && session.completedSets > 0
    // Lotto 597 (S2, collaudo 2026-12-25 19:24): una seduta a 0 serie non
    // si chiude ma si ANNULLA (eliminazione con conferma) — mai una
    // seduta senza via d'uscita.
    val closeAction = when {
        closed -> SedutaCloseAction.NONE
        session.completedSets > 0 -> SedutaCloseAction.CLOSE
        else -> SedutaCloseAction.CANCEL
    }
    return SedutaState(
        session = session,
        header = "$title · ${session.sessionDate}",
        progressText = "${session.completedSets}/${session.totalSets} serie completate",
        volumeText = if (session.totalVolumeKg > 0.0)
            "volume ${fmtDecIT(session.totalVolumeKg, if (session.totalVolumeKg % 1.0 == 0.0) 0 else 1)} kg" else null,
        exercises = blocks,
        canClose = canClose,
        closeHint = when {
            closed -> "Seduta completata${session.endedAt?.let { " · chiusa $it" } ?: ""}"
            session.completedSets == 0 -> "Nessuna serie completata: puoi annullare la seduta, viene eliminata"
            else -> "Chiudi la seduta: restera' nello storico come completata"
        },
        isClosed = closed,
        closeAction = closeAction,
        closeLabel = when (closeAction) {
            SedutaCloseAction.CANCEL -> "Annulla seduta"
            SedutaCloseAction.NONE -> "Seduta completata"
            else -> "Chiudi seduta"
        },
    )
}

/** Inverte lo stato completata di una serie. Seduta chiusa = invariata. */
fun toggleSet(session: WorkoutSessionRecord, exercisePosition: Int, setPosition: Int): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    return session.copy(exercises = session.exercises.map { ex ->
        if (ex.position != exercisePosition) ex else ex.copy(
            sets = ex.sets.map { s -> if (s.position == setPosition) s.copy(completed = !s.completed) else s })
    })
}

/** Aggiorna reps/kg di una serie (null ammessi = N/D). Seduta chiusa = invariata. */
fun updateSet(
    session: WorkoutSessionRecord, exercisePosition: Int, setPosition: Int,
    reps: Int?, weightKg: Double?,
): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED) return session
    return session.copy(exercises = session.exercises.map { ex ->
        if (ex.position != exercisePosition) ex else ex.copy(
            sets = ex.sets.map { s -> if (s.position == setPosition) s.copy(reps = reps, weightKg = weightKg) else s })
    })
}

/**
 * Eliminazione seduta (lotto 539, dal collaudo sul campo del 2026-12-25:
 * le sedute non si potevano eliminare dall'interfaccia): ritorna la lista
 * senza la seduta indicata; id assente = lista invariata. La cancellazione
 * fisica (Room) e la propagazione Neon restano a ViewModel/repository.
 */
fun sessionsAfterDelete(
    sessions: List<WorkoutSessionRecord>, sessionId: String,
): List<WorkoutSessionRecord> = sessions.filter { it.id != sessionId }

/**
 * Inserimento peso DIRETTO numerico in seduta (lotto 540, dal collaudo sul
 * campo del 2026-12-25: esistevano solo gli stepper ±2,5 kg): interpreta
 * il testo digitato (virgola o punto decimale) e ritorna il peso in kg,
 * oppure null se il testo non e' un numero valido nell'intervallo
 * 0..1000 kg — mai un valore inventato o troncato in silenzio.
 */
fun parseDirectWeight(text: String): Double? {
    val clean = text.trim().replace(',', '.')
    if (clean.isEmpty()) return null
    val value = clean.toDoubleOrNull() ?: return null
    return value.takeIf { it.isFinite() && it in 0.0..1000.0 }
}

/**
 * Chiude la seduta: COMPLETED con endedAt, solo se attiva/bozza e con almeno
 * una serie completata. Altrimenti ritorna la seduta invariata.
 */
fun closeSession(session: WorkoutSessionRecord, endedAtIso: String): WorkoutSessionRecord {
    if (session.status == SessionStatus.COMPLETED || session.completedSets == 0) return session
    return session.copy(status = SessionStatus.COMPLETED, endedAt = endedAtIso)
}
