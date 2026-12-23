package it.evoluzione.evo4.ui.ocrlabel

import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.addItem
import it.evoluzione.evo4.ui.diario.createMeal

/**
 * IMPORT OCR ETICHETTA -> DIARIO (passo 342, fronte 2): costruisce un
 * pasto vero (FoodMealRecord, lo stesso modello che DiarioLogic e
 * EvoRepository.saveMeal persistono) dal SOLO alimento importabile
 * dopo revisione (confermato/corretto).
 *
 * Regole:
 * - alimento non importabile = importazione rifiutata con motivo
 *   dichiarato, nessun pasto creato;
 * - data o tipo pasto non validi = rifiuto dichiarato da createMeal;
 * - la voce usa i valori PER 100 g dell'etichetta con quantita' 100 g:
 *   sono i valori scritti in etichetta, nessun ricalcolo inventato;
 *   l'utente aggiusta la quantita' reale nel diario;
 * - la via pasto espone solo kcal/proteine/carboidrati/grassi: fibre,
 *   zuccheri, saturi e sale letti in etichetta NON vengono importati
 *   in questo passo e restano nella revisione OCR (dichiarato).
 * Nessuna rete, nessun Android API in questo file.
 */

data class OcrLabelImportResult(val meal: FoodMealRecord?, val reason: String?)

fun buildMealFromOcrLabel(
    candidate: LabelCandidate?,
    mealId: String,
    mealDate: String,
    mealType: String,
): OcrLabelImportResult {
    val food = importableLabelFood(candidate)
        ?: return OcrLabelImportResult(null,
            "Nessun alimento pronto dopo revisione: importazione rifiutata, nessun pasto creato")
    var meal = createMeal(mealId, mealDate, mealType)
        ?: return OcrLabelImportResult(null,
            "Data o tipo pasto non validi: importazione rifiutata, nessun pasto creato")
    val n = food.nutrients
    meal = addItem(meal, food.name, 100.0, "g", n.kcalPer100, n.proteinG, n.carbsG, n.fatG)
    if (meal.items.isEmpty()) {
        return OcrLabelImportResult(null,
            "Alimento «${food.name}» rifiutato dalle regole diario: importazione rifiutata, nessun pasto creato")
    }
    return OcrLabelImportResult(meal, null)
}

/** Testo di esito importazione diario, onesto su quantita' e campi non portati. */
fun ocrLabelImportDoneText(meal: FoodMealRecord): String {
    val item = meal.items.firstOrNull()
    return "Pasto creato nel diario con «${item?.foodName ?: ""}» a 100 g (valori per 100 g dell'etichetta): " +
        "aggiusta la quantita' reale nel diario. Fibre, zuccheri, saturi e sale restano nella revisione OCR, non importati in questo passo."
}
