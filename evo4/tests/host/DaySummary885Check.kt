import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.diario.*
import it.evoluzione.evo4.data.model.*

/** Lotto 885 (scheda n. 2): calcolo unico del giorno — segno, stati
 *  limite, % non arrotondate, guardia Dashboard. */
fun main() {
    // Caso mockup 37: assunte 2412, presunte 4060 → Delta +1648, % 59.
    val s = buildDaySummary(2412.0, 4060.0, MacroValues(148.0, 260.0, 75.0), MacroGoals(200, 325, 80))
    check(s.deltaKcal == 1648.0) { "Delta deve essere presunte-assunte: ${s.deltaKcal}" }
    check(kotlin.math.abs((s.kcalPct ?: -1.0) - 2412.0 / 4060.0 * 100.0) < 1e-9) { "% kcal non arrotondata: ${s.kcalPct}" }
    // Lotto 904 (scheda n. 13): la testa Diario misura l'obiettivo dai
    // macro (200/325/80 → 800+1300+720 = 2.820), non piu' le presunte.
    check(s.goalKcal == 2820) { "goalKcal Atwater: ${s.goalKcal}" }
    check(diarioHeadText(s) == "2.412 di 2.820 kcal · 86%") { "testa: ${diarioHeadText(s)}" }
    check(diarioDeltaLine(s) == "Delta (presunte − assunte) +1.648 kcal") { "delta line: ${diarioDeltaLine(s)}" }
    // Guardia Dashboard (e): la formula Dashboard storica coincide.
    check(s.deltaKcal == 4060.0 - 2412.0) { "guardia Dashboard" }
    // Stati limite (c): presunte assenti → % null (N/D), Delta null.
    val nd = buildDaySummary(500.0, null, MacroValues(10.0, 10.0, 10.0), MacroGoals(170, 275, 80))
    check(nd.kcalPct == null && nd.deltaKcal == null) { "N/D onesto" }
    // Lotto 904: senza presunte il Delta resta null (rendimento N/D)
    // ma la testa compare: l'obiettivo dai macro esiste (170/275/80
    // → 2.780) anche col motore N/D.
    check(diarioDeltaLine(nd) == null && diarioPresunteLine(nd) == null) { "delta/presunte null senza presunte" }
    check(diarioHeadText(nd) == "500 di 2.500 kcal · 20%") { "testa senza presunte: ${diarioHeadText(nd)}" }
    // Giornata vuota: assunte 0 → % 0, Delta = intere presunte.
    val empty = buildDaySummary(0.0, 4060.0, MacroValues(0.0, 0.0, 0.0), MacroGoals(170, 275, 80))
    check(empty.kcalPct == 0.0 && empty.deltaKcal == 4060.0) { "giornata vuota" }
    check(diarioDeltaLine(empty) == "Delta (presunte − assunte) +4.060 kcal") { "delta vuoto: ${diarioDeltaLine(empty)}" }
    // Copertura >100%: % reale, barra satura solo come frazione.
    val over = buildDaySummary(5000.0, 4060.0, MacroValues(0.0, 0.0, 79.0), MacroGoals(170, 275, 80))
    check((over.kcalPct ?: 0.0) > 100.0) { "% reale oltre 100: ${over.kcalPct}" }
    check(barFraction(over.kcalPct) == 1f) { "barra piena in vista" }
    check(over.fatAmber && (over.fatPct ?: 0.0) > 90.0) { "ambra grassi >90%: ${over.fatPct}" }
    // Lotto 892 (E81): obiettivo macro 0 g → % null (N/D), mai 0%.
    val zeroGoal = buildDaySummary(500.0, 4060.0, MacroValues(10.0, 10.0, 10.0), MacroGoals(0, 275, 80))
    check(zeroGoal.proteinPct == null && !zeroGoal.proteinAmber) { "obiettivo 0 g = N/D: ${zeroGoal.proteinPct}" }
    check(macroSummaryLine("Proteine", 10.0, 0, zeroGoal.proteinPct) == "Proteine 10 di 0 g · N/D") {
        "riga N/D: ${macroSummaryLine("Proteine", 10.0, 0, zeroGoal.proteinPct)}" }
    check((zeroGoal.carbsPct ?: -1.0) > 0.0) { "obiettivi >0 invariati: ${zeroGoal.carbsPct}" }
    // Lotto 892 (E81): sezione Diario della Dashboard dal riepilogo
    // unico — col ripiego requirementKcal (presunto motore dei
    // chiamanti) la nota e' «Delta» coerente col summary, e
    // l'obiettivo mostrato coincide col projected del summary.
    val dash892 = buildDashboard(
        history = emptyList(), todayIso = "2026-12-28",
        diary = DayDiary("2026-12-28", emptyList()), requirementKcal = 4060.0)
    val diarioSec892 = dash892.sections.first { it.title.startsWith("DIARIO") }
    check(diarioSec892.note == "Delta: +4.060 kcal") { "nota Dashboard da summary: ${diarioSec892.note}" }
    check(dash892.summary?.deltaKcal == 4060.0 && dash892.summary?.projectedKcal == 4060.0) {
        "summary Dashboard coerente: ${dash892.summary}" }
    check(diarioSec892.rows.any { it.valueText == "0 / 4.060 kcal" }) { "riga obiettivo da summary: ${diarioSec892.rows}" }
    check(macroSummaryLine("Proteine", 148.0, 200, s.proteinPct) == "Proteine 148 di 200 g · 74%") {
        "macro line: ${macroSummaryLine("Proteine", 148.0, 200, s.proteinPct)}" }
    // Barretta quota pasto: pranzo 890 su 2412; vuoto/totale 0 → 0.
    check(kotlin.math.abs(mealShareFraction(890.0, 2412.0) - 890.0 / 2412.0) < 1e-6) { "quota pasto" }
    check(mealShareFraction(0.0, 2412.0) == 0f && mealShareFraction(100.0, 0.0) == 0f) { "quota vuota" }
    // buildDiario porta il riepilogo unico (giornata vuota e con pasti).
    val d0 = buildDiario("2026-12-28", DayDiary("2026-12-28", emptyList()), 4060.0)
    check(d0.daySummary?.deltaKcal == 4060.0 && d0.daySummary?.kcalPct == 0.0) { "diario vuoto summary" }
    println("DaySummary885Check OK: segno unico, stati limite, % reali, guardia Dashboard")
}
