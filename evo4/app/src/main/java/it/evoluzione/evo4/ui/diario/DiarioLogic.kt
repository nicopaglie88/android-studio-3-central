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

/**
 * Lotto 873 (pacchetto K, punto K8; mockup 36 chat 4): collegamento
 * alla chat «Inserimento Alimenti» di ChatGPT dal Diario.
 * Lotto 881 (decisione della principale 2026-12-28 19:59): l'URL
 * esatto della conversazione NON sta piu' in questa logica ne' nel
 * repository pubblico — al tocco l'app lo chiede al Worker evo-canale
 * col JWT dell'utente (FoodChatUrlLogic, endpoint /diario/chat-url)
 * e apre l'URL restituito; il bersaglio vive solo lato server. Il
 * collegamento NON si dichiara attivo finche' non e' provato sul
 * dispositivo (collaudo chat 6 sulla build del pacchetto).
 */
fun foodChatCardTitle(): String = "Inserimento Alimenti con ChatGPT"

fun foodChatCardSubtitle(): String = "Apre la chat ChatGPT, fuori dall'app"

fun foodChatCardAction(): String = "Apri ›"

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

/**
 * Lotto 917 (A1/T6-35, dossier unico 2026-12-29): «Rimuovi pasto» a
 * CONFERMA IN DUE TAP — sul campo (build 1118) un tap solo eliminava
 * subito il pasto vero. Modello gia' in app (SedutaScreen: «Confermi?
 * Tocca ancora per cancellare»): il primo tap ARMA solo quel pasto,
 * il secondo tap sullo STESSO pasto esegue; un tap su un altro pasto
 * arma quello e non esegue nulla; un pasto non rimovibile non arma.
 */
enum class MealRemovalAction { IGNORE, ARM, EXECUTE }

fun mealRemovalAction(armedMealType: String?, tappedMealType: String, canRemove: Boolean): MealRemovalAction =
    when {
        !canRemove -> MealRemovalAction.IGNORE
        armedMealType == tappedMealType -> MealRemovalAction.EXECUTE
        else -> MealRemovalAction.ARM
    }

/** Etichetta onesta del tasto rimozione: la conferma si dichiara. */
fun mealRemovalLabel(armedMealType: String?, slotMealType: String): String =
    if (armedMealType == slotMealType) "Confermi? Tocca ancora per rimuovere" else "Rimuovi pasto"

/**
 * Lotto 984 (E101, fratello T6-35 metodo K): «Elimina voce» nel
 * dettaglio pasto — stessa classe distruttiva senza conferma del 917,
 * sulla singola voce. Stesso modello a due tap: chiave voce
 * «mealType:index»; il primo tap ARMA solo quella voce, il secondo
 * sulla stessa esegue; altra voce ri-arma e non esegue nulla.
 */
fun itemRemovalAction(armedItemKey: String?, tappedItemKey: String): MealRemovalAction =
    mealRemovalAction(armedItemKey, tappedItemKey, canRemove = true)

/** Etichetta onesta dell'azione sulla voce: la conferma si dichiara. */
fun itemRemovalLabel(armedItemKey: String?, tappedItemKey: String): String =
    if (armedItemKey == tappedItemKey) "Confermi? Tocca ancora per eliminare" else "Elimina voce"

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
    /** Lotto 671 (E21, Nicola 2026-12-27 05:20): riepilogo calorie nel
     *  formato consumate/obiettivo — obiettivo = fabbisogno automatico
     *  del giorno gia' in app; senza fabbisogno, solo le consumate
     *  (mai un obiettivo inventato). */
    val calorieGoalText: String = "",
    /** Lotto 885 (scheda n. 2): riepilogo UNICO del giorno
     *  (DaySummaryLogic, condiviso con la Dashboard); null = motore
     *  non calcolabile, nessun numero inventato. */
    val daySummary: it.evoluzione.evo4.ui.home.DayNutritionSummary? = null,
)

/** kcal di uno slot pasto (somma delle voci reali). */
fun mealSlotKcal(slot: MealSlotSummary): Double =
    slot.items.sumOf { it.caloriesKcal ?: 0.0 }

