import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 565 (audit A8): LED della riga «Assunte / Consumo presunto» con
 * semantica UNICA tra vista di oggi e viste passate — verde se
 * almeno uno dei due dati (pasti del giorno in vista, obiettivo
 * del giorno in vista) e' reale, rosso solo se mancano entrambi.
 * Evidenza audit: oggi obiettivo presente e 0 assunte = rosso;
 * 24/12 pasti presenti e obiettivo N/D = verde (incoerente).
 */
fun main() {
    val todayIso = "2026-12-25"
    val emptyDiary = DayDiary(todayIso, emptyList())
    val meal = FoodMealRecord("m1", "2026-12-24", "lunch", "app", null, null, emptyList())
    val pastDiary = DayDiary("2026-12-24", listOf(meal))

    fun goalRow(dash: HomeDashboard) =
        dash.sections.first { it.title.startsWith("DIARIO") }.rows.first { it.label == "Assunte / Consumo presunto" }
    fun macroRow(dash: HomeDashboard) =
        dash.sections.first { it.title.startsWith("DIARIO") }.rows.first { it.label == "Proteine · Carbo · Grassi" }

    // Funzione pura: matrice completa.
    check(diaryGoalRowKind(hasMeals = false, goalKcal = 1801.0) == FreshKind.FRESH) { "obiettivo senza pasti: verde" }
    check(diaryGoalRowKind(hasMeals = true, goalKcal = null) == FreshKind.FRESH) { "pasti senza obiettivo: verde" }
    check(diaryGoalRowKind(hasMeals = true, goalKcal = 1801.0) == FreshKind.FRESH) { "entrambi: verde" }
    check(diaryGoalRowKind(hasMeals = false, goalKcal = null) == FreshKind.MISSING) { "nessuno dei due: rosso" }

    // Oggi: obiettivo presente (fabbisogno 1801), nessun pasto -> verde (prima: rosso).
    val dashToday = buildDashboard(emptyList(), todayIso, emptyDiary, 1801.0)
    check(goalRow(dashToday).fresh == FreshKind.FRESH) { "oggi obiettivo presente: ${goalRow(dashToday)}" }
    check(goalRow(dashToday).valueText == "0 / 1.801 kcal") { "testo riga oggi: ${goalRow(dashToday)}" }
    // La riga macro segue invece i soli pasti: nessun pasto -> rosso (invariato).
    check(macroRow(dashToday).fresh == FreshKind.MISSING) { "macro senza pasti: ${macroRow(dashToday)}" }

    // Vista passata 24/12: pasti presenti, obiettivo N/D -> verde (come prima, ora per regola unica).
    val dashPast = buildDashboard(emptyList(), todayIso, pastDiary, null, selectedIso = "2026-12-24")
    check(goalRow(dashPast).fresh == FreshKind.FRESH) { "24/12 pasti presenti: ${goalRow(dashPast)}" }

    // Vista passata senza pasti e senza obiettivo -> rosso.
    val dashPastEmpty = buildDashboard(emptyList(), todayIso, DayDiary("2026-12-24", emptyList()), null, selectedIso = "2026-12-24")
    check(goalRow(dashPastEmpty).fresh == FreshKind.MISSING) { "24/12 vuoto: ${goalRow(dashPastEmpty)}" }

    // Oggi senza pasti e senza obiettivo -> rosso.
    val dashNone = buildDashboard(emptyList(), todayIso, emptyDiary, null)
    check(goalRow(dashNone).fresh == FreshKind.MISSING) { "oggi senza dati: ${goalRow(dashNone)}" }

    println("DiaryGoalLed565Check OK: LED Assunte/Obiettivo unico tra le viste (verde con pasti o obiettivo reali del giorno, rosso solo se mancano entrambi); riga macro invariata sui soli pasti")
}
