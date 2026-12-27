package it.evoluzione.evo4.ui.diario

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Logica pura del Diario / aggiunta pasto — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole:
 * - tipi pasto chiusi (colazione/pranzo/cena/spuntino, codici backend invariati);
 *   tipo sconosciuto, data vuota o id vuoto = creazione rifiutata (null);
 * - un pasto creato dal client ha backendId = UUID client provvisorio e
 *   externalRequestId = stesso UUID: e' la chiave di dedup gia' verificata
 *   (FoodStoreCheck) con cui la sync futura sostituisce la bozza con l'UUID
 *   server senza duplicati; source = "app", mai "chat";
 * - voce: nome obbligatorio; quantita', se presente, > 0; kcal e macro, se
 *   presenti, >= 0 e non NaN. Valori assenti restano null (N/D onesto), mai
 *   zero inventati per una voce senza dati;
 * - residuo mostrato solo con un fabbisogno reale: senza fabbisogno = null,
 *   mai una stima inventata (SPEC-HOME §2.6/§3).
 */
val MEAL_TYPES: List<Pair<String, String>> = listOf(
    "breakfast" to "Colazione",
    "postworkout" to "Postworkout",
    "lunch" to "Pranzo",
    "snack" to "Spuntino",
    "dinner" to "Cena",
    "prenanna" to "Prenanna",
)

fun mealTypeLabel(code: String): String =
    MEAL_TYPES.firstOrNull { it.first == code }?.second ?: code

fun createMeal(id: String, mealDate: String, mealType: String): FoodMealRecord? {
    if (id.isBlank() || mealDate.isBlank()) return null
    if (MEAL_TYPES.none { it.first == mealType }) return null
    return FoodMealRecord(
        backendId = id, mealDate = mealDate, mealType = mealType,
        source = "app", externalRequestId = id, items = emptyList(),
    )
}

private fun validAmount(v: Double?, strictlyPositive: Boolean): Boolean =
    v == null || (!v.isNaN() && if (strictlyPositive) v > 0.0 else v >= 0.0)

fun addItem(
    meal: FoodMealRecord, foodName: String, quantity: Double?, quantityUnit: String?,
    caloriesKcal: Double?, proteinG: Double?, carbohydrateG: Double?, fatG: Double?,
): FoodMealRecord {
    val clean = foodName.trim()
    if (clean.isEmpty()) return meal
    if (!validAmount(quantity, strictlyPositive = true)) return meal
    if (!validAmount(caloriesKcal, false) || !validAmount(proteinG, false) ||
        !validAmount(carbohydrateG, false) || !validAmount(fatG, false)) return meal
    val item = FoodItemRecord(
        foodName = clean, quantity = quantity,
        quantityUnit = quantityUnit?.trim()?.takeIf { it.isNotEmpty() },
        caloriesKcal = caloriesKcal, proteinG = proteinG,
        carbohydrateG = carbohydrateG, fatG = fatG, fiberG = null, brand = null,
    )
    return meal.copy(items = meal.items + item)
}

fun removeItem(meal: FoodMealRecord, itemIndex: Int): FoodMealRecord {
    if (itemIndex !in meal.items.indices) return meal
    return meal.copy(items = meal.items.filterIndexed { i, _ -> i != itemIndex })
}

/** Riepilogo di un pasto per la lista Diario: "Pranzo · 472 kcal · P 36g · C 40g · G 19g". */
fun mealSummary(meal: FoodMealRecord): String =
    "${mealTypeLabel(meal.mealType)} · ${fmtIntIT(meal.totalCaloriesKcal)} kcal · " +
        "P ${fmtIntIT(meal.totalProteinG)}g · C ${fmtIntIT(meal.totalCarbohydrateG)}g · G ${fmtIntIT(meal.totalFatG)}g"

/** Dettaglio di una voce: "200 g · 220 kcal", con N/D onesti per i campi assenti. */
fun itemDetail(item: FoodItemRecord): String {
    val qty = item.quantity?.let { "${fmtDecIT(it)} ${item.quantityUnit ?: ""}".trim() }
    val kcal = item.caloriesKcal?.let { "${fmtIntIT(it)} kcal" } ?: "kcal N/D"
    return listOfNotNull(qty, kcal).joinToString(" · ")
}

/** Riga del RIEPILOGO PASTI (layout Diario passo 484): uno slot per pasto, in ordine fisso. */
data class MealSlotSummary(
    val mealType: String,
    val label: String,
    /** Pasto reale salvato per questo tipo; null = slot vuoto dichiarato. */
    val meal: FoodMealRecord?,
    val items: List<FoodItemRecord>,
    val totalsText: String,
) {
    val isEmpty: Boolean get() = items.isEmpty()
    /** «rimuovi pasto» solo con almeno una voce (nota verifica remota 2026-12-24 10:26, passo 486):
     *  un pasto esistente ma vuoto non mostra l'azione di rimozione. */
    val canRemoveMeal: Boolean get() = meal != null && items.isNotEmpty()
}

