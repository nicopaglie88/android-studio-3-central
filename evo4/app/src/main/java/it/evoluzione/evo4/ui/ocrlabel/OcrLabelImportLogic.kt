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

/**
 * Quantita' effettiva dell'import (passo 363): quella dichiarata
 * dall'utente in schermata vince; altrimenti la porzione SCRITTA in
 * etichetta, se letta; altrimenti 100 g dichiarati come base.
 * Fuori intervallo 1-2000 g = null (rifiuto dichiarato dal chiamante).
 */
fun ocrLabelEffectiveQuantityGrams(candidate: LabelCandidate?, declaredGrams: Double?): Double? {
    val q = declaredGrams ?: candidate?.nutrients?.portionGrams ?: 100.0
    return if (q.isNaN() || q.isInfinite() || q < 1.0 || q > 2000.0) null else q
}

/**
 * Guardia anti-doppione (passo 364): un pasto gia' presente con stessa
 * data, stesso tipo, stesso alimento (nome normalizzato) e stessa
 * quantita' rende la nuova importazione un doppione dichiarato.
 * Quantita' o tipo diversi = pasto diverso, mai bloccato.
 */
fun labelMealAlreadyImported(
    existingMeals: List<FoodMealRecord>,
    mealDate: String,
    mealType: String,
    foodName: String,
    quantityGrams: Double,
): Boolean {
    val wanted = foodName.trim().lowercase()
    return existingMeals.any { meal ->
        meal.mealDate == mealDate && meal.mealType.equals(mealType, ignoreCase = true) &&
            meal.items.any {
                it.foodName.trim().lowercase() == wanted && it.quantity == quantityGrams
            }
    }
}

fun buildMealFromOcrLabel(
    candidate: LabelCandidate?,
    mealId: String,
    mealDate: String,
    mealType: String,
    declaredGrams: Double? = null,
    existingMeals: List<FoodMealRecord> = emptyList(),
): OcrLabelImportResult {
    val food = importableLabelFood(candidate)
        ?: return OcrLabelImportResult(null,
            "Nessun alimento pronto dopo revisione: importazione rifiutata, nessun pasto creato")
    val quantity = ocrLabelEffectiveQuantityGrams(candidate, declaredGrams)
        ?: return OcrLabelImportResult(null,
            "Quantita' fuori intervallo (1-2000 g): importazione rifiutata, nessun pasto creato")
    if (labelMealAlreadyImported(existingMeals, mealDate, mealType, food.name, quantity)) {
        return OcrLabelImportResult(null,
            "«${food.name}» a ${quantity} g e' gia' nel diario per questa data e tipo pasto: " +
                "importazione rifiutata per evitare un doppione; se e' un secondo pasto uguale, cambia quantita' o tipo")
    }
    var meal = createMeal(mealId, mealDate, mealType)
        ?: return OcrLabelImportResult(null,
            "Data o tipo pasto non validi: importazione rifiutata, nessun pasto creato")
    val n = food.nutrients
    fun scaled(v: Double?): Double? = v?.let { it * quantity / 100.0 }
    meal = addItem(meal, food.name, quantity, "g", scaled(n.kcalPer100), scaled(n.proteinG), scaled(n.carbsG), scaled(n.fatG))
    if (meal.items.isEmpty()) {
        return OcrLabelImportResult(null,
            "Alimento «${food.name}» rifiutato dalle regole diario: importazione rifiutata, nessun pasto creato")
    }
    return OcrLabelImportResult(meal, null)
}

/**
 * Voce di catalogo per-100g dell'alimento revisionato (passo 363), nello
 * stesso formato FoodItemRecord del database alimenti della chat: cosi'
 * l'alimento letto da un'etichetta si ritrova nella chat alimenti senza
 * rileggere l'etichetta. Null se non importabile o senza kcal scritta
 * (il catalogo chat richiede la kcal: limite dichiarato, mai inventata).
 */
fun labelFoodCatalogEntry(candidate: LabelCandidate?): it.evoluzione.evo4.data.model.FoodItemRecord? {
    val food = importableLabelFood(candidate) ?: return null
    val n = food.nutrients
    if (n.kcalPer100 == null) return null
    return it.evoluzione.evo4.data.model.FoodItemRecord(
        foodName = food.name, quantity = 100.0, quantityUnit = "g",
        caloriesKcal = n.kcalPer100, proteinG = n.proteinG,
        carbohydrateG = n.carbsG, fatG = n.fatG, fiberG = n.fiberG, brand = null,
    )
}

/**
 * Revisione DOPO un'importazione etichetta riuscita (passo 401,
 * fronte 2 — stessa regola del passo 400 per le schede): finora il
 * candidato revisionato restava attivo dopo l'import nel diario, e
 * un secondo «Importa» con quantita' o tipo pasto diversi aggirava
 * la guardia anti-doppione del passo 364 (la firma include quantita'
 * e tipo), creando un secondo pasto dalla stessa lettura. Ora
 * l'importazione riuscita CONSUMA la revisione: candidato nullo e
 * righe non riconosciute chiuse, testo che lo dichiara; una nuova
 * importazione richiede una nuova lettura/revisione, e dal candidato
 * consumato buildMealFromOcrLabel rifiuta con motivo dichiarato.
 * Un'importazione RIFIUTATA non consuma nulla: la revisione resta
 * correggibile e ritentabile.
 */
data class OcrLabelReviewAfterImport(
    val candidate: LabelCandidate?,
    val unrecognizedLines: List<String>,
    val text: String,
)

/** Stato della revisione etichetta dopo un import riuscito: chiusa e dichiarata, mai riutilizzabile in silenzio. */
fun consumeOcrLabelReviewAfterImport(meal: FoodMealRecord): OcrLabelReviewAfterImport =
    OcrLabelReviewAfterImport(
        candidate = null,
        unrecognizedLines = emptyList(),
        text = ocrLabelImportDoneText(meal) +
            " Revisione chiusa dopo l'importazione (passo 401): il candidato usato non resta attivo, " +
            "cosi' la stessa lettura non puo' creare un secondo pasto cambiando solo quantita' o tipo pasto; " +
            "per importare di nuovo serve una nuova lettura con revisione.",
    )

/** Testo di esito importazione diario, onesto su quantita' e campi non portati. */
fun ocrLabelImportDoneText(meal: FoodMealRecord): String {
    val item = meal.items.firstOrNull()
    val q = item?.quantity?.let { if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString() } ?: "100"
    return "Pasto creato nel diario con «${item?.foodName ?: ""}» a $q g (valori dell'etichetta scalati dalla base per 100 g): " +
        "l'alimento e' anche salvato nel database alimenti della chat, se ha la kcal scritta. " +
        "Fibre, zuccheri, saturi e sale restano nella revisione OCR, non importati in questo passo."
}
