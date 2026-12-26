import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.allenamento.*
import java.io.File

/** Lotto 607: pagina Allenamento «Palestra» (mockup 14 approvato) + G3/G6/G7. */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "p1", name = "nuova", notes = null, isActive = true,
        createdAt = "2026-12-20T08:00:00Z", updatedAt = "2026-12-20T08:00:00Z",
        days = listOf(
            PlanDayRecord(0, "Lunedì - gambe a", listOf(
                PlanExerciseRecord(0, "Squat", 3, "5", 80.0, 90, null),
                PlanExerciseRecord(1, "Leg press", 2, "10", null, 150, null))),
            PlanDayRecord(1, "Venerdì - parte superiore b", listOf(
                PlanExerciseRecord(0, "Rematore", 3, "8-12", 40.0, 150, null))),
        ),
    )
    // Ultima completata = Lunedì (pos 0) -> proposta a rotazione = Venerdì.
    val done = WorkoutSessionRecord.fromPlanDay("s-done", plan, plan.days[0], "2026-12-22", "2026-12-22T08:00:00Z")
        .copy(status = SessionStatus.COMPLETED, endedAt = "2026-12-22T09:00:00Z")
    val state = buildAllenamento(AllenamentoInput(listOf(plan), listOf(done), "2026-12-25"))

    // G7: UNA proposta, a rotazione, etichetta senza «Oggi».
    check(state.theoretical?.proposed?.label == "Venerdì - parte superiore b") { "proposta rotazione: ${state.theoretical?.proposed?.label}" }
    check(GymHomeLogic.proposalLabel("nuova") == "PESI · PROSSIMA GIORNATA DELLA SCHEDA «NUOVA»") {
        "etichetta proposta: ${GymHomeLogic.proposalLabel("nuova")}" }
    check(!GymHomeLogic.proposalLabel("nuova").contains("Oggi")) { "mai Oggi nell'etichetta" }
    check(nextActionText(state).startsWith("Prossima giornata: Venerdì")) { "nextAction senza Oggi: ${nextActionText(state)}" }
    check(state.header == "Prossima: nuova · Venerdì - parte superiore b") { "header coerente con la proposta: ${state.header}" }

    // Dettaglio proposta: esercizi, serie, pause min-max.
    check(GymHomeLogic.proposalDetail(plan.days[0]) == "2 esercizi · 5 serie · pause 90-150s") {
        "dettaglio pause range: ${GymHomeLogic.proposalDetail(plan.days[0])}" }
    check(GymHomeLogic.proposalDetail(plan.days[1]) == "1 esercizi · 3 serie · pausa 150s") {
        "dettaglio pausa singola: ${GymHomeLogic.proposalDetail(plan.days[1])}" }

    // Le altre giornate: tutte meno la proposta, dettaglio compatto.
    val others = GymHomeLogic.otherDays(state)
    check(others.map { it.label } == listOf("Lunedì - gambe a")) { "altre giornate: ${others.map { it.label }}" }
    check(GymHomeLogic.otherDayDetail(plan.days[0]) == "2 esercizi · 5 serie") { "dettaglio altra giornata" }

    // Monitoraggio compatto: una parola.
    check(GymHomeLogic.monitorWord(true) == "attivo" && GymHomeLogic.monitorWord(false) == "fermo") { "parola monitoraggio" }
    check(GymHomeLogic.monitorRowText(false) == "Rilevamento automatico fermo") { "riga monitoraggio: ${GymHomeLogic.monitorRowText(false)}" }

    // G3/G6: costanti dichiarate.
    check(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP == 48) { "altezza pulsanti proposta" }
    check(GymHomeLogic.SQUARE_LABEL_H_PADDING_DP == 6) { "margine etichetta quadrati" }

    // Schermata: struttura del mockup 14 nel sorgente.
    val src = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(src.contains("GymHomeLogic.proposalLabel") && src.contains("▶ AVVIA")) { "card proposta con AVVIA" }
    check(src.contains("LE ALTRE GIORNATE") && src.contains("GymHomeLogic.otherDays")) { "lista altre giornate" }
    check(src.contains("Gestione: Schede e esercizi ›")) { "gestione in fondo" }
    check(src.contains("GymHomeLogic.monitorRowText") && src.contains("GymHomeLogic.MONITOR_LED_DP")) { "monitoraggio compatto con LED" }
    check(!src.contains("Rilevamenti") && !src.contains("PROSSIMA AZIONE")) { "muro tecnico e vecchia card fuori dalla pagina" }
    check(src.contains("SQUARE_LABEL_H_PADDING_DP") && src.contains("PROPOSAL_BUTTON_HEIGHT_DP")) { "costanti G3/G6 usate in schermata" }
    println("GymHome607Check OK")
}