/** Riepilogo a SEI pasti: slot in ordine fisso, somme solo dalle voci reali salvate. */
fun buildMealSlots(diary: DayDiary): List<MealSlotSummary> = MEAL_TYPES.map { (code, label) ->
    val items = diary.meals.filter { it.mealType == code }.flatMap { it.items }
    val kcal = items.sumOf { it.caloriesKcal ?: 0.0 }
    val p = items.sumOf { it.proteinG ?: 0.0 }
    val c = items.sumOf { it.carbohydrateG ?: 0.0 }
    val f = items.sumOf { it.fatG ?: 0.0 }
    MealSlotSummary(code, label, diary.meals.firstOrNull { it.mealType == code }, items,
        "${fmtIntIT(kcal)} kcal · P ${fmtIntIT(p)}g · C ${fmtIntIT(c)}g · G ${fmtIntIT(f)}g")
}

fun dayTotalsText(diary: DayDiary): String =
    "${fmtIntIT(diary.totalCaloriesKcal)} kcal · P ${fmtIntIT(diary.totalProteinG)}g · " +
        "C ${fmtIntIT(diary.totalCarbohydrateG)}g · G ${fmtIntIT(diary.totalFatG)}g"

data class DiarioState(
    val date: String,
    val meals: List<FoodMealRecord>,
    val header: String,
    val totalsText: String?,
    val residualText: String?,
    val emptyText: String?,
    /** Riepilogo pasti a 6 slot (passo 484): sempre presente, anche a giornata vuota. */
    val summary: List<MealSlotSummary> = emptyList(),
    val dayTotalText: String = "",
    /** Lotto 658 (Diario Pratico 22:34): tipi pasto con almeno una voce
     *  IERI — accendono la chip «Come ieri» nel pannello di quel pasto. */
    val yesterdayMealTypes: Set<String> = emptySet(),
    /** Lotto 671 (E21, Nicola 2026-12-27 05:20): riepilogo calorie nel
     *  formato consumate/obiettivo — obiettivo = fabbisogno automatico
     *  del giorno gia' in app; senza fabbisogno, solo le consumate
     *  (mai un obiettivo inventato). */
    val calorieGoalText: String = "",
)

/** Formato consumate/obiettivo del riepilogo calorie (E21). */
fun calorieGoalText(consumedKcal: Double, goalKcal: Double?): String =
    if (goalKcal != null && goalKcal > 0.0)
        "${fmtIntIT(consumedKcal)} / ${fmtIntIT(goalKcal)} kcal"
    else "${fmtIntIT(consumedKcal)} kcal"

/** E21: righe pasto STRETTE ma con altezza di tocco sicura. */
const val MEAL_ROW_MIN_TOUCH_DP = 48
const val MEAL_ROW_VERTICAL_PADDING_DP = 2

/** Tipi pasto di ieri con almeno una voce: la chip «Come ieri» esiste solo per questi. */
fun yesterdayMealTypesWithItems(yesterdayMeals: List<FoodMealRecord>): Set<String> =
    yesterdayMeals.filter { it.items.isNotEmpty() }.map { it.mealType }.toSet()

// ---- Lotto 659 (Diario Pratico 22:34): vista inseriti compatta ----

/** Testo a destra della riga pasto: totali del pasto, o «—» se vuoto (una riga sola). */
fun mealSlotRightText(slot: MealSlotSummary): String =
    if (slot.isEmpty) "—" else slot.totalsText

/** kcal a destra della riga alimento (la riga mostra nome e dettaglio a sinistra). */
fun itemRowKcalText(item: FoodItemRecord): String =
    item.caloriesKcal?.let { "${fmtIntIT(it)} kcal" } ?: "kcal N/D"

/** Testo a sinistra della riga alimento compatta: nome + quantita' (le kcal stanno a destra). */
fun itemRowLeftText(item: FoodItemRecord): String {
    val qty = item.quantity?.let { "${fmtDecIT(it)} ${item.quantityUnit ?: ""}".trim() }
    return if (qty.isNullOrEmpty()) item.foodName else "${item.foodName} · $qty"
}

// ---- Lotto 661 (correzioni di Nicola sulla 924, 2026-12-26 23:02):
// scelta del pasto con ELENCO A SCOMPARSA nel pannello ----

/**
 * Opzioni dell'elenco a scomparsa del pannello: i sei pasti in ordine
 * fisso. Il pannello si apre preimpostato sul pasto della riga toccata,
 * ma il pasto si puo' cambiare DA LI' senza chiudere il pannello.
 */
fun panelMealOptions(): List<Pair<String, String>> = MEAL_TYPES