/** Formato consumate/obiettivo del riepilogo calorie (E21).
 *  Lotto 863 (E77 voce 3): in parole semplici — «136 di 2.203 kcal»:
 *  il formato-rapporto «136 / 2.203» non diceva cosa fosse il secondo
 *  numero. Valori e ripiego senza obiettivo invariati. */
fun calorieGoalText(consumedKcal: Double, goalKcal: Double?): String =
    if (goalKcal != null && goalKcal > 0.0)
        "${fmtIntIT(consumedKcal)} di ${fmtIntIT(goalKcal)} kcal"
    else "${fmtIntIT(consumedKcal)} kcal"

/** E21: righe pasto STRETTE ma con altezza di tocco sicura. */
const val MEAL_ROW_MIN_TOUCH_DP = 48
const val MEAL_ROW_VERTICAL_PADDING_DP = 2

// ---- Lotto 676 (E22, correzione da collaudo di Nicola sulla 933,
// 2026-12-27 05:56): DIARIO ANCORA PIU' COMPATTO ----

/**
 * Altezza riga pasto E22: 36 dp (E21 dichiarava un minimo di tocco di
 * 48 dp — SUPERATO dalla richiesta esplicita di Nicola «ancora troppo
 * larghi»: la compattezza vince sul minimo tattile generico). Le due
 * zone di tocco della riga (etichetta = selezione, zona destra =
 * dettaglio) restano distinte e separate, una riga non tocca l'altra
 * (interlinea [MEAL_ROW_GAP_DP]).
 */
const val MEAL_ROW_HEIGHT_DP = 36
const val MEAL_ROW_GAP_DP = 6

/** Barra TOTALE GIORNATA (barra inferiore della pagina Diario). */
const val DIARIO_TOTALE_BAR_DP = 48

// ---- Lotto 679+680 (E23, correzione da collaudo di Nicola sulla 935,
// 2026-12-27 06:48): «la chat va messa piu' in alto, sopra la barra a
// scomparsa» + «ed e' sparita la chat» ----

/**
 * DIAGNOSI E23 (provata dal codice, non a sensazione): sulla 935 il
 * pannello chat NON era guasto — era CHIUSO. `panelMealCode` partiva
 * da null e il pannello si rendeva solo dopo un tocco su una riga
 * pasto; un secondo tocco sulla stessa riga lo richiudeva. Aprendo il
 * Diario senza toccare una riga, la chat non esisteva nella pagina:
 * «sparita». Gli _actual Roborazzi non potevano vederlo: il test del
 * pannello lo apriva con un tocco esplicito, e le catture della pagina
 * sono senza stato chat. FIX: il pannello e' SEMPRE aperto sul Diario,
 * ancorato subito sotto il riepilogo; il tocco su una riga CAMBIA il
 * pasto del pannello, non lo chiude mai.
 */
/** Pasto iniziale del pannello secondo l'ora del giorno (fasce di
 *  Nicola: colazione prima dell'allenamento del mattino, postworkout
 *  dopo, poi pranzo/spuntino/cena/prenanna). E' solo il punto di
 *  partenza: il pasto si cambia con un tocco sul riepilogo. */
fun defaultPanelMealForHour(hour: Int): String = when (hour) {
    in 5..9 -> "breakfast"
    in 10..11 -> "postworkout"
    in 12..15 -> "lunch"
    in 16..17 -> "snack"
    in 18..22 -> "dinner"
    else -> "prenanna"
}

/**
 * Pasto con cui il pannello si presenta all'apertura del Diario.
 * REGOLA DI APERTURA (specifica E23; lotto 732, correzione della
 * deviazione provata a vista sulla 964 — pannello su Postworkout
 * alle 15:50): nell'APP decide la FASCIA ORARIA, perche' il
 * chiamante reale (MainActivity) passa selectedMealType = null:
 * prima passava l'ULTIMO pasto usato e la fascia non decideva
 * mai dopo il primo uso. Un valore esplicito vince solo dove un
 * chiamante lo dichiara apposta (fixture dei test screenshot).
 * Mai null: il pannello esiste sempre.
 */
