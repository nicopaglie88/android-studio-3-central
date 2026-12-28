import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.PresunteCardioInput
import it.evoluzione.evo4.ui.seduta.cardioTrimp
import it.evoluzione.evo4.ui.seduta.presunteCardioAtClosure
import kotlin.math.abs

/**
 * Lotto 857 (E78 residuo — sforzo TRIMP con chiamante, metodo chat 5
 * 2026-12-28). Test scritto PRIMA del codice.
 * - cardioTrimp Banister: M (0,64·e^1,92d) e F (0,86·e^1,67d) con
 *   coefficienti sesso-specifici; a riposo = 0.
 * - chiusura Cardio Keytel + FC a riposo reale: il testo salvato
 *   dichiara «Sforzo TRIMP: N AU» (solo dettaglio, mai kcal);
 * - senza FC a riposo, o col ripiego Fitbit: testo invariato (nessun
 *   TRIMP inventato).
 * Riscontri: riposo 60, età 38 (FCmax Tanaka 181,4), 150 bpm × 60 min:
 * M d=0,741 → ~118 AU; F → ~132 AU.
 */
private fun cardioSession(): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-857", planId = null, planDayPosition = null, planDayLabel = "Cardio",
        sessionDate = "2026-12-28",
        startedAt = "2026-12-28T08:20:00Z",
        endedAt = "2026-12-28T09:20:00Z",
        status = SessionStatus.COMPLETED, notes = null,
        exercises = emptyList(),
    )

fun main() {
    val serie = List(60) { 150.0 }

    // TRIMP puro, coefficienti per sesso.
    val trimpM = cardioTrimp(serie, 60.0, null, 38, true)
    check(abs(trimpM - 118.2) < 3.0) { "TRIMP M: $trimpM" }
    val trimpF = cardioTrimp(serie, 60.0, null, 38, false)
    check(abs(trimpF - 131.9) < 3.0) { "TRIMP F: $trimpF" }
    check(cardioTrimp(List(60) { 60.0 }, 60.0, null, 38, true) == 0.0) { "TRIMP a riposo = 0" }

    // CHIUSURA con FC a riposo: TRIMP dichiarato nel testo salvato.
    val closed = presunteCardioAtClosure(
        cardioSession(),
        PresunteCardioInput(serie, 88.8, 38, true, 1759.0, null, restingHrBpm = 60.0),
    )
    check(closed.presunteTesto != null && closed.presunteTesto!!.contains("Sforzo TRIMP: 118 AU")) {
        "testo con TRIMP: ${closed.presunteTesto}"
    }
    check(closed.presunteKcal != null && abs(closed.presunteKcal!! - 929.8) < 3.0) {
        "kcal invariate col TRIMP: ${closed.presunteKcal}"
    }

    // SENZA FC a riposo: testo identico a prima (nessun TRIMP).
    val noRest = presunteCardioAtClosure(
        cardioSession(), PresunteCardioInput(serie, 88.8, 38, true, 1759.0, null),
    )
    check(noRest.presunteTesto != null && !noRest.presunteTesto!!.contains("TRIMP")) {
        "senza riposo niente TRIMP: ${noRest.presunteTesto}"
    }

    // RIPIEGO FITBIT (copertura scarsa): nessun TRIMP anche con riposo.
    val serieScarsa = List(60) { if (it < 10) 150.0 else null }
    val ripiego = presunteCardioAtClosure(
        cardioSession(),
        PresunteCardioInput(serieScarsa, 88.8, 38, true, 1759.0, 357.0, restingHrBpm = 60.0),
    )
    check(ripiego.presunteTesto != null && !ripiego.presunteTesto!!.contains("TRIMP")) {
        "ripiego Fitbit senza TRIMP: ${ripiego.presunteTesto}"
    }

    println("SedutaTrimpClosureE78Check OK")
}
