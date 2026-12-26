import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Verifica host dettaglio seduta (Fase 4, 2026-12-19). Stessa fixture di
 * AllenamentoCheck: scheda Forza A/B, Giorno A (Panca 4x8-10@60, Squat 3x5@80).
 * Toggle serie, volume solo completate, update reps/kg, chiusura solo con
 * >=1 serie completata, seduta chiusa immutabile.
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Squat", 3, "5", 80.0, 120, null)))),
    )
    var s = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-19", "2026-12-19T10:00:00Z")

    var state = buildSeduta(s)
    check(state.header == "Giorno A · 19 dicembre") { "header: ${state.header}" }
    check(state.progressText == "0/7 serie completate") { "progresso vuoto: ${state.progressText}" }
    check(state.volumeText == null && !state.canClose) { "vuota non chiudibile: canClose=${state.canClose}" }
    check(state.exercises.size == 2 && state.exercises[0].sets.size == 4) { "blocchi: ${state.exercises.size}" }
    check(state.exercises[0].sets[0].detailText == "8 reps · 60 kg") { "dettaglio serie: ${state.exercises[0].sets[0].detailText}" }
    check(closeSession(s, "2026-12-19T11:00:00Z") == s) { "chiusura vuota deve essere rifiutata" }

    // Completa 2 serie Panca + 1 Squat (come AllenamentoCheck: volume atteso 1.360 kg)
    s = toggleSet(s, 0, 0); s = toggleSet(s, 0, 1); s = toggleSet(s, 1, 0)
    state = buildSeduta(s)
    check(state.progressText == "3/7 serie completate") { "progresso: ${state.progressText}" }
    check(state.volumeText == "volume 1.360 kg") { "volume: ${state.volumeText}" }
    check(state.canClose) { "chiudibile con serie completate" }
    check(state.exercises[0].progressText == "2/4 serie" && state.exercises[1].volumeText == "volume 400 kg") {
        "blocchi progresso/volume: ${state.exercises}" }

    // Toggle indietro: la stessa serie torna non completata, nessun duplicato
    val back = toggleSet(s, 0, 0)
    check(buildSeduta(back).progressText == "2/7 serie completate") { "toggle indietro: ${buildSeduta(back).progressText}" }

    // Update reps/kg su serie non completata: dettaglio aggiornato, volume invariato finche' non completata
    val upd = updateSet(s, 0, 2, 9, 62.5)
    check(buildSeduta(upd).exercises[0].sets[2].detailText == "9 reps · 62,5 kg") {
        "update: ${buildSeduta(upd).exercises[0].sets[2].detailText}" }
    check(buildSeduta(upd).volumeText == "volume 1.360 kg") { "volume dopo update: ${buildSeduta(upd).volumeText}" }

    // Chiusura: COMPLETED con endedAt, poi immutabile
    val closed = closeSession(s, "2026-12-19T11:30:00Z")
    check(closed.status == SessionStatus.COMPLETED && closed.endedAt == "2026-12-19T11:30:00Z") { "chiusa: $closed" }
    check(buildSeduta(closed).isClosed && !buildSeduta(closed).canClose) { "stato chiusa" }
    check(toggleSet(closed, 0, 2) == closed && updateSet(closed, 0, 2, 1, 1.0) == closed) { "chiusa immutabile" }
    check(closeSession(closed, "2026-12-19T12:00:00Z") == closed) { "doppia chiusura invariata" }

    println("SedutaCheck OK: header Giorno A, 0/7 non chiudibile, toggle 3/7 volume 1.360 kg, toggle indietro 2/7, update 9 reps · 62,5 kg senza volume, chiusura COMPLETED con endedAt e immutabilita'")
}
