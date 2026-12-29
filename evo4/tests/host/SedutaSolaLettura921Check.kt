import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Lotto 921 (A3/T6-36, dossier unico 2026-12-29): il dettaglio di una
 * seduta CONCLUSa e' SOLA LETTURA.
 * - liveHrAllowed: COMPLETED = false (il BLE NON si arma dallo Storico),
 *   ACTIVE/DRAFT = true (monitoraggio in seduta invariato, I-ALL-01);
 * - buildSeduta su COMPLETED: isClosed = true, closeAction NONE;
 * - regressione immutabilita': toggle/update/remove/prefill su una
 *   COMPLETED la lasciano invariata (la sola lettura e' anche nei dati,
 *   non solo nella vista).
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-29T08:00:00Z", updatedAt = "2026-12-29T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 2, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Squat", 2, "5", 80.0, 120, null)))),
    )
    var s = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-29", "2026-12-29T08:00:00Z")

    // Seduta in corso/bozza: monitoraggio live ammesso.
    check(liveHrAllowed(s)) { "DRAFT: liveHrAllowed deve essere true" }
    s = s.copy(status = SessionStatus.ACTIVE)
    check(liveHrAllowed(s)) { "ACTIVE: liveHrAllowed deve essere true" }

    // Completa una serie e chiudi la seduta.
    s = toggleSet(s, 0, 0)
    val closed = closeSession(s, "2026-12-29T09:00:00Z")
    check(closed.status == SessionStatus.COMPLETED) { "chiusura -> COMPLETED" }

    // SOLA LETTURA: niente BLE, stato chiuso dichiarato.
    check(!liveHrAllowed(closed)) { "COMPLETED: liveHrAllowed deve essere false (BLE non si arma)" }
    val state = buildSeduta(closed, null, emptyMap(), null)
    check(state.isClosed) { "buildSeduta COMPLETED: isClosed=true" }
    check(state.closeAction == SedutaCloseAction.NONE) { "COMPLETED: closeAction NONE" }
    check(!state.canClose) { "COMPLETED: canClose=false" }

    // Immutabilita' (regressione): nessuna via di modifica la tocca.
    check(toggleSet(closed, 0, 1) == closed) { "toggleSet su COMPLETED = invariata" }
    check(updateSet(closed, 0, 1, 99, 999.0) == closed) { "updateSet su COMPLETED = invariata" }
    check(removeExercise(closed, 0) == closed) { "removeExercise su COMPLETED = invariata" }
    check(prefillFromPrevious(closed, s) == closed) { "prefill su COMPLETED = invariata" }

    println("SedutaSolaLettura921Check OK: COMPLETED sola lettura (liveHrAllowed=false, isClosed, immutabile), ACTIVE/DRAFT live ammesso")
}
