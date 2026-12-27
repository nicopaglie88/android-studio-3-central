import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*

/**
 * Lotto 788 (E60, fratello metodo K del 786): segno delta UNICO I-DAT-05
 * (presunto − assunte, positivo = deficit) anche in BalanceState (Home),
 * weekDeltas (trend, via HomeAssembler) e analisi del mattino — prima
 * usavano «introiti − presunto» (negativo = deficit), opposto a
 * Oggi/Dashboard. Fixture = dati reali 2026-12-18 di HomeCheck:
 * assunte 1850, fabbisogno 2270 -> delta +420 DEFICIT ovunque.
 */
fun main() {
    val snap = DaySnapshot.from(listOf(
        DailyValueRecord("steps", "2026-12-18", 24110.0, "count", "health_connect"),
        DailyValueRecord("weight_kg", "2026-12-18", 82.4, "kg", "health_connect"),
    ), "2026-12-18")
    val diary = DayDiary("2026-12-18", listOf(FoodMealRecord("m1", "2026-12-18", "lunch", "app", externalRequestId = "r1",
        items = listOf(FoodItemRecord("Pasto", null, null, 1850.0, 142.0, 180.0, 58.0, null, null)))))
    val st = buildHome(snap, diary, SyncStripState(SyncKind.OK, "ok"),
        NextActionInput(todayWorkout = "X"), requirementKcal = 2270.0,
        stepsSourceLabel = "Health Connect",
        weightHistory = listOf("2026-12-11" to 83.0, "2026-12-18" to 82.4),
        weekDeltas = listOf(400.0, 360.0), weekWorkouts = 4)
    val bal = st.balance as BalanceState.Ready
    check(bal.deltaKcal == 420.0 && bal.isDeficit && bal.label == "deficit") {
        "BalanceState: atteso +420 deficit (presunto-assunte), trovato $bal" }
    val trend = st.trend as TrendState.Ready
    check(trend.summary.contains("+380 kcal")) {
        "trend weekDeltas positivi = deficit medio +380: ${trend.summary}" }
    // Surplus: assunte sopra il presunto -> delta negativo, label surplus.
    val diary2 = DayDiary("2026-12-18", listOf(FoodMealRecord("m2", "2026-12-18", "lunch", "app", externalRequestId = "r2",
        items = listOf(FoodItemRecord("Pasto", null, null, 2600.0, 100.0, 200.0, 80.0, null, null)))))
    val bal2 = buildHome(snap, diary2, SyncStripState(SyncKind.OK, "ok"),
        NextActionInput(), requirementKcal = 2270.0).balance as BalanceState.Ready
    check(bal2.deltaKcal == -330.0 && !bal2.isDeficit && bal2.label == "surplus") {
        "BalanceState surplus: atteso -330 surplus, trovato $bal2" }
    println("SegnoUnicoE60Check OK: BalanceState +420 deficit / -330 surplus (I-DAT-05), trend coerente")
}
