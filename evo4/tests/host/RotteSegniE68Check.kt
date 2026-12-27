import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.detail.*
import it.evoluzione.evo4.ui.home.DashboardLogic
import it.evoluzione.evo4.ui.home.buildDashboard
import it.evoluzione.evo4.ui.home.fmtSignedDecIT
import it.evoluzione.evo4.ui.storici.buildStorici

/**
 * Lotto 804 (E68: V4-01 + V4-02/D5-05 + V4-08).
 * (1) V4-01: le rotte di dettaglio prodotte da tapRouteFor devono
 *     risolversi in un DetailKind (il contenitore le apre col percorso
 *     dettaglio della Home); «andamento» NON deve cadere nel fallback.
 * (2) V4-02/D5-05: la nota Delta di Oggi (buildDashboard) porta il
 *     segno esplicito come la Dashboard (fmtSignedKcal).
 * (3) V4-08: la variazione peso in Storici e nel dettaglio Corpo
 *     porta «+» quando positiva, «-» quando negativa.
 */
fun main() {
    // (1) rotte
    for (b in listOf(DashboardLogic.Block.WEIGHT, DashboardLogic.Block.HEALTH_SLEEP)) {
        val r = DashboardLogic.tapRouteFor(b)
        check(DetailKind.fromRoute(r) != null) { "rotta $b=$r non risolta come dettaglio" }
    }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT) == "andamento") { "Peso -> andamento" }
    check(DetailKind.fromRoute("andamento") == DetailKind.ANDAMENTO) { "andamento -> ANDAMENTO" }

    // (2) segno Delta in Oggi: fixture reale del check 547 (motore
    // attivo, delta = 2.556 - 1.240 = +1.316) -> nota firmata.
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    fun meal(id: String, date: String, kcal: Double) =
        FoodMealRecord(id, date, "lunch", "app", externalRequestId = null,
            items = listOf(FoodItemRecord("Voce", null, null, kcal, 0.0, 0.0, 0.0, null, null)))
    val d24 = DaySnapshot.from(listOf(
        DailyValueRecord("weight_kg", "2026-12-24", 89.0, null, "zepp"),
        DailyValueRecord("fat_percent", "2026-12-24", 31.7, null, "zepp")), "2026-12-24")
    val today = snap("2026-12-25", "steps" to 20000.0, "active_calories_kcal" to 800.0,
        "total_calories_kcal" to 3637.0)
    val diary = DayDiary("2026-12-25", listOf(meal("m", "2026-12-25", 1240.0)))
    val dash = buildDashboard(listOf(d24, today), "2026-12-25", diary, 2700.0,
        heightCm = 169, birthYear = 1987, sex = "M", nowMinutesOfDay = 720)
    val diario = dash.sections.first { it.title == "DIARIO DI OGGI" }
    check(diario.note != null && diario.note!!.startsWith("Delta: +")) {
        "nota Delta Oggi con segno +: ${diario.note}" }

    // (3) variazione firmata: helper + Storici + dettaglio Corpo
    check(fmtSignedDecIT(0.5) == "+0,5") { "positivo: ${fmtSignedDecIT(0.5)}" }
    check(fmtSignedDecIT(-0.5) == "-0,5") { "negativo: ${fmtSignedDecIT(-0.5)}" }
    check(fmtSignedDecIT(0.0) == "0,0") { "zero: ${fmtSignedDecIT(0.0)}" }
    val w1 = snap("2026-12-25", "weight_kg" to 88.8)
    val w2 = snap("2026-12-26", "weight_kg" to 89.7)
    val storici = buildStorici(listOf(w1, w2), emptyMap(), emptyList())
    val misure = storici.sections[0].rows
    val topNote = misure.first().note ?: ""
    check(topNote.contains("+0,9 kg")) { "storici variazione positiva firmata: $topNote" }
    val input = DetailInput(w2, DayDiary("2026-12-26", emptyList()), listOf(w1, w2), emptyMap(),
        listOf("2026-12-25" to 88.8, "2026-12-26" to 89.7))
    val corpo = buildDetail(DetailKind.CORPO, input)
    check(corpo.rows.first().note!!.contains("+0,9 kg")) { "corpo variazione firmata: ${corpo.rows.first().note}" }
    println("RotteSegniE68Check OK: rotte dettaglio risolte, Delta Oggi firmato, variazioni firmate")
}