fun initialPanelMeal(selectedMealType: String?, hour: Int): String =
    if (selectedMealType != null && MEAL_TYPES.any { it.first == selectedMealType }) selectedMealType
    else defaultPanelMealForHour(hour)

/**
 * Tocco su una riga del riepilogo col pannello sempre aperto: seleziona
 * quel pasto (anche se e' gia' quello aperto — il pannello NON si
 * chiude mai dal riepilogo); un codice sconosciuto non cambia nulla.
 */
fun panelMealAfterRowTap(current: String, tapped: String): String =
    if (MEAL_TYPES.any { it.first == tapped }) tapped else current

/**
 * Spazio riservato in fondo alla pagina per la barra di navigazione
 * di sistema (pillola dei gesti): la barra TOTALE GIORNATA lo riserva
 * con navigationBarsPadding, cosi' il suo testo resta SEMPRE sopra la
 * pillola e mai mezzo coperto (seconda meta' della diagnosi E23:
 * sulla 935, quando la barra a scomparsa si nascondeva scorrendo, la
 * distanza inferiore del contenitore scendeva alla sola maniglia e la
 * TOTALE — senza insets propri — cadeva sul bordo inferiore, dietro
 * la pillola). La barra a scomparsa e' coperta dalla distanza del
 * contenitore (FLOATING_BAR_CONTENT_CLEARANCE_DP a barra visibile).
 */
const val DIARIO_NAV_INSET_DP = 24

/** Spazio dichiarato per il pannello di inserimento aperto (stato
 *  iniziale: titolo, riquadro, fonti). */
const val DIARIO_PANEL_BUDGET_DP = 210

/**
 * Budget verticale della schermata Diario a 1080x2340 (360x780 dp,
 * scala caratteri 1.0): intestazione (Indietro + titolo + «Oggi» +
 * residuo + etichetta riepilogo, con le interlinee) + 6 righe pasto +
 * pannello + barra TOTALE devono stare in UNA schermata senza
 * coperture. Componenti dichiarate, verificate dal test host E22.
 */
fun diarioOneScreenBudgetDp(panelOpen: Boolean): Int {
    val header = 20 + 32 + 24 + 20 + 18 + 5 * 6 // voci + interlinee colonna
    val rows = 6 * MEAL_ROW_HEIGHT_DP + 5 * MEAL_ROW_GAP_DP
    val panel = if (panelOpen) DIARIO_PANEL_BUDGET_DP + 6 else 0
    // Lotto 680 (E23): la barra TOTALE riserva anche l'inset di
    // navigazione di sistema (DIARIO_NAV_INSET_DP) — il budget lo
    // conta, cosi' la prova resta onesta sul dispositivo vero.
    return header + rows + panel + DIARIO_TOTALE_BAR_DP + DIARIO_NAV_INSET_DP + 2 * 4 // padding verticale pagina
}

/** Altezza viewport di riferimento del collaudo (1080x2340 @3.0). */
const val DIARIO_VIEWPORT_DP = 780

// ---- Lotto 677 (E22 punto 2): apertura pasti registrati con tap
// dedicato, distinto dal tap di selezione ----

/** Le due azioni della riga pasto, mai ambigue. */
enum class MealRowTap { SELECT, DETAIL }

/**
 * Tap sulla ZONA DESTRA (valori + «›») di un pasto CON voci = apre il
 * dettaglio (voci con correzione/eliminazione). Tap sull'etichetta =
 * seleziona il pasto di inserimento. Zona destra di un pasto vuoto =
 * selezione (non c'e' nessun dettaglio da aprire).
 */
fun mealRowTap(detailZone: Boolean, slot: MealSlotSummary): MealRowTap =
    if (detailZone && !slot.isEmpty) MealRowTap.DETAIL else MealRowTap.SELECT

/** Testo della zona destra-dettaglio: totali + indicatore «›»; null se
 *  il pasto e' vuoto (nessun dettaglio, nessun indicatore). */
fun mealSlotDetailText(slot: MealSlotSummary): String? =
    if (slot.isEmpty) null else "${slot.totalsText} ›"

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

