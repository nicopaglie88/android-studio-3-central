import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.copiapasti.*

/**
 * Verifica host copia pasto/giornata e template pasti (P1-16):
 * copia esatta con valori assenti mai inventati, idempotenza per
 * id, rifiuti dichiarati, template da pasto reale con sostituzione
 * per nome, persistenza roundtrip/tollerante.
 */
fun main() {
    val item1 = FoodItemRecord("Pasta", 80.0, "g", 280.0, 10.0, 52.0, 2.0, 3.0, null)
    val item2 = FoodItemRecord("Olio", 10.0, "g", 90.0, 0.0, 0.0, 10.0, null, "Marca")
    val itemNoValues = FoodItemRecord("Insalata", 50.0, "g", null, null, null, null, null, null)
    val lunch = FoodMealRecord("srv-1", "2026-12-18", "lunch", "chat", "nota", null, listOf(item1, item2, itemNoValues))
    val emptyMeal = FoodMealRecord("srv-2", "2026-12-18", "snack", "app", null, null, emptyList())

    // Date reali
    check(isValidMealDay("2026-12-20") && isValidMealDay("2024-02-29")) { "date valide" }
    check(!isValidMealDay("2026-02-29") && !isValidMealDay("2026-13-01") && !isValidMealDay("20/12/2026") && !isValidMealDay("")) { "date non reali rifiutate" }

    // Copia pasto: esatta, nuovo id, valori assenti restano null
    val copy = copyMeal(lunch, "2026-12-21", "copy-1", emptyList())
    check(copy.reason == null && !copy.alreadyPresent && copy.meal != null) { "copia: $copy" }
    check(copy.meal!!.backendId == "copy-1" && copy.meal.externalRequestId == "copy-1" && copy.meal.mealDate == "2026-12-21" && copy.meal.source == "app" && copy.meal.notes == "nota") { "metadati copia: ${copy.meal}" }
    check(copy.meal.items == lunch.items && copy.meal.items[2].caloriesKcal == null && copy.meal.totalCaloriesKcal == lunch.totalCaloriesKcal) { "voci identiche, nessun valore inventato" }

    // Idempotenza e rifiuti dichiarati
    check(copyMeal(lunch, "2026-12-21", "copy-1", listOf(copy.meal)).let { it.alreadyPresent && it.meal == null }) { "replay: nessun duplicato" }
    check(copyMeal(null, "2026-12-21", "x", emptyList()).reason!!.contains("non presente")) { "originale assente rifiutato" }
    check(copyMeal(lunch, "2026-02-30", "x", emptyList()).reason!!.contains("non valida")) { "data non reale rifiutata" }
    check(copyMeal(lunch, "2026-12-21", " ", emptyList()).reason!!.contains("Id")) { "id vuoto rifiutato" }
    check(copyMeal(emptyMeal, "2026-12-21", "x", emptyList()).reason!!.contains("non ha voci")) { "pasto vuoto rifiutato" }
    check(copyMeal(lunch.copy(mealType = "brunch"), "2026-12-21", "x", emptyList()).reason!!.contains("non riconosciuto")) { "tipo sconosciuto rifiutato" }

    // Copia giornata: salta i vuoti, replay senza duplicati
    val day = copyDay(listOf(lunch, emptyMeal), "2026-12-22", "day", emptyList())
    check(day.copiedCount == 1 && day.skippedEmptyCount == 1 && day.alreadyPresentCount == 0 && day.meals[0].backendId == "day-1") { "giornata: $day" }
    val dayReplay = copyDay(listOf(lunch, emptyMeal), "2026-12-22", "day", day.meals)
    check(dayReplay.copiedCount == 0 && dayReplay.alreadyPresentCount == 1 && dayReplay.statusText.contains("nessun duplicato")) { "replay giornata: $dayReplay" }
    check(copyDay(emptyList(), "2026-12-22", "day", emptyList()).statusText.contains("giornata di origine vuota")) { "origine vuota onesta" }
    check(copyDay(listOf(lunch), "2026-12-32", "day", emptyList()).reason != null) { "giornata data invalida rifiutata" }

    // Template: da pasto reale, sostituzione per nome, applicazione
    val saved = saveTemplate(emptyList(), "Pranzo tipo", lunch)
    check(saved.reason == null && !saved.replaced && saved.templates.size == 1 && saved.templates[0].items == lunch.items) { "template salvato: $saved" }
    val replaced = saveTemplate(saved.templates, "pranzo TIPO", lunch.copy(items = listOf(item1)))
    check(replaced.replaced && replaced.templates.size == 1 && replaced.templates[0].items.size == 1) { "stesso nome sostituisce: $replaced" }
    check(saveTemplate(emptyList(), " ", lunch).reason != null) { "nome vuoto rifiutato" }
    check(saveTemplate(emptyList(), "X", null).reason != null) { "senza pasto rifiutato" }
    check(saveTemplate(emptyList(), "X", emptyMeal).reason != null) { "pasto vuoto rifiutato" }
    val applied = applyTemplate(replaced.templates[0], "2026-12-23", "tpl-1", emptyList())
    check(applied.meal != null && applied.meal.mealType == "lunch" && applied.meal.items == listOf(item1)) { "template applicato: $applied" }
    check(applyTemplate(replaced.templates[0], "2026-12-23", "tpl-2", emptyList(), mealTypeOverride = "dinner").meal!!.mealType == "dinner") { "tipo destinazione dichiarato" }
    check(applyTemplate(null, "2026-12-23", "x", emptyList()).reason != null) { "template assente rifiutato" }
    val removed = removeTemplate(replaced.templates, "Pranzo tipo")
    check(removed.reason == null && removed.templates.isEmpty()) { "rimozione: $removed" }
    check(removeTemplate(replaced.templates, "Altro").reason!!.contains("non presente")) { "rimozione assente rifiutata" }

    // Stato onesto e persistenza roundtrip/tollerante
    check(buildMealCopyState(emptyList()).statusText.contains("Nessun template")) { "stato vuoto onesto" }
    check(buildMealCopyState(saved.templates).statusText.contains("1 template")) { "stato con conteggi" }
    val round = parseMealTemplates(serializeMealTemplates(saved.templates))
    check(round == saved.templates) { "roundtrip template: $round" }
    check(parseMealTemplates("riga corrotta\nT||lunch\nI|Fantasma|1|g|1|1|1|1||").isEmpty()) { "corrotte saltate" }
    check(parseMealTemplates(null).isEmpty() && parseMealTemplates("").isEmpty()) { "vuoto tollerante" }

    println("MealCopyCheck OK: copia pasto/giornata esatta con valori assenti mai inventati e idempotenza per id, rifiuti dichiarati, template da pasto reale con sostituzione per nome e applicazione dichiarata, persistenza roundtrip/tollerante")

    // Passo 104: stato schermata, voci sorgente dichiarate, store
    val (srcItem, srcReason) = buildSourceItem("Pasta", 80.0, "g", 280.0, null, 52.0, null, null, null)
    check(srcReason == null && srcItem != null && srcItem.proteinG == null && srcItem.caloriesKcal == 280.0) { "voce sorgente con assenti null: $srcItem" }
    check(buildSourceItem(" ", 80.0, "g", null, null, null, null, null, null).second != null) { "nome vuoto rifiutato" }
    check(buildSourceItem("Pasta", null, "g", null, null, null, null, null, null).second != null) { "quantita' assente rifiutata" }
    check(buildSourceItem("Pasta", 0.0, "g", null, null, null, null, null, null).second != null) { "quantita' zero rifiutata" }
    check(buildSourceItem("Pasta", 80.0, "g", -1.0, null, null, null, null, null).second != null) { "kcal negative rifiutate" }
    check(buildSourceItem("Pasta", 80.0, "g", Double.NaN, null, null, null, null, null).second != null) { "kcal NaN rifiutate" }
    check(mealTypeLabel("lunch") == "Pranzo" && mealTypeLabel("brunch").contains("non riconosciuto")) { "etichette tipo oneste" }
    val sourceMeal = buildSourceMeal(listOf(srcItem!!), "dinner")
    check(sourceMeal != null && sourceMeal.mealType == "dinner" && sourceMeal.items == listOf(srcItem)) { "pasto sorgente: $sourceMeal" }
    check(buildSourceMeal(emptyList(), "dinner") == null && buildSourceMeal(listOf(srcItem), "brunch") == null) { "sorgente vuota/tipo ignoto = null" }
    val uiEmpty = buildMealCopyUiState(emptyList())
    check(uiEmpty.statusText.contains("Nessun template") && uiEmpty.sourceStatusText.contains("Nessuna voce")) { "stato schermata vuoto onesto: $uiEmpty" }
    val uiState = buildMealCopyUiState(saved.templates, listOf(srcItem), "dinner", copy.meal)
    check(uiState.sourceStatusText.contains("1 voci") && uiState.sourceStatusText.contains("Cena") && uiState.lastCopy == copy.meal) { "stato schermata derivato: $uiState" }
    var storedRaw: String? = null
    val memStore = object : MealTemplateStore {
        override fun readRaw(): String? = storedRaw
        override fun writeRaw(raw: String) { storedRaw = raw }
    }
    val persisted = persistMealTemplates(memStore, saved.templates, listOf(srcItem), "dinner", null, "salvato")
    check(persisted.savedMessage == "salvato" && parseMealTemplates(memStore.readRaw()) == saved.templates) { "store: rilettura esatta dei template" }

    println("MealCopyCheck OK (passo 104): stato schermata con template/sorgente/ultima copia derivati e vuoti dichiarati, voci sorgente solo dichiarate con rifiuti, salvataggio via store con rilettura esatta dei template")
}
