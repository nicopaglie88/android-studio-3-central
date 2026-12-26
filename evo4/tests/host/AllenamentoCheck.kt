import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.allenamento.*

/**
 * Verifica host sezione Allenamento (Fase 4, 2026-12-19). Fixture = scheda
 * "Forza A/B" di WorkoutCheck: Giorno A (Panca 4x8-10@60, Squat 3x5@80),
 * seduta attiva con 3 serie completate (volume 1360 kg), bozza fresca da
 * riprendere, bozza scaduta (2026-12-01, >7g) da NON proporre, completata
 * recente. Stati vuoti onesti senza schede.
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(
            PlanDayRecord(0, "Giorno A", listOf(
                PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
                PlanExerciseRecord(1, "Squat", 3, "5", 80.0, 120, null))),
            PlanDayRecord(1, "Giorno B", emptyList()),
        ),
    )
    var active = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-19", "2026-12-19T10:00:00Z")
    active = active.copy(exercises = active.exercises.map { ex ->
        when (ex.exerciseName) {
            "Panca piana" -> ex.copy(sets = ex.sets.mapIndexed { i, s -> if (i < 2) s.copy(completed = true) else s })
            "Squat" -> ex.copy(sets = ex.sets.mapIndexed { i, s -> if (i == 0) s.copy(completed = true) else s })
            else -> ex
        }
    })
    val draftFresh = active.copy(id = "draft-fresh", status = SessionStatus.DRAFT, sessionDate = "2026-12-15")
    val draftExpired = active.copy(id = "draft-old", status = SessionStatus.DRAFT, sessionDate = "2026-12-01")
    val done = active.copy(id = "done-1", status = SessionStatus.COMPLETED, sessionDate = "2026-12-17",
        endedAt = "2026-12-17T11:00:00Z")

    val state = buildAllenamento(AllenamentoInput(listOf(plan), listOf(active, draftFresh, draftExpired, done), "2026-12-19"))

    check(state.active?.session?.id == active.id) { "attiva in testata: ${state.active}" }
    check(state.header == "Seduta in corso: Giorno A · 3/7 serie") { "header: ${state.header}" }
    check(state.active?.volumeText == "volume 1.360 kg") { "volume: ${state.active?.volumeText}" }
    check(state.resumableDrafts.map { it.session.id } == listOf("draft-fresh")) {
        "bozze: scaduta esclusa -> ${state.resumableDrafts.map { it.session.id }}" }
    check(state.plans.size == 1 && state.plans[0].days.size == 2) { "schede/giornate: ${state.plans}" }
    check(state.plans[0].days[0].summary == "2 esercizi · 7 serie target") { "summary A: ${state.plans[0].days[0].summary}" }
    check(state.plans[0].days[1].summary == "0 esercizi · 0 serie target") { "summary B: ${state.plans[0].days[1].summary}" }
    check(state.recentCompleted.map { it.session.id } == listOf("done-1")) { "recenti: ${state.recentCompleted}" }
    check(state.emptyText == null) { "non vuoto" }

    // Senza seduta attiva: header = prossima giornata A ROTAZIONE della
    // scheda attiva (G7, lotto 607: stessa proposta della card proposta —
    // ultima completata Giorno A -> proposta Giorno B, mai contraddizioni).
    val noActive = buildAllenamento(AllenamentoInput(listOf(plan), listOf(done), "2026-12-19"))
    check(noActive.header == "Prossima: Forza A/B · Giorno B") { "header prossima: ${noActive.header}" }
    check(noActive.active == null && noActive.recentCompleted.size == 1) { "noActive: $noActive" }

    // Vuoto totale: stato onesto, nessuna scheda inventata
    val empty = buildAllenamento(AllenamentoInput(emptyList(), emptyList(), "2026-12-19"))
    check(empty.header.startsWith("Nessuna scheda")) { "header vuoto: ${empty.header}" }
    check(empty.emptyText != null && empty.plans.isEmpty() && empty.active == null) { "vuoto onesto: $empty" }

    println("AllenamentoCheck OK: attiva in testata 3/7 serie volume 1.360 kg, bozza fresca ripresa e scaduta esclusa, scheda Forza A/B 2 giornate (A: 2 esercizi/7 serie target), recenti completate, header prossima giornata, vuoto onesto")
}
