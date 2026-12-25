import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.ui.allenamento.AllenamentoInput
import it.evoluzione.evo4.ui.allenamento.PesiStartChoiceLogic
import it.evoluzione.evo4.ui.allenamento.PesiStartKind
import it.evoluzione.evo4.ui.allenamento.buildAllenamento

/** Lotto 535: avvio PESI in un unico punto — libera o giornata della scheda attiva, proposta marcata. */
fun main() {
    val dayA = PlanDayRecord(0, "Giorno A", listOf(
        PlanExerciseRecord(0, "Panca piana", 4, "6-8", 80.0, 120, null),
    ))
    val dayB = PlanDayRecord(1, "Giorno B", listOf(
        PlanExerciseRecord(0, "Squat", 5, "5", 100.0, 180, null),
        PlanExerciseRecord(1, "Stacco", 3, "5", 120.0, 180, null),
    ))
    val plan = WorkoutPlanRecord("p1", "Scheda Gennaio", null, true,
        "2026-12-01T00:00:00Z", "2026-12-01T00:00:00Z", listOf(dayA, dayB))

    // Con scheda attiva: prima la libera, poi le giornate in ordine; la
    // proposta (nessuna completata -> prima giornata) e' marcata.
    val opts = PesiStartChoiceLogic.options(plan, emptyList(), "2026-12-25")
    check(opts.size == 3) { "535: attese 3 opzioni, trovate ${opts.size}" }
    check(opts[0].kind == PesiStartKind.MANUAL && opts[0].planId == null) { "535: prima opzione = libera" }
    check(opts[1].kind == PesiStartKind.PLAN_DAY && opts[1].dayPosition == 0 && opts[1].isProposed) {
        "535: Giorno A proposta marcata: ${opts[1]}" }
    check(opts[2].dayPosition == 1 && !opts[2].isProposed && opts[2].planId == "p1") { "535: Giorno B presente non proposta" }
    check(opts[2].detail.contains("2 esercizi · 8 serie")) { "535: dettaglio giornata con conteggi: ${opts[2].detail}" }
    check(PesiStartChoiceLogic.hasPlanChoice(opts)) { "535: hasPlanChoice vero" }
    check(PesiStartChoiceLogic.proposedOption(opts)?.dayPosition == 0) { "535: proposedOption = Giorno A" }

    // Senza scheda: solo la libera, nessuna giornata inventata.
    val noPlan = PesiStartChoiceLogic.options(null, emptyList(), "2026-12-25")
    check(noPlan.size == 1 && noPlan[0].kind == PesiStartKind.MANUAL && !PesiStartChoiceLogic.hasPlanChoice(noPlan)) {
        "535: senza scheda solo libera: $noPlan" }

    // Scheda senza giornate: solo la libera.
    val emptyPlan = PesiStartChoiceLogic.options(plan.copy(days = emptyList()), emptyList(), "2026-12-25")
    check(emptyPlan.size == 1 && !PesiStartChoiceLogic.hasPlanChoice(emptyPlan)) { "535: scheda vuota solo libera" }

    // Lo stato Allenamento porta le stesse opzioni (scheda attiva).
    val state = buildAllenamento(AllenamentoInput(listOf(plan), emptyList(), "2026-12-25"))
    check(state.pesiStartOptions.size == 3 && state.pesiStartOptions[1].isProposed) {
        "535: stato con opzioni avvio PESI: ${state.pesiStartOptions}" }
    println("PesiStartChoice535Check OK")
}
