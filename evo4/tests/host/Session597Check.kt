import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.allenamento.*
import it.evoluzione.evo4.ui.seduta.*
import java.io.File

/**
 * Lotto 597 (Sessione S1–S4, collaudo 2026-12-25 19:24): card in testa
 * toccabili (resumeTargetId), Annulla seduta a 0 serie (closeAction),
 * reload solo a cancellazione completata e «non trovata» dichiarata
 * (lettura sorgenti VM/MainActivity), divieto doppia ACTIVE stessa
 * giornata (existingSessionForDay + guardia in startDay).
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null)))),
    )
    val empty = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-0000-0000-0000-000000000001", plan, plan.days[0], "2026-12-25", "2026-12-25T10:00:00Z")

    // S2: 0 serie -> ANNULLA; >=1 serie -> CHIUDI; completata -> NONE
    val stEmpty = buildSeduta(empty)
    check(stEmpty.closeAction == SedutaCloseAction.CANCEL && stEmpty.closeLabel == "Annulla seduta" && !stEmpty.canClose) {
        "0 serie deve offrire Annulla seduta: ${stEmpty.closeAction}/${stEmpty.closeLabel}" }
    check(stEmpty.closeHint.contains("annullare")) { "hint annullamento: ${stEmpty.closeHint}" }
    val oneSet = toggleSet(empty, 0, 0)
    val stOne = buildSeduta(oneSet)
    check(stOne.closeAction == SedutaCloseAction.CLOSE && stOne.closeLabel == "Chiudi seduta" && stOne.canClose) {
        "1 serie deve offrire Chiudi seduta: ${stOne.closeAction}" }
    val closed = closeSession(oneSet, "2026-12-25T11:00:00Z")
    check(buildSeduta(closed).closeAction == SedutaCloseAction.NONE) { "completata: nessuna azione" }

    // S1: resumeTargetId = id della seduta ACTIVE; senza attiva = null
    val allenamento = buildAllenamento(AllenamentoInput(listOf(plan), listOf(empty), "2026-12-25"))
    check(allenamento.active?.session?.id == empty.id) { "attiva attesa: ${allenamento.active}" }
    check(resumeTargetId(allenamento) == empty.id) { "target ripresa: ${resumeTargetId(allenamento)}" }
    val noActive = buildAllenamento(AllenamentoInput(listOf(plan), listOf(closed), "2026-12-25"))
    check(resumeTargetId(noActive) == null) { "senza attiva il target deve essere null" }

    // S4: stessa giornata+data ACTIVE -> esistente; altra data/giornata -> null
    check(existingSessionForDay(listOf(empty), "Giorno A", "2026-12-25")?.id == empty.id) { "doppia attiva non intercettata" }
    check(existingSessionForDay(listOf(empty), "Giorno A", "2026-12-26") == null) { "altra data deve restare libera" }
    check(existingSessionForDay(listOf(empty), "Giorno B", "2026-12-25") == null) { "altra giornata deve restare libera" }
    check(existingSessionForDay(listOf(closed), "Giorno A", "2026-12-25") == null) { "completata non blocca un nuovo avvio" }

    // S1/S3/S4 wiring (lettura sorgenti): card toccabili, onDone, notFound, guardia startDay
    val allScreen = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    check(allScreen.contains("resumeTargetId(state)") && allScreen.contains("onResume(resumeId)")) { "S1: card Allenamento non toccabili" }
    val sedutaVm = File("app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaViewModel.kt").readText()
    check(sedutaVm.contains("fun deleteCurrent(onDone: () -> Unit") && sedutaVm.contains("onDone()")) { "S3a: deleteCurrent senza onDone" }
    check(sedutaVm.contains("_notFound.value = true")) { "S3b: stato non trovata assente nel VM" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("Seduta non trovata") && main.contains("sedutaViewModel.deleteCurrent {")) { "S3: MainActivity non dichiara non-trovata/onDone" }
    val allVm = File("app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoViewModel.kt").readText()
    check(allVm.contains("existingSessionForDay(repository.allSessions()")) { "S4: guardia startDay assente" }
    val sedutaScreen = File("app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaScreen.kt").readText()
    check(sedutaScreen.contains("SedutaCloseAction.CANCEL") && sedutaScreen.contains("confirmCancel")) { "S2: conferma annullamento assente in SedutaScreen" }

    println("Session597Check OK: S1 target ripresa, S2 Annulla/Chiudi/NONE, S3 onDone+non-trovata, S4 guardia doppia attiva")
}
