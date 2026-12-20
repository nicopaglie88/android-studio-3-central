package it.evoluzione.evo4.ui.guidachat

/**
 * Logica pura della GUIDA DIARIO DA CHAT E INSERIMENTO ACCESSIBILE
 * (checklist P1-46: «Guida diario da chat e inserimento accessibile»).
 * - nessuna rete/Android API: la proposta da chat e' DICHIARATA dal
 *   chiamante (tipo pasto, alimento, quantita', valori) e la conferma
 *   di revisione e' dichiarata esplicitamente, mai presunta dal solo
 *   arrivo di un messaggio in chat;
 * - STRUTTURA fissa di 5 passi guida in sequenza: pasto, alimento,
 *   quantita', valori, revisione; un passo conta completo solo con
 *   i suoi dati dichiarati validi, mai completato a indovinare;
 * - tipo pasto solo tra i codici backend invariati del Diario
 *   (breakfast/lunch/dinner/snack): codice sconosciuto rifiutato
 *   conteggiato, mai mappato a indovinare su un altro pasto;
 * - nome alimento vuoto = passo alimento NON dichiarato; quantita'
 *   non positiva o non finita e valori nutrizionali negativi o non
 *   finiti = rifiutati conteggiati, mai corretti, azzerati o stimati;
 *   valori assenti restano NON dichiarati (N/D onesto), mai inventati;
 * - BOZZA di inserimento costruita solo con tutti i passi completi
 *   E la revisione confermata in modo dichiarato; senza conferma la
 *   bozza e' nulla con motivo dichiarato: nessun inserimento
 *   automatico da chat, mai;
 * - INSERIMENTO ACCESSIBILE: struttura fissa di 3 requisiti
 *   dichiarati (etichette descrittive per ogni campo, target di
 *   tocco >= 48 dp, conferma esplicita prima dell'inserimento);
 *   requisito non dichiarato = NON dichiarato, mai presunto
 *   soddisfatto; id sconosciuti e duplicati rifiutati conteggiati;
 * - inserimento reale nel Diario dichiarato NON collegato
 *   (diaryInsertionConnected=false): questa logica prepara solo la
 *   bozza dichiarata; se un giorno la bozza entra nel Diario, la
 *   fonte resta quella del client («app», come in DiarioLogic),
 *   mai un inserimento silenzioso da chat;
 * - completezza solo con i 5 passi completi, i 3 requisiti di
 *   accessibilita' dichiarati e zero rifiuti.
 */

data class GuideStepSpec(
    val id: String,
    val label: String,
)

val ChatGuideStepsSpec: List<GuideStepSpec> = listOf(
    GuideStepSpec("pasto", "Tipo di pasto"),
    GuideStepSpec("alimento", "Alimento descritto in chat"),
    GuideStepSpec("quantita", "Quantita'"),
    GuideStepSpec("valori", "Valori nutrizionali"),
    GuideStepSpec("revisione", "Revisione e conferma esplicita"),
)

/** Codici pasto backend invariati, gli stessi di DiarioLogic.MEAL_TYPES. */
val ChatGuideMealTypes: List<Pair<String, String>> = listOf(
    "breakfast" to "Colazione",
    "lunch" to "Pranzo",
    "dinner" to "Cena",
    "snack" to "Spuntino",
)

data class GuideA11ySpec(
    val id: String,
    val label: String,
)

val ChatGuideA11ySpec: List<GuideA11ySpec> = listOf(
    GuideA11ySpec("etichette_campi", "Etichetta descrittiva dichiarata per ogni campo"),
    GuideA11ySpec("target_48dp", "Target di tocco di almeno 48 dp dichiarati"),
    GuideA11ySpec("conferma_esplicita", "Conferma esplicita dichiarata prima dell'inserimento"),
)

/** Proposta da chat dichiarata: ogni campo assente resta NON dichiarato, mai inventato. */
data class DeclaredChatProposal(
    val mealType: String? = null,
    val foodName: String? = null,
    val quantity: Double? = null,
    val quantityUnit: String? = null,
    val caloriesKcal: Double? = null,
    val proteinG: Double? = null,
    val carbohydrateG: Double? = null,
    val fatG: Double? = null,
    /** Revisione confermata solo se dichiarata esplicitamente dal chiamante. */
    val reviewConfirmed: Boolean = false,
)

data class GuideStepStatus(
    val spec: GuideStepSpec,
    val complete: Boolean,
    val statusText: String,
)

data class GuideDraft(
    val mealType: String,
    val mealLabel: String,
    val foodName: String,
    val quantity: Double,
    val quantityUnit: String?,
    val caloriesKcal: Double,
    val proteinG: Double?,
    val carbohydrateG: Double?,
    val fatG: Double?,
    val statusText: String,
)

