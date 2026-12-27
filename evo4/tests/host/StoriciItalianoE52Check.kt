import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.storici.*

/** E52 (quadro C.7 + T6-07): Storici con date italiane, nomi pasto italiani, pasti vuoti (0 voci) esclusi. */
fun main() {
    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val snapshots = listOf(snap("2026-12-27", "weight_kg" to 88.8))
    val pieno = FoodMealRecord("m1", "2026-12-27", "postworkout", "app", null, "m1",
        listOf(FoodItemRecord("Yogurt", 200.0, "g", 120.0, 10.0, 8.0, 4.0, null, null)))
    val vuoto = FoodMealRecord("m2", "2026-12-27", "dinner", "app", null, "m2", emptyList())
    val diaries = mapOf("2026-12-27" to DayDiary("2026-12-27", listOf(pieno, vuoto)))
    val state = buildStorici(snapshots, diaries, emptyList())
    val pasti = state.sections[1].rows
    check(pasti.size == 1) { "pasto vuoto escluso (T6-07): $pasti" }
    check(pasti[0].label.contains("Postworkout")) { "nome pasto italiano: ${pasti[0].label}" }
    check(!pasti[0].label.contains("2026-12-27") && !pasti[0].label.contains("postworkout")) { "niente ISO/inglese: ${pasti[0].label}" }
    check(state.sections[0].rows[0].label.contains("2026")) { "misure con anno: ${state.sections[0].rows[0].label}" }
    check(!state.sections[0].rows[0].label.startsWith("2026-12-27")) { "misure non ISO: ${state.sections[0].rows[0].label}" }
    check(!state.headerText.contains("2026-12-27")) { "copertura non ISO: ${state.headerText}" }
    check(state.headerText.contains("1 pasti")) { "conteggio pasti senza vuoti: ${state.headerText}" }
    println("StoriciItalianoE52Check OK: date IT, Postworkout IT, pasto vuoto escluso, copertura IT")
}
