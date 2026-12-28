import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.presuntePesiAtClosure
import it.evoluzione.evo4.ui.seduta.sessionAnalysisLines
import kotlin.math.abs

/**
 * Lotto 845 (E78 residuo — PERSISTENZA del risultato presunte per
 * seduta, metodo chat 5 2026-12-28: «calcolo alla chiusura/prima sync
 * e risultato SALVATO per seduta»). Test scritto PRIMA del codice.
 * - alla chiusura (COMPLETED, durata vera, peso disponibile) il
 *   risultato MET viene calcolato e salvato sulla seduta;
 * - il dettaglio mostra la riga SALVATA anche senza peso corrente e
 *   anche se il peso cambia dopo (risultato congelato alla chiusura);
 * - senza durata o senza peso: nessun salvataggio, nessuna riga;
 * - seduta non completata o risultato gia' salvato: invariata;
 * - riscontro metodo invariato: 88,8 kg x 61 min, MET 3,5 → ~332 kcal.
 */
private fun pesiSession(status: SessionStatus, withTimes: Boolean = true): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-845", planId = null, planDayPosition = null, planDayLabel = "Gambe",
        sessionDate = "2026-12-28",
        startedAt = if (withTimes) "2026-12-28T07:00:00Z" else null,
        endedAt = if (withTimes) "2026-12-28T08:01:00Z" else null,
        status = status, notes = null,
        exercises = listOf(
            SessionExerciseRecord(
                0, "Panca piana", null, null,
                listOf(ExerciseSetRecord(0, 8, 100.0, true, null)),
            ),
        ),
    )

fun main() {
    val w = 88.8

    // CHIUSURA: seduta completata 61 min con peso → risultato salvato.
    val closed = presuntePesiAtClosure(pesiSession(SessionStatus.COMPLETED), w)
    check(closed.presunteKcal != null && abs(closed.presunteKcal!! - 331.8) < 1.5) {
        "chiusura kcal salvate: ${closed.presunteKcal}"
    }
    check(closed.presunteTesto != null && closed.presunteTesto!!.contains("presunte ±30%")) {
        "chiusura testo salvato: ${closed.presunteTesto}"
    }

    // CONGELATO: il dettaglio con la riga salvata la mostra SENZA peso
    // corrente e con un peso DIVERSO resta la riga salvata (332), non
    // il ricalcolo col peso nuovo.
    val linesNoWeight = sessionAnalysisLines(closed, null)
    check(linesNoWeight.any { it == closed.presunteTesto }) {
        "dettaglio senza peso mostra il salvato: $linesNoWeight"
    }
    val linesOtherWeight = sessionAnalysisLines(closed, 70.0)
    check(linesOtherWeight.any { it == closed.presunteTesto }) {
        "dettaglio con peso diverso resta il salvato: $linesOtherWeight"
    }
    check(linesOtherWeight.none { it.contains("262 kcal") }) {
        "nessun ricalcolo col peso nuovo: $linesOtherWeight"
    }

    // UNA SOLA VOLTA: secondo passaggio = invariata (mai ricalcolata).
    val twice = presuntePesiAtClosure(closed, 70.0)
    check(twice.presunteKcal == closed.presunteKcal && twice.presunteTesto == closed.presunteTesto) {
        "gia' salvato = invariato: $twice"
    }

    // SENZA PESO o SENZA DURATA: nessun salvataggio.
    check(presuntePesiAtClosure(pesiSession(SessionStatus.COMPLETED), null).presunteKcal == null) {
        "senza peso nessun salvataggio"
    }
    check(presuntePesiAtClosure(pesiSession(SessionStatus.COMPLETED, withTimes = false), w).presunteKcal == null) {
        "senza durata nessun salvataggio"
    }

    // NON COMPLETATA: invariata.
    check(presuntePesiAtClosure(pesiSession(SessionStatus.ACTIVE), w).presunteKcal == null) {
        "seduta attiva invariata"
    }

    // SENZA RISULTATO SALVATO il dettaglio resta quello di 831/834:
    // riga solo con peso disponibile.
    val plain = pesiSession(SessionStatus.COMPLETED)
    check(sessionAnalysisLines(plain, null).none { it.contains("presunte") }) {
        "senza salvato e senza peso: nessuna riga"
    }
    check(sessionAnalysisLines(plain, w).any { it.contains("presunte ±30%") }) {
        "senza salvato ma con peso: riga calcolata (831)"
    }
    println("SEDUTA-PRESUNTE-PERSIST-E78-OK")
}