data class ChatGuideState(
    val steps: List<GuideStepStatus>,
    /** Bozza pronta solo con tutti i passi completi e revisione confermata; altrimenti null. */
    val draft: GuideDraft?,
    val draftBlockedReason: String?,
    val declaredA11y: List<String>,
    val missingA11y: List<String>,
    val unknownMealTypeRejected: Boolean,
    val invalidQuantityRejected: Boolean,
    val invalidValuesRejected: Int,
    val unknownA11y: Int,
    val duplicateA11y: Int,
    /** Inserimento reale nel Diario NON collegato, dichiarato. */
    val diaryInsertionConnected: Boolean = false,
    val complete: Boolean,
    val statusText: String,
)

private fun validAmount(v: Double?, strictlyPositive: Boolean): Boolean =
    v != null && v.isFinite() && if (strictlyPositive) v > 0.0 else v >= 0.0

fun buildChatGuideState(
    proposal: DeclaredChatProposal,
    declaredA11yIds: List<String>,
): ChatGuideState {
    val mealCode = proposal.mealType?.trim()?.takeIf { it.isNotEmpty() }
    val meal = ChatGuideMealTypes.firstOrNull { it.first == mealCode }
    val unknownMeal = mealCode != null && meal == null

    val foodName = proposal.foodName?.trim()?.takeIf { it.isNotEmpty() }

    val quantityValid = validAmount(proposal.quantity, strictlyPositive = true)
    val invalidQuantity = proposal.quantity != null && !quantityValid
    val quantityUnit = proposal.quantityUnit?.trim()?.takeIf { it.isNotEmpty() }

    val valueFields = listOf(proposal.caloriesKcal, proposal.proteinG, proposal.carbohydrateG, proposal.fatG)
    val invalidValues = valueFields.count { it != null && !validAmount(it, strictlyPositive = false) }
    val caloriesValid = validAmount(proposal.caloriesKcal, strictlyPositive = false)

    val steps = ChatGuideStepsSpec.map { spec ->
        when (spec.id) {
            "pasto" -> GuideStepStatus(spec, meal != null, when {
                meal != null -> "Passo pasto completo: ${meal.second} dichiarato"
                unknownMeal -> "Passo pasto NON completo: tipo «$mealCode» sconosciuto rifiutato, mai mappato a indovinare"
                else -> "Passo pasto NON completo: tipo pasto non dichiarato, mai presunto"
            })
            "alimento" -> GuideStepStatus(spec, foodName != null,
                if (foodName != null) "Passo alimento completo: «$foodName» dichiarato"
                else "Passo alimento NON completo: nome alimento non dichiarato, mai inventato dalla chat")
            "quantita" -> GuideStepStatus(spec, quantityValid, when {
                quantityValid -> "Passo quantita' completo: ${proposal.quantity} ${quantityUnit ?: "(unita' NON dichiarata)"} dichiarati"
                invalidQuantity -> "Passo quantita' NON completo: quantita' ${proposal.quantity} non positiva o non finita rifiutata, mai corretta"
                else -> "Passo quantita' NON completo: quantita' non dichiarata, mai stimata"
            })
            "valori" -> GuideStepStatus(spec, caloriesValid, when {
                caloriesValid -> "Passo valori completo: kcal dichiarate ${proposal.caloriesKcal}" +
                    if (invalidValues > 0) ", ma $invalidValues valori dichiarati non validi rifiutati" else ""
                proposal.caloriesKcal != null -> "Passo valori NON completo: kcal ${proposal.caloriesKcal} negative o non finite rifiutate, mai corrette"
                else -> "Passo valori NON completo: kcal non dichiarate, mai inventate; i macro assenti restano N/D onesti"
            })
            else -> GuideStepStatus(spec, proposal.reviewConfirmed,
                if (proposal.reviewConfirmed) "Passo revisione completo: conferma esplicita dichiarata"
                else "Passo revisione NON completo: conferma NON dichiarata, mai presunta dall'arrivo del messaggio in chat")
        }
    }
    val allStepsComplete = steps.all { it.complete }

    val specIds = ChatGuideA11ySpec.map { it.id }
    var unknownA11y = 0
    var duplicateA11y = 0
    val declaredA11y = ArrayList<String>()
    for (raw in declaredA11yIds) {
        val id = raw.trim()
        if (id !in specIds) { unknownA11y++; continue }
        if (id in declaredA11y) { duplicateA11y++; continue }
        declaredA11y.add(id)
    }
    val missingA11y = specIds.filter { it !in declaredA11y }

    val draft = if (allStepsComplete) GuideDraft(
        mealType = meal!!.first, mealLabel = meal.second, foodName = foodName!!,
        quantity = proposal.quantity!!, quantityUnit = quantityUnit,
        caloriesKcal = proposal.caloriesKcal!!,
        proteinG = proposal.proteinG?.takeIf { validAmount(it, strictlyPositive = false) },
        carbohydrateG = proposal.carbohydrateG?.takeIf { validAmount(it, strictlyPositive = false) },
        fatG = proposal.fatG?.takeIf { validAmount(it, strictlyPositive = false) },
        statusText = "Bozza da chat guidata pronta dai soli dati dichiarati: ${meal.second}, «$foodName», " +
            "quantita' ${proposal.quantity} ${quantityUnit ?: ""}, ${proposal.caloriesKcal} kcal; " +
            "inserimento reale nel Diario NON collegato, dichiarato: la bozza non e' inserita automaticamente",
    ) else null
    val blockedReason = when {
        draft != null -> null
        !proposal.reviewConfirmed && steps.dropLast(1).all { it.complete } ->
            "Bozza bloccata: manca solo la conferma esplicita di revisione dichiarata, mai presunta"
        else -> "Bozza bloccata: passi guida non completi (${steps.filter { !it.complete }.joinToString(", ") { it.spec.id }}), nessun inserimento inventato"
    }

    val complete = allStepsComplete && missingA11y.isEmpty() &&
        !unknownMeal && !invalidQuantity && invalidValues == 0 && unknownA11y == 0 && duplicateA11y == 0

    val statusText = buildString {
        append("Guida diario da chat dai soli dati dichiarati: passi completi ${steps.count { it.complete }}/${steps.size}")
        if (draft != null) append("; bozza pronta per ${draft.mealLabel}, «${draft.foodName}», ${draft.caloriesKcal} kcal")
        else append("; ").append(blockedReason)
        append("; accessibilita' dichiarata ${declaredA11y.size}/${specIds.size}")
        if (missingA11y.isNotEmpty()) append(" (mancano: ${missingA11y.joinToString(", ")}, mai presunti soddisfatti)")
        if (unknownMeal) append("; tipo pasto sconosciuto rifiutato")
        if (invalidQuantity) append("; quantita' non valida rifiutata, mai corretta")
        if (invalidValues > 0) append("; $invalidValues valori nutrizionali non validi rifiutati, mai corretti")
        if (unknownA11y > 0) append("; $unknownA11y requisiti accessibilita' sconosciuti rifiutati")
        if (duplicateA11y > 0) append("; $duplicateA11y requisiti accessibilita' duplicati rifiutati (vale la prima dichiarazione)")
        append(if (complete) "; guida completa dichiarata con inserimento accessibile dichiarato"
        else "; guida completa NON dichiarata")
        append("; inserimento reale nel Diario NON collegato, dichiarato: nessun inserimento automatico da chat")
    }
    return ChatGuideState(steps, draft, blockedReason, declaredA11y, missingA11y,
        unknownMeal, invalidQuantity, invalidValues, unknownA11y, duplicateA11y,
        false, complete, statusText)
}

// ---------- Persistenza tollerante ----------

private fun fmtNum(v: Double?): String = v?.let {
    if (it == it.toLong().toDouble()) it.toLong().toString() else it.toString()
} ?: ""

/** Una riga: tipoPasto|alimento|quantita'|unita'|kcal|proteine|carboidrati|grassi|revisione(1/0). Campi assenti = vuoti. */
fun serializeChatProposal(p: DeclaredChatProposal): String =
    listOf(p.mealType ?: "", p.foodName ?: "", fmtNum(p.quantity), p.quantityUnit ?: "",
        fmtNum(p.caloriesKcal), fmtNum(p.proteinG), fmtNum(p.carbohydrateG), fmtNum(p.fatG),
        if (p.reviewConfirmed) "1" else "0").joinToString("|")

/**
 * Parse tollerante: tipo pasto sconosciuto lasciato NON dichiarato,
 * numeri non validi (non numerici, quantita' non positiva, valori
 * negativi) lasciati NON dichiarati, mai corretti ne' stimati;
 * la validazione completa la fa buildChatGuideState.
 */
fun parseChatProposal(raw: String?): DeclaredChatProposal {
    if (raw.isNullOrBlank()) return DeclaredChatProposal()
    val f = raw.split("\n").first().split("|")
    fun num(i: Int): Double? = f.getOrNull(i)?.trim()?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }
    val meal = f.getOrNull(0)?.trim()?.takeIf { code -> ChatGuideMealTypes.any { it.first == code } }
    return DeclaredChatProposal(
        mealType = meal,
        foodName = f.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() },
        quantity = num(2)?.takeIf { it > 0.0 },
        quantityUnit = f.getOrNull(3)?.trim()?.takeIf { it.isNotEmpty() },
        caloriesKcal = num(4)?.takeIf { it >= 0.0 },
        proteinG = num(5)?.takeIf { it >= 0.0 },
        carbohydrateG = num(6)?.takeIf { it >= 0.0 },
        fatG = num(7)?.takeIf { it >= 0.0 },
        reviewConfirmed = f.getOrNull(8)?.trim() == "1",
    )
}