/**
 * Lotto 826 (E76, Nicola 2026-12-28 08:51): macro della singola voce
 * nel DETTAGLIO del pasto sola lettura — solo i valori presenti nella
 * voce («P 22g · C 8g · G 0g»); nessun valore presente = riga vuota,
 * mai macro inventate.
 */
fun itemMacroText(item: FoodItemRecord): String = listOfNotNull(
    item.proteinG?.let { "P ${fmtIntIT(it)}g" },
    item.carbohydrateG?.let { "C ${fmtIntIT(it)}g" },
    item.fatG?.let { "G ${fmtIntIT(it)}g" },
).joinToString(" · ")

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
        // Lotto 682 (E26, Nicola 2026-12-27): chip rimossa su sua
        // richiesta — il «come ieri» si scrive in chat, come usa lui.
        afterSteps = listOf("tocca la riga del pasto nel riepilogo (scelta)",
            "digita «<pasto> come ieri» nel riquadro", "freccia di invio", "Salva")),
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

fun buildDiario(date: String, diary: DayDiary, requirementKcal: Double?,
                goals: it.evoluzione.evo4.ui.home.MacroGoals =
                    it.evoluzione.evo4.ui.home.MacroGoals()): DiarioState {
    // Lotto 885: riepilogo unico condiviso con la Dashboard.
    val daySummary885 = it.evoluzione.evo4.ui.home.buildDaySummary(
        intakeKcal = diary.totalCaloriesKcal, projectedKcal = requirementKcal,
        macros = it.evoluzione.evo4.ui.home.MacroValues(
            diary.totalProteinG, diary.totalCarbohydrateG, diary.totalFatG),
        goals = goals)
    val meals = diary.meals.sortedBy { meal ->
        MEAL_TYPES.indexOfFirst { it.first == meal.mealType }.let { if (it < 0) MEAL_TYPES.size else it }
    }
    if (meals.isEmpty()) {
        return DiarioState(date, emptyList(), "Nessun pasto oggi", null, null,
            // Lotto 826 (E76): Diario sola lettura — l'inserimento
            // avviene fuori dall'app, dalla chat collegata.
            "Nessun pasto registrato oggi. L'inserimento avviene fuori " +
                "dall'app, dalla chat collegata: qui trovi i pasti " +
                "registrati, appena arrivano.",
            buildMealSlots(diary), dayTotalsText(diary),
            calorieGoalText = calorieGoalText(diary.totalCaloriesKcal,
                daySummary885.goalKcal.toDouble()),
            daySummary = daySummary885)
    }
    val totals = "${meals.size} pasti · ${fmtIntIT(diary.totalCaloriesKcal)} kcal · " +
        "P ${fmtIntIT(diary.totalProteinG)}g · C ${fmtIntIT(diary.totalCarbohydrateG)}g · G ${fmtIntIT(diary.totalFatG)}g"
    // Lotto 787 (E59, quadro C.10): ad assunte 0 il Residuo ridice
    // l'intero obiettivo gia' in testata (consumate/obiettivo) — doppione
    // muto; compare solo col primo pasto registrato.
    // Lotto 863 (E77 voce 3): «Restano ~... kcal» — via il gergo
    // tecnico precedente; regola di comparsa invariata.
    // Lotto 904 (scheda n. 13): il residuo è verso l'OBIETTIVO del
    // Diario, che ora è la somma Atwater dei macro (goalKcal del
    // riepilogo unico), non più verso le presunte; obiettivo 0 →
    // nessun residuo (N/D onesto).
    val residual = daySummary885.goalKcal.takeIf { it > 0 && diary.totalCaloriesKcal > 0.0 }?.let {
        "Restano ~${fmtIntIT(diary.residualKcal(it.toDouble()))} kcal"
    }
    return DiarioState(date, meals, "Oggi ${fmtIntIT(diary.totalCaloriesKcal)} kcal", totals, residual, null,
        buildMealSlots(diary), dayTotalsText(diary),
        calorieGoalText = calorieGoalText(diary.totalCaloriesKcal,
            daySummary885.goalKcal.toDouble()),
        daySummary = daySummary885)
}
