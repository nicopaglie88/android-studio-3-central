import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.buildDiario
import it.evoluzione.evo4.ui.diario.calorieGoalText

/**
 * Lotto 863 (E77 voce 3) — obiettivo Diario in parole semplici.
 * Prima: «136 / 2.203 kcal» + «Residuo sul fabbisogno: ~... kcal».
 * Ora: «136 di 2.203 kcal» + «Restano ~... kcal». Valori, obiettivo
 * (presunto del motore) e regole di comparsa invariati; senza
 * obiettivo restano solo le consumate, mai un numero inventato.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    check(calorieGoalText(0.0, 2203.0) == "0 di 2.203 kcal", "zero: ${calorieGoalText(0.0, 2203.0)}")
    check(calorieGoalText(136.0, 2203.0) == "136 di 2.203 kcal", "formato semplice")
    check(calorieGoalText(136.0, null) == "136 kcal", "senza obiettivo: solo consumate")
    check(calorieGoalText(136.0, 0.0) == "136 kcal", "obiettivo zero = assente onesto")

    val item = FoodItemRecord("Yogurt", 200.0, "g", 472.0, 24.8, 7.0, 0.8, null, null)
    val diary = DayDiary("2026-12-28", listOf(
        FoodMealRecord("m1", "2026-12-28", "lunch", "app", null, "m1", listOf(item))))
    val st = buildDiario("2026-12-28", diary, 2270.0)
    check(st.calorieGoalText == "472 di 2.270 kcal", "stato: ${st.calorieGoalText}")
    check(st.residualText == "Restano ~1.798 kcal", "residuo semplice: ${st.residualText}")
    check(buildDiario("2026-12-28", diary, null).residualText == null, "senza obiettivo nessun residuo")
    val empty = buildDiario("2026-12-28", DayDiary("2026-12-28", emptyList()), 2270.0)
    check(empty.residualText == null, "ad assunte 0 il residuo resta nascosto (lotto 787)")

    println("DiarioGoalPlainE77Check OK")
}