/** Una riga per requisito dichiarato, solo l'id. */
fun serializeDeclaredA11y(ids: List<String>): String = ids.joinToString("\n")

/** Parse tollerante: righe vuote saltate; sconosciuti e duplicati li conta buildChatGuideState. */
fun parseDeclaredA11y(raw: String?): List<String> =
    raw?.split("\n")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()

// ---------- Schermata (passo 177): stato, operazioni dichiarate, store ----------

data class ChatGuideUiState(
    val proposal: DeclaredChatProposal,
    val declaredA11y: List<String>,
    val guide: ChatGuideState,
    /** Inserimento reale nel Diario NON collegato, dichiarato. */
    val diaryInsertionConnected: Boolean = false,
    val savedMessage: String? = null,
) {
    val statusText: String get() = guide.statusText
}

fun buildChatGuideUiState(
    proposal: DeclaredChatProposal,
    declaredA11y: List<String>,
): ChatGuideUiState = ChatGuideUiState(
    proposal = proposal,
    declaredA11y = declaredA11y,
    guide = buildChatGuideState(proposal, declaredA11y),
    diaryInsertionConnected = false,
)

data class ChatProposalResult(val proposal: DeclaredChatProposal, val reason: String?)

/**
 * Sostituisce la proposta dichiarata: un campo testuale (tipo pasto,
 * alimento, unita') con separatori di persistenza (| o a capo) =
 * rifiuto senza modifiche, mai riscritto in silenzio; gli altri
 * valori restano dichiarati come sono e li valida buildChatGuideState
 * (sconosciuti/non positivi/negativi rifiutati conteggiati, mai corretti).
 */
