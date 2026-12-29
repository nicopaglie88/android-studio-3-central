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
    check(diarioHeadText(s) == "2.412 di 4.060 kcal · 59%") { "testa: ${diarioHeadText(s)}" }
    check(diarioDeltaLine(s) == "Delta (presunte − assunte) +1.648 kcal") { "delta line: ${diarioDeltaLine(s)}" }
    // Guardia Dashboard (e): la formula Dashboard storica coincide.
    check(s.deltaKcal == 4060.0 - 2412.0) { "guardia Dashboard" }
    // Stati limite (c): presunte assenti → % null (N/D), Delta null.
    val nd = buildDaySummary(500.0, null, MacroValues(10.0, 10.0, 10.0), MacroGoals(170, 275, 80))
    check(nd.kcalPct == null && nd.deltaKcal == null) { "N/D onesto" }
    check(diarioHeadText(nd) == null && diarioDeltaLine(nd) == null) { "testa/delta null senza presunte" }
    // Giornata vuota: assunte 0 → % 0, Delta = intere presunte.
    val empty = buildDaySummary(0.0, 4060.0, MacroValues(0.0, 0.0, 0.0), MacroGoals(170, 275, 80))
    check(empty.kcalPct == 0.0 && empty.deltaKcal == 4060.0) { "giornata vuota" }
    check(diarioDeltaLine(empty) == "Delta (presunte − assunte) +4.060 kcal") { "delta vuoto: ${diarioDeltaLine(empty)}" }
    // Copertura >100%: % reale, barra satura solo come frazione.
    val over = buildDaySummary(5000.0, 4060.0, MacroValues(0.0, 0.0, 79.0), MacroGoals(170, 275, 80))
    check((over.kcalPct ?: 0.0) > 100.0) { "% reale oltre 100: ${over.kcalPct}" }
    check(barFraction(over.kcalPct) == 1f) { "barra piena in vista" }
    check(over.fatAmber && over.fatPct > 90.0) { "ambra grassi >90%: ${over.fatPct}" }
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
