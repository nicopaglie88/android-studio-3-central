import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.diario.*

/**
 * Verifica host Diario/aggiunta pasto (Fase 4, 2026-12-19): creazione pasto
 * client con UUID = externalRequestId (dedup), tipi chiusi, validazioni voci
 * oneste (nome obbligatorio, quantita' > 0, kcal/macro >= 0, NaN rifiutato,
 * assenti = null mai zero), totali, ordine pasti, residuo solo con fabbisogno.
 * Fixture reale: pranzo 2026-12-14, 472 kcal / 35,9 g proteine (FoodStoreCheck).
 */
fun main() {
    check(createMeal("", "2026-12-19", "lunch") == null) { "id vuoto rifiutato" }
    check(createMeal("uuid-1", "", "lunch") == null) { "data vuota rifiutata" }
    check(createMeal("uuid-1", "2026-12-19", "brunch") == null) { "tipo sconosciuto rifiutato" }
    var meal = createMeal("uuid-1", "2026-12-19", "lunch")!!
    check(meal.backendId == "uuid-1" && meal.externalRequestId == "uuid-1" && meal.source == "app" && meal.items.isEmpty()) { "creazione client: $meal" }
    check(mealTypeLabel("lunch") == "Pranzo" && mealTypeLabel("dinner") == "Cena") { "label tipi" }

    check(addItem(meal, "  ", 100.0, "g", 100.0, null, null, null) == meal) { "voce senza nome rifiutata" }
    check(addItem(meal, "Riso", 0.0, "g", 100.0, null, null, null) == meal) { "quantita' 0 rifiutata" }
    check(addItem(meal, "Riso", -5.0, "g", 100.0, null, null, null) == meal) { "quantita' negativa rifiutata" }
    check(addItem(meal, "Riso", 100.0, "g", -1.0, null, null, null) == meal) { "kcal negative rifiutate" }
    check(addItem(meal, "Riso", 100.0, "g", Double.NaN, null, null, null) == meal) { "kcal NaN rifiutate" }

    meal = addItem(meal, "Riso precotto", 125.0, "g", 166.0, 3.1, 37.8, 0.2)
    meal = addItem(meal, "Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0)
    meal = addItem(meal, "Uova intere", 100.0, "g", 128.0, 12.4, null, 8.7)
    meal = addItem(meal, "Olio di oliva", 10.0, "g", 90.0, 0.0, 0.0, 10.0)
    check(Math.abs(meal.totalCaloriesKcal - 472.0) < 0.001 && Math.abs(meal.totalProteinG - 35.9) < 0.001) { "totali reali: ${meal.totalCaloriesKcal}/${meal.totalProteinG}" }
    check(mealSummary(meal).startsWith("Pranzo · 472 kcal")) { "summary: ${mealSummary(meal)}" }
    check(itemDetail(meal.items[0]) == "125,0 g · 166 kcal") { "dettaglio voce: ${itemDetail(meal.items[0])}" }

    // Voce senza dati numerici: resta N/D onesto, non zero
    val noData = addItem(meal, "Insalata", null, null, null, null, null, null)
    check(noData.items.last().caloriesKcal == null && itemDetail(noData.items.last()) == "kcal N/D") { "N/D voce: ${itemDetail(noData.items.last())}" }

    // Rimozione voce: indice valido rimuove, fuori range invariato
    val removed = removeItem(meal, 0)
    check(removed.items.size == 3 && removed.items[0].foodName == "Albume Esselunga") { "rimozione voce: ${removed.items}" }
    check(removeItem(meal, 9) == meal && removeItem(meal, -1) == meal) { "rimozione fuori range invariata" }

    // Stato diario: ordine pasti per tipo, residuo solo con fabbisogno reale
    val dinner = createMeal("uuid-2", "2026-12-19", "dinner")!!
    val diary = DayDiary("2026-12-19", listOf(dinner, meal))
    val withReq = buildDiario("2026-12-19", diary, 2270.0)
    check(withReq.meals.map { it.mealType } == listOf("lunch", "dinner")) { "ordine pasti: ${withReq.meals.map { it.mealType }}" }
    check(withReq.header == "Oggi 472 kcal" && withReq.residualText == "Residuo sul fabbisogno: ~1.798 kcal") { "stato con fabbisogno: $withReq" }
    val noReq = buildDiario("2026-12-19", diary, null)
    check(noReq.residualText == null && noReq.totalsText != null) { "senza fabbisogno nessun residuo inventato: $noReq" }
    val empty = buildDiario("2026-12-19", DayDiary("2026-12-19", emptyList()), 2270.0)
    check(empty.header == "Nessun pasto oggi" && empty.emptyText != null && empty.residualText == null) { "vuoto onesto: $empty" }

    println("DiarioCheck OK: creazione UUID=externalRequestId source app, tipi chiusi, rifiuti nome vuoto/quantita' 0/negativi/NaN, totali reali 472 kcal/35,9g proteine, N/D voce senza dati, rimozione voce, ordine pasti, residuo solo con fabbisogno")
}
