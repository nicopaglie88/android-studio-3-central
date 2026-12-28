import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.buildDiario
import it.evoluzione.evo4.ui.diario.buildMealSlots
import it.evoluzione.evo4.ui.diario.itemMacroText

// E76 (Nicola 2026-12-28 08:51): Diario SOLA LETTURA in app.
fun main() {
    val item = FoodItemRecord(foodName = "Skyr", quantity = 200.0, quantityUnit = "g",
        caloriesKcal = 124.0, proteinG = 22.0, carbohydrateG = 8.0, fatG = 0.4, fiberG = null, brand = null)
    val meal = FoodMealRecord(backendId = "m1", mealDate = "2026-12-28", mealType = "breakfast",
        source = "chat", externalRequestId = "m1", items = listOf(item))
    val diary = DayDiary("2026-12-28", listOf(meal))
    // Totali PER PASTO sulla riga (kcal + macro del pasto, non del giorno).
    val slots = buildMealSlots(diary)
    val breakfast = slots.first { it.mealType == "breakfast" }
    check(breakfast.totalsText.contains("124 kcal")) { breakfast.totalsText }
    check(breakfast.totalsText.contains("P 22g")) { breakfast.totalsText }
    check(slots.first { it.mealType == "lunch" }.isEmpty)
    // Macro per voce nel dettaglio: solo valori presenti, mai inventati.
    check(itemMacroText(item) == "P 22g · C 8g · G 0g") { itemMacroText(item) }
    val noMacro = FoodItemRecord(foodName = "Acqua", quantity = null, quantityUnit = null,
        caloriesKcal = 0.0, proteinG = null, carbohydrateG = null, fatG = null, fiberG = null, brand = null)
    check(itemMacroText(noMacro).isEmpty()) { itemMacroText(noMacro) }
    // Giornata vuota: testo onesto sola lettura, nessun invito a inserire in app.
    val empty = buildDiario("2026-12-28", DayDiary("2026-12-28", emptyList()), 2700.0)
    val t = empty.emptyText ?: ""
    check(t.contains("chat collegata")) { t }
    check(!t.contains("come ieri")) { t }
    check(!t.contains("aggiungi il primo pasto")) { t }
    println("DiarioSolaLetturaE76Check OK")
}
