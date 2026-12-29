import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.diario.*
import it.evoluzione.evo4.data.model.*

/** Lotto 904 (E91, scheda n. 13): obiettivo del Diario = somma Atwater
 *  degli obiettivi macro di Nicola (200/150/40 -> 1.760 kcal); le
 *  presunte restano rendimento etichettato, mai obiettivo. */
fun main() {
    // Macro attuali di Nicola: 200x4 + 150x4 + 40x9 = 1.760.
    val s = buildDaySummary(880.0, 4060.0, MacroValues(100.0, 75.0, 20.0), MacroGoals(200, 150, 40))
    check(s.goalKcal == 1760) { "goalKcal deve essere 1760: ${s.goalKcal}" }
    check(kotlin.math.abs((s.goalPct ?: -1.0) - 50.0) < 1e-9) { "goalPct 50%: ${s.goalPct}" }
    check(diarioHeadText(s) == "880 di 1.760 kcal · 50%") { "testa: ${diarioHeadText(s)}" }
    check(diarioHeadNote().contains("obiettivi macro")) { "nota onesta: ${diarioHeadNote()}" }
    // Rendimento invariato: Delta e % sulle presunte non si muovono.
    check(s.deltaKcal == 4060.0 - 880.0) { "delta rendimento invariato: ${s.deltaKcal}" }
    check(diarioPresunteLine(s) == "Presunte (consumo previsto) 4.060 kcal") {
        "riga presunte etichettata: ${diarioPresunteLine(s)}" }
    check(diarioDeltaLine(s) == "Delta (presunte − assunte) +3.180 kcal") {
        "delta line: ${diarioDeltaLine(s)}" }
    // Senza presunte: testa presente (obiettivo dai macro), rendimento N/D.
    val nd = buildDaySummary(880.0, null, MacroValues(100.0, 75.0, 20.0), MacroGoals(200, 150, 40))
    check(diarioHeadText(nd) == "880 di 1.760 kcal · 50%") { "testa senza presunte: ${diarioHeadText(nd)}" }
    check(diarioPresunteLine(nd) == null && diarioDeltaLine(nd) == null) { "rendimento N/D onesto" }
    // Obiettivi tutti a 0: obiettivo 0 -> % null (N/D), testa assente.
    val zero = buildDaySummary(100.0, 4060.0, MacroValues(0.0, 0.0, 0.0), MacroGoals(0, 0, 0))
    check(zero.goalKcal == 0 && zero.goalPct == null && diarioHeadText(zero) == null) {
        "obiettivo 0 = N/D: goalKcal=${zero.goalKcal} goalPct=${zero.goalPct}" }
    // buildDiario: testata e residuo sull'obiettivo dai macro, non
    // sulle presunte (requirement 4060 passato come presunte).
    val meal = FoodMealRecord("m1", "2026-12-29", "PRANZO", "app", null, null,
        listOf(FoodItemRecord("pane", 100.0, "g", 880.0, 100.0, 75.0, 20.0, null, null)))
    val diary = DayDiary("2026-12-29", listOf(meal))
    val st = buildDiario("2026-12-29", diary, 4060.0, MacroGoals(200, 150, 40))
    check(st.calorieGoalText == "880 di 1.760 kcal") { "testata Diario: ${st.calorieGoalText}" }
    check(st.residualText == "Restano ~880 kcal") { "residuo su obiettivo macro: ${st.residualText}" }
    check(st.daySummary?.projectedKcal == 4060.0) { "presunte restano nel riepilogo come rendimento" }
    // Lotto 906: cancello del blocco finale nella logica pura.
    check(diarioFinalReady(s) && !diarioFinalReady(zero) && !diarioFinalReady(null)) {
        "diarioFinalReady: valido/zero/null" }
    println("DiarioObiettivo904Check OK: obiettivo 1.760 dai macro, presunte = rendimento etichettato")
}
