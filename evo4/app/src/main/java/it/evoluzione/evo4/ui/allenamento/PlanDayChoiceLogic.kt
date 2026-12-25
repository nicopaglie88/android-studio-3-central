package it.evoluzione.evo4.ui.allenamento

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Scelta del giorno di allenamento (Nicola, 2026-12-24 23:41) — logica
 * pura, verificabile su host. Regole:
 * - la Home PROPONE una giornata della scheda attiva, ma il consiglio
 *   non vincola mai: Nicola sceglie quando allenarsi e quale giornata;
 * - proposta: (a) se una giornata dichiara nel nome il giorno della
 *   settimana corrente (es. «LUNEDI - GAMBE A» dei PDF importati),
 *   quella; (b) altrimenti rotazione: la giornata successiva all'ultima
 *   effettivamente COMPLETATA di quella scheda (con avvolgimento);
 *   (c) nessuna seduta completata -> prima giornata;
 * - la scelta esplicita di Nicola per la data SOVRASCRIVE la proposta
 *   solo per quella data; la rotazione successiva riparte comunque
 *   dall'ultima giornata effettivamente completata, mai dalla scelta;
 * - scheda senza giornate: nessun giorno proposto, dichiarato dal
 *   chiamante (mai giornate inventate).
 */
object PlanDayChoiceLogic {

    private val WEEKDAY_KEYS: List<Pair<String, DayOfWeek>> = listOf(
        "LUNEDI" to DayOfWeek.MONDAY,
        "MARTEDI" to DayOfWeek.TUESDAY,
        "MERCOLEDI" to DayOfWeek.WEDNESDAY,
        "GIOVEDI" to DayOfWeek.THURSDAY,
        "VENERDI" to DayOfWeek.FRIDAY,
        "SABATO" to DayOfWeek.SATURDAY,
        "DOMENICA" to DayOfWeek.SUNDAY,
    )

    /** Normalizza maiuscole e accenti per il confronto sulle etichette. */
    fun normalizeLabel(label: String): String {
        val upper = label.uppercase()
        val sb = StringBuilder(upper.length)
        for (c in upper) {
            sb.append(
                when (c) {
                    'À', 'Á' -> 'A'
                    'È', 'É' -> 'E'
                    'Ì', 'Í' -> 'I'
                    'Ò', 'Ó' -> 'O'
                    'Ù', 'Ú' -> 'U'
                    else -> c
                },
            )
        }
        return sb.toString()
    }

    /** Giorno della settimana dichiarato nell'etichetta, se presente. */
    fun weekdayDeclaredIn(label: String): DayOfWeek? {
        val norm = normalizeLabel(label)
        return WEEKDAY_KEYS.firstOrNull { (key, _) -> norm.contains(key) }?.second
    }

    /** Giornate della scheda in ordine di posizione (copia ordinata). */
    fun orderedDays(plan: WorkoutPlanRecord): List<PlanDayRecord> =
        plan.days.sortedBy { it.position }

    /** Ultima seduta COMPLETATA di questa scheda, per data e poi per fine. */
    fun lastCompleted(plan: WorkoutPlanRecord, sessions: List<WorkoutSessionRecord>): WorkoutSessionRecord? =
        sessions.filter { it.planId == plan.id && it.status == SessionStatus.COMPLETED }
            .sortedWith(compareBy<WorkoutSessionRecord> { it.sessionDate }.thenBy { it.endedAt ?: "" })
            .lastOrNull()

    /**
     * Giornata proposta per [todayIso]: prima il giorno della settimana
     * dichiarato, poi la rotazione dall'ultima completata.
     */
    fun proposedDay(plan: WorkoutPlanRecord, sessions: List<WorkoutSessionRecord>, todayIso: String): PlanDayRecord? {
        val days = orderedDays(plan)
        if (days.isEmpty()) return null
        val todayDow = runCatching { LocalDate.parse(todayIso).dayOfWeek }.getOrNull()
        if (todayDow != null) {
            days.firstOrNull { weekdayDeclaredIn(it.label) == todayDow }?.let { return it }
        }
        val last = lastCompleted(plan, sessions) ?: return days.first()
        val lastPos = last.planDayPosition ?: return days.first()
        val idx = days.indexOfFirst { it.position == lastPos }
        if (idx < 0) return days.first()
        return days[(idx + 1) % days.size]
    }

    /**
     * Giornata effettiva per la data: la scelta esplicita di Nicola
     * ([chosenPosition], se e' una giornata della scheda) vince sulla
     * proposta; senza scelta vale la proposta.
     */
    fun effectiveDay(
        plan: WorkoutPlanRecord,
        sessions: List<WorkoutSessionRecord>,
        todayIso: String,
        chosenPosition: Int?,
    ): PlanDayRecord? {
        val days = orderedDays(plan)
        if (days.isEmpty()) return null
        if (chosenPosition != null) {
            days.firstOrNull { it.position == chosenPosition }?.let { return it }
        }
        return proposedDay(plan, sessions, todayIso)
    }

    /** Vero se la scelta esplicita differisce dalla proposta. */
    fun isOverride(plan: WorkoutPlanRecord, sessions: List<WorkoutSessionRecord>, todayIso: String, chosenPosition: Int?): Boolean {
        if (chosenPosition == null) return false
        val proposed = proposedDay(plan, sessions, todayIso) ?: return false
        return chosenPosition != proposed.position &&
            orderedDays(plan).any { it.position == chosenPosition }
    }

    /**
     * Nota da registrare nella seduta quando Nicola avvia una giornata
     * diversa dalla proposta: la giornata registrata e' quella scelta,
     * dichiarata nella seduta stessa. Null se avvia la proposta.
     */
    fun sessionNoteForChoice(plan: WorkoutPlanRecord, sessions: List<WorkoutSessionRecord>, todayIso: String, chosenPosition: Int): String? {
        if (!isOverride(plan, sessions, todayIso, chosenPosition)) return null
        val proposed = proposedDay(plan, sessions, todayIso) ?: return null
        val chosen = orderedDays(plan).firstOrNull { it.position == chosenPosition } ?: return null
        return "Giornata scelta da Nicola: ${chosen.label} (proposta: ${proposed.label})"
    }

    /** Righe di sola lettura della scheda teorica di una giornata. */
    fun theoreticalLines(day: PlanDayRecord): List<String> =
        day.exercises.sortedBy { it.position }.map { ex ->
            val sb = StringBuilder(ex.exerciseName)
            sb.append(" — ").append(ex.targetSets).append(" × ").append(ex.targetReps?.takeIf { it.isNotBlank() } ?: "—")
            ex.restSeconds?.let { sb.append(" · pausa ").append(it).append("s") }
            ex.targetWeightKg?.let {
                sb.append(" · ").append(fmtDecIT(it, if (it % 1.0 == 0.0) 0 else 1)).append(" kg")
            }
            ex.notes?.takeIf { it.isNotBlank() }?.let { sb.append(" · ").append(it) }
            sb.toString()
        }

    /** Intestazione breve della teorica: «Label · N esercizi · M serie». */
    fun theoreticalSummary(day: PlanDayRecord): String =
        "${day.exercises.size} esercizi · ${day.exercises.sumOf { it.targetSets }} serie"
}
