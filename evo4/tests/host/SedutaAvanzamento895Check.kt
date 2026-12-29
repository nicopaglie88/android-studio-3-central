import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Lotto 895 (scheda n. 11, fuga dal campo di Nicola 2026-12-29 08:19):
 * dopo «Salta esercizio» (o selezione manuale dalla lista), completato
 * l'esercizio selezionato l'avanzamento automatico al prossimo DEVE
 * riprendere. Regola pura: GymSessionLogic.effectiveSelectedPosition —
 * la selezione vale solo finche' l'esercizio selezionato ha serie
 * aperte; da completato ritorna null e la schermata ricade su
 * currentExercisePosition.
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-29T08:00:00Z", updatedAt = "2026-12-29T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 2, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Squat", 2, "5", 80.0, 120, null),
            PlanExerciseRecord(2, "Rematore", 2, "10", 40.0, 60, null)))),
    )
    var s = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-29", "2026-12-29T08:00:00Z")

    // Nessuna selezione: avanzamento naturale sul primo aperto (invariato).
    check(GymSessionLogic.effectiveSelectedPosition(s, null) == null) { "senza selezione deve restare null" }
    check(GymSessionLogic.currentExercisePosition(s) == 0) { "corrente iniziale 0: ${GymSessionLogic.currentExercisePosition(s)}" }

    // SALTO: Nicola salta Panca (pos 0) -> selezione sullo Squat (pos 1).
    val selDopoSalto = GymSessionLogic.nextExercisePosition(s, 0)
    check(selDopoSalto == 1) { "salto da 0 -> 1: $selDopoSalto" }
    check(GymSessionLogic.effectiveSelectedPosition(s, selDopoSalto) == 1) { "selezione aperta vale 1" }

    // Completa TUTTE le serie dello Squat selezionato: la selezione deve
    // diventare inefficace (null) e l'avanzamento automatico riprendere
    // sul primo esercizio ancora aperto (Panca, pos 0, saltata ma aperta).
    s = toggleSet(s, 1, 0); s = toggleSet(s, 1, 1)
    check(GymSessionLogic.effectiveSelectedPosition(s, selDopoSalto) == null) {
        "selezione su esercizio completato deve scadere: ${GymSessionLogic.effectiveSelectedPosition(s, selDopoSalto)}" }
    check(GymSessionLogic.currentExercisePosition(s) == 0) { "avanzamento automatico -> 0 (Panca aperta)" }

    // SELEZIONE MANUALE dalla lista: stessa classe, stessa regola.
    s = toggleSet(s, 0, 0); s = toggleSet(s, 0, 1) // Panca completata
    check(GymSessionLogic.effectiveSelectedPosition(s, 2) == 2) { "selezione manuale su Rematore aperto vale 2" }
    s = toggleSet(s, 2, 0); s = toggleSet(s, 2, 1) // Rematore completato: seduta tutta chiusa
    check(GymSessionLogic.effectiveSelectedPosition(s, 2) == null) { "selezione manuale su completato deve scadere" }
    check(GymSessionLogic.currentExercisePosition(s) == 2) { "tutti chiusi: corrente = ultimo (2)" }

    // Selezione inesistente (esercizio rimosso): mai un crash, sempre null.
    check(GymSessionLogic.effectiveSelectedPosition(s, 99) == null) { "selezione inesistente -> null" }

    println("SedutaAvanzamento895Check OK: salto->completamento->avanzamento automatico riprende (0), selezione manuale stessa regola, selezione su aperto invariata, inesistente null")
}