fun setDeclaredChatProposal(
    declared: DeclaredChatProposal,
    proposal: DeclaredChatProposal,
): ChatProposalResult {
    val texts = listOf(proposal.mealType, proposal.foodName, proposal.quantityUnit)
    if (texts.any { it != null && (it.contains('|') || it.contains('\n')) })
        return ChatProposalResult(declared, "Campo testuale con separatori non ammessi (| o a capo): rifiutato, mai riscritto in silenzio")
    return ChatProposalResult(proposal, null)
}

data class ChatA11yResult(val declared: List<String>, val reason: String?)

/** Dichiara un requisito: id sconosciuto alla struttura o gia' dichiarato = rifiuto senza modifiche, mai mappato ne' duplicato. */
fun addDeclaredA11y(
    declared: List<String>,
    id: String,
): ChatA11yResult {
    val k = id.trim()
    if (ChatGuideA11ySpec.none { it.id == k })
        return ChatA11yResult(declared, "Requisito accessibilita' «$k» sconosciuto alla struttura: rifiutato, mai mappato a indovinare")
    if (k in declared)
        return ChatA11yResult(declared, "Requisito accessibilita' «$k» gia' dichiarato: rifiutato, vale la prima dichiarazione")
    return ChatA11yResult(declared + k, null)
}

/** Rimozione di un requisito non dichiarato = rifiuto senza modifiche. */
fun removeDeclaredA11y(
    declared: List<String>,
    id: String,
): ChatA11yResult {
    val k = id.trim()
    if (k !in declared)
        return ChatA11yResult(declared, "Requisito accessibilita' «$k» non dichiarato: rimozione rifiutata")
    return ChatA11yResult(declared - k, null)
}

/** Numero dichiarato da testo: vuoto = NON dichiarato (null); non numerico o non finito = rifiutato (mai corretto). */
fun parseDeclaredGuideNumber(raw: String?): Double? =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it.isFinite() }

interface ChatGuideStore {
    fun readProposalRaw(): String?
    fun writeProposalRaw(raw: String)
    fun readA11yRaw(): String?
    fun writeA11yRaw(raw: String)
}

fun persistChatGuideData(
    store: ChatGuideStore,
    proposal: DeclaredChatProposal,
    declaredA11y: List<String>,
    message: String = "Proposta da chat guidata salvata su questo dispositivo",
): ChatGuideUiState {
    store.writeProposalRaw(serializeChatProposal(proposal))
    store.writeA11yRaw(serializeDeclaredA11y(declaredA11y))
    return buildChatGuideUiState(proposal, declaredA11y).copy(savedMessage = message)
}