/**
 * Cambio pasto dall'elenco a scomparsa: un codice valido sostituisce
 * il pasto del pannello (analisi e «Salva» vanno al nuovo pasto);
 * un codice sconosciuto NON cambia nulla (mai un pasto inventato).
 */
fun panelMealSelection(current: String, chosen: String): String =
    if (MEAL_TYPES.any { it.first == chosen }) chosen else current

// ---- Lotto 658: MISURA tocchi prima/dopo (Diario Pratico, punto 5) ----

/**
 * Un flusso di inserimento come sequenza di AZIONI distinte di Nicola
 * (un tap oppure una digitazione completa). Il conteggio e' la lunghezza
 * della sequenza: i flussi nuovi devono essere piu' corti dei vecchi,
 * non solo spostati. «Prima» = pannello 484 (Aggiungi pasto →
 * biforcazione Chat/Lista → metodo); «dopo» = pannello unico 658
 * (la riga pasto e' il tasto, pannello gia' fissato sul pasto).
 */
data class TapFlow(val name: String, val beforeSteps: List<String>, val afterSteps: List<String>) {
    val beforeCount: Int get() = beforeSteps.size
    val afterCount: Int get() = afterSteps.size
}

val DIARIO_TAP_FLOWS: List<TapFlow> = listOf(
    // Lotto 671 (E21, Nicola 2026-12-27 05:20): MISURA ONESTA prima/dopo
    // E21. «Prima» = flussi della 927 (riga pasto + riga 4 icone +
    // «Analizza»); «dopo» = riepilogo-scelta + riquadro stile Muse
    // («+», anteprime, freccia di invio). Testo e come-ieri INVARIATI;
    // foto/fotocamera/barcode +1 azione: e' il prezzo dichiarato del
    // «+» e dell'anteprima verificabile prima dell'invio (scelta di
    // Nicola nelle foto di riferimento), non un passaggio nascosto.
    TapFlow("testo",
        beforeSteps = listOf("tocca la riga del pasto", "digita il testo", "Analizza", "Salva"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "digita il testo nel riquadro",
            "freccia di invio", "Salva")),
    TapFlow("foto",
        beforeSteps = listOf("tocca la riga del pasto", "icona foto nel pannello",
            "scatta/scegli la foto (sistema)", "Salva"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "«+» nel riquadro",
            "Galleria", "scegli la foto (sistema) — anteprima nel riquadro", "freccia di invio", "Salva")),
    TapFlow("barcode",
        beforeSteps = listOf("tocca la riga del pasto", "icona codice a barre nel pannello"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "«+» nel riquadro",
            "Codice a barre")),
    TapFlow("come ieri",
        beforeSteps = listOf("tocca la riga del pasto", "chip «Come ieri»", "Salva"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "chip «Come ieri»", "Salva")),
    TapFlow("fotocamera",
        beforeSteps = listOf("tocca la riga del pasto", "icona fotocamera nel pannello",
            "scatta la foto (sistema)", "Salva"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "«+» nel riquadro",
            "Fotocamera", "scatta la foto (sistema) — anteprima nel riquadro", "freccia di invio", "Salva")),
    TapFlow("voce",
        beforeSteps = listOf("tocca la riga del pasto", "icona microfono nel pannello",
            "detta i cibi", "Analizza", "Salva"),
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)", "icona microfono nel riquadro",
            "detta i cibi (testo nel campo)", "freccia di invio", "Salva")),
)

fun buildDiario(date: String, diary: DayDiary, requirementKcal: Double?): DiarioState {
    val meals = diary.meals.sortedBy { meal ->
        MEAL_TYPES.indexOfFirst { it.first == meal.mealType }.let { if (it < 0) MEAL_TYPES.size else it }
    }
    if (meals.isEmpty()) {
        return DiarioState(date, emptyList(), "Nessun pasto oggi", null, null,
            "Nessun pasto registrato oggi: aggiungi il primo pasto qui sotto",
            buildMealSlots(diary), dayTotalsText(diary),
            calorieGoalText = calorieGoalText(diary.totalCaloriesKcal, requirementKcal))
    }
    val totals = "${meals.size} pasti · ${fmtIntIT(diary.totalCaloriesKcal)} kcal · " +
        "P ${fmtIntIT(diary.totalProteinG)}g · C ${fmtIntIT(diary.totalCarbohydrateG)}g · G ${fmtIntIT(diary.totalFatG)}g"
    val residual = requirementKcal?.let {
        "Residuo sul fabbisogno: ~${fmtIntIT(diary.residualKcal(it))} kcal"
    }
    return DiarioState(date, meals, "Oggi ${fmtIntIT(diary.totalCaloriesKcal)} kcal", totals, residual, null,
        buildMealSlots(diary), dayTotalsText(diary),
        calorieGoalText = calorieGoalText(diary.totalCaloriesKcal, requirementKcal))
}
