package it.evoluzione.evo4.ui.copiapasti

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord

/**
 * Logica pura di COPIA PASTO/GIORNATA e TEMPLATE PASTI (checklist
 * P1-16: copia pasto o giornata e template pasti).
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: opera solo sui pasti forniti dal
 *   chiamante (gia' letti dal diario locale);
 * - la copia e' ESATTA: voci, quantita' e valori vengono copiati
 *   tali e quali, i campi assenti restano null (mai zero o stime
 *   inventate) e i totali della copia coincidono con l'originale;
 * - ogni copia riceve un id nuovo fornito dal chiamante, usato
 *   anche come externalRequestId (chiave di idempotenza gia' in
 *   uso nel Diario): ripetere la stessa copia con lo stesso id
 *   nel giorno di destinazione = replay dichiarato, nessun
 *   duplicato creato;
 * - data di destinazione validata come data di calendario reale
 *   (AAAA-MM-GG); data non valida, id vuoto, pasto senza voci o
 *   tipo pasto sconosciuto = rifiuto dichiarato, mai una copia
 *   corretta o inventata in silenzio;
 * - copiare una giornata copia tutti i pasti con voci, salta e
 *   conta quelli vuoti, e dichiara quanti pasti erano gia'
 *   presenti (replay) nella destinazione;
 * - un template nasce solo da un pasto reale con voci e con un
 *   nome dichiarato; salvarlo con lo stesso nome (maiuscole
 *   ignorate) sostituisce il precedente, dichiarato, mai un
 *   duplicato; applicare un template crea un pasto nuovo con le
 *   voci del template, nella data e col tipo dichiarati;
 * - persistenza tollerante: righe corrotte o fuori intervallo
 *   saltate, mai template inventati.
 * Nessuna rete, nessun Android API in questo file.
 */

/** Tipi pasto chiusi, stessi codici backend del Diario. */
val MEAL_COPY_TYPES: List<String> = listOf("breakfast", "lunch", "dinner", "snack")

/** Data AAAA-MM-GG valida come data di calendario reale (anni bisestili inclusi). */
fun isValidMealDay(day: String): Boolean {
    val parts = day.trim().split("-")
    if (parts.size != 3) return false
    val year = parts[0].toIntOrNull() ?: return false
    val month = parts[1].toIntOrNull() ?: return false
    val date = parts[2].toIntOrNull() ?: return false
    if (parts[0].length != 4 || month !in 1..12 || date < 1) return false
    val leap = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0
    val daysInMonth = when (month) {
        2 -> if (leap) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }
    return date <= daysInMonth
}

data class MealCopyResult(
    /** Pasto copiato; null se la copia e' stata rifiutata. */
    val meal: FoodMealRecord?,
    /** true se la destinazione conteneva gia' questa copia (stesso id): nessun duplicato creato. */
    val alreadyPresent: Boolean,
    /** Motivo dichiarato del rifiuto, altrimenti null. */
    val reason: String?,
)

/**
 * Copia un pasto in un'altra data (o nella stessa, come nuovo
 * pasto) con id nuovo. [existingTarget] = pasti gia' presenti
 * nella data di destinazione, per il controllo di idempotenza.
 */
fun copyMeal(
    source: FoodMealRecord?,
    targetDate: String,
    newId: String,
    existingTarget: List<FoodMealRecord>,
): MealCopyResult {
    if (source == null) {
        return MealCopyResult(null, false, "Nessun pasto da copiare: originale non presente")
    }
    if (newId.isBlank()) {
        return MealCopyResult(null, false, "Id della copia vuoto: copia rifiutata")
    }
    if (!isValidMealDay(targetDate)) {
        return MealCopyResult(null, false, "Data di destinazione «$targetDate» non valida: usa una data reale AAAA-MM-GG")
    }
    if (source.mealType !in MEAL_COPY_TYPES) {
        return MealCopyResult(null, false, "Tipo pasto «${source.mealType}» non riconosciuto: copia rifiutata")
    }
    if (source.items.isEmpty()) {
        return MealCopyResult(null, false, "Il pasto originale non ha voci: copiare un pasto vuoto non crea nulla")
    }
    if (existingTarget.any { it.externalRequestId == newId || it.backendId == newId }) {
        return MealCopyResult(null, true, null)
    }
    val copied = FoodMealRecord(
        backendId = newId,
        mealDate = targetDate.trim(),
        mealType = source.mealType,
        source = "app",
        notes = source.notes,
        externalRequestId = newId,
        items = source.items.map { it.copy() },
    )
    return MealCopyResult(copied, false, null)
}

data class DayCopyResult(
    val meals: List<FoodMealRecord>,
    val copiedCount: Int,
    val skippedEmptyCount: Int,
    val alreadyPresentCount: Int,
    /** Motivo dichiarato se la giornata non e' copiabile, altrimenti null. */
    val reason: String?,
    val statusText: String,
)

/**
 * Copia tutti i pasti con voci di una giornata in un'altra data.
 * Gli id nuovi sono derivati in modo deterministico da [idPrefix]
 * e dalla posizione («<prefisso>-1», «<prefisso>-2», ...), cosi'
 * ripetere la stessa copia e' un replay senza duplicati.
 */
fun copyDay(
    sourceMeals: List<FoodMealRecord>,
    targetDate: String,
    idPrefix: String,
    existingTarget: List<FoodMealRecord>,
): DayCopyResult {
    if (idPrefix.isBlank()) {
        return DayCopyResult(emptyList(), 0, 0, 0, "Prefisso id vuoto: copia giornata rifiutata", "Copia rifiutata: prefisso id vuoto")
    }
    if (!isValidMealDay(targetDate)) {
        return DayCopyResult(emptyList(), 0, 0, 0, "Data di destinazione «$targetDate» non valida: usa una data reale AAAA-MM-GG", "Copia rifiutata: data di destinazione non valida")
    }
    if (sourceMeals.isEmpty()) {
        return DayCopyResult(emptyList(), 0, 0, 0, "Nessun pasto nella giornata di origine: nulla da copiare", "Nulla da copiare: giornata di origine vuota, nessun pasto inventato")
    }
    val copied = mutableListOf<FoodMealRecord>()
    var skippedEmpty = 0
    var alreadyPresent = 0
    sourceMeals.forEachIndexed { index, meal ->
        val result = copyMeal(meal, targetDate, "$idPrefix-${index + 1}", existingTarget + copied)
        when {
            result.meal != null -> copied += result.meal
            result.alreadyPresent -> alreadyPresent++
            meal.items.isEmpty() -> skippedEmpty++
            else -> skippedEmpty++
        }
    }
    val status = when {
        copied.isEmpty() && alreadyPresent > 0 ->
            "Giornata gia' copiata in questa data: $alreadyPresent pasti gia' presenti, nessun duplicato creato"
        copied.isEmpty() ->
            "Nessun pasto copiato: ${skippedEmpty} pasti senza voci saltati"
        else ->
            "${copied.size} pasti copiati in $targetDate" +
                (if (skippedEmpty > 0) " · $skippedEmpty senza voci saltati" else "") +
                (if (alreadyPresent > 0) " · $alreadyPresent gia' presenti, non duplicati" else "")
    }
    return DayCopyResult(copied, copied.size, skippedEmpty, alreadyPresent, null, status)
}

/** Template pasto: nome dichiarato, tipo pasto e voci copiate da un pasto reale. */
data class MealTemplate(
    val name: String,
    val mealType: String,
    val items: List<FoodItemRecord>,
) {
    val totalCaloriesKcal: Double get() = items.sumOf { it.caloriesKcal ?: 0.0 }
}

data class TemplateResult(
    val templates: List<MealTemplate>,
    /** true se un template con lo stesso nome e' stato sostituito. */
    val replaced: Boolean,
    /** Motivo dichiarato del rifiuto, altrimenti null. */
    val reason: String?,
)

private fun cleanTemplateName(name: String): String =
    name.trim().replace("|", " ").replace("\n", " ").replace("\r", " ")

/** Crea un template da un pasto reale e lo salva: stesso nome = sostituzione dichiarata. */
fun saveTemplate(templates: List<MealTemplate>, name: String, fromMeal: FoodMealRecord?): TemplateResult {
    val clean = cleanTemplateName(name)
    if (clean.isEmpty()) {
        return TemplateResult(templates, false, "Nome del template vuoto: salvataggio rifiutato")
    }
    if (fromMeal == null) {
        return TemplateResult(templates, false, "Nessun pasto da cui creare il template: salvataggio rifiutato")
    }
    if (fromMeal.mealType !in MEAL_COPY_TYPES) {
        return TemplateResult(templates, false, "Tipo pasto «${fromMeal.mealType}» non riconosciuto: salvataggio rifiutato")
    }
    if (fromMeal.items.isEmpty()) {
        return TemplateResult(templates, false, "Il pasto non ha voci: un template vuoto non viene salvato")
    }
    val template = MealTemplate(clean, fromMeal.mealType, fromMeal.items.map { it.copy() })
    val existingIndex = templates.indexOfFirst { it.name.equals(clean, ignoreCase = true) }
    return if (existingIndex >= 0) {
        TemplateResult(templates.mapIndexed { i, t -> if (i == existingIndex) template else t }, true, null)
    } else {
        TemplateResult(templates + template, false, null)
    }
}

/** Rimuove un template per nome; nome assente = rifiuto dichiarato. */
fun removeTemplate(templates: List<MealTemplate>, name: String): TemplateResult {
    val clean = cleanTemplateName(name)
    if (templates.none { it.name.equals(clean, ignoreCase = true) }) {
        return TemplateResult(templates, false, "Template «$clean» non presente: nulla da rimuovere")
    }
    return TemplateResult(templates.filterNot { it.name.equals(clean, ignoreCase = true) }, false, null)
}

/** Applica un template: crea un pasto nuovo nella data, col tipo scelto (default: tipo del template). */
fun applyTemplate(
    template: MealTemplate?,
    targetDate: String,
    newId: String,
    existingTarget: List<FoodMealRecord>,
    mealTypeOverride: String? = null,
): MealCopyResult {
    if (template == null) {
        return MealCopyResult(null, false, "Template non presente: nulla da applicare")
    }
    val asMeal = FoodMealRecord(
        backendId = "template",
        mealDate = targetDate,
        mealType = mealTypeOverride ?: template.mealType,
        source = "app",
        externalRequestId = null,
        items = template.items,
    )
    return copyMeal(asMeal, targetDate, newId, existingTarget)
}

/** Etichetta italiana del tipo pasto; tipo sconosciuto dichiarato, mai corretto. */
fun mealTypeLabel(mealType: String): String = when (mealType) {
    "breakfast" -> "Colazione"
    "lunch" -> "Pranzo"
    "dinner" -> "Cena"
    "snack" -> "Spuntino"
    else -> "Tipo «$mealType» non riconosciuto"
}

/**
 * Voce del pasto sorgente composta nella schermata: nome e
 * quantita' vanno dichiarati (quantita' assente o non positiva =
 * rifiuto dichiarato); i valori nutrizionali sono facoltativi e
 * restano null se non dichiarati, mai stimati; un valore non
 * finito o negativo = rifiuto dichiarato.
 * Ritorna (voce, null) oppure (null, motivo).
 */
fun buildSourceItem(
    foodName: String,
    quantity: Double?,
    quantityUnit: String?,
    caloriesKcal: Double?,
    proteinG: Double?,
    carbohydrateG: Double?,
    fatG: Double?,
    fiberG: Double?,
    brand: String?,
): Pair<FoodItemRecord?, String?> {
    val name = foodName.trim()
    if (name.isEmpty()) return null to "Nome della voce vuoto: aggiunta rifiutata"
    if (quantity == null || !quantity.isFinite() || quantity <= 0.0) {
        return null to "Quantita' non dichiarata o non valida per «$name»: aggiunta rifiutata"
    }
    val nutrients = listOf(caloriesKcal, proteinG, carbohydrateG, fatG, fiberG)
    if (nutrients.any { it != null && (!it.isFinite() || it < 0.0) }) {
        return null to "Valore nutrizionale non valido per «$name»: aggiunta rifiutata"
    }
    return FoodItemRecord(
        foodName = name,
        quantity = quantity,
        quantityUnit = quantityUnit?.trim()?.takeIf { it.isNotEmpty() },
        caloriesKcal = caloriesKcal,
        proteinG = proteinG,
        carbohydrateG = carbohydrateG,
        fatG = fatG,
        fiberG = fiberG,
        brand = brand?.trim()?.takeIf { it.isNotEmpty() },
    ) to null
}

/** Pasto sorgente composto nella schermata; null se senza voci o con tipo sconosciuto. */
fun buildSourceMeal(items: List<FoodItemRecord>, mealType: String): FoodMealRecord? {
    if (items.isEmpty() || mealType !in MEAL_COPY_TYPES) return null
    return FoodMealRecord(
        backendId = "sorgente",
        mealDate = "sorgente",
        mealType = mealType,
        source = "app",
        externalRequestId = null,
        items = items,
    )
}

// --- Stato schermata e persistenza (passo 104) ---

data class MealCopyUiState(
    val templates: List<MealTemplate>,
    /** Voci del pasto sorgente composto nella schermata (solo di sessione). */
    val sourceItems: List<FoodItemRecord> = emptyList(),
    val sourceMealType: String = "lunch",
    /** Ultima copia/template applicato preparato in questa sessione; null = ancora nessuno. */
    val lastCopy: FoodMealRecord? = null,
    val savedMessage: String? = null,
) {
    val statusText: String get() = buildMealCopyState(templates).statusText
    val sourceStatusText: String get() = if (sourceItems.isEmpty()) {
        "Nessuna voce nel pasto sorgente: aggiungi le voci dichiarate qui sotto"
    } else {
        "Pasto sorgente: ${sourceItems.size} voci · ${mealTypeLabel(sourceMealType)} · " +
            "${sourceItems.sumOf { it.caloriesKcal ?: 0.0 }.toInt()} kcal dichiarate"
    }
}

/** Stato schermata onesto: template e pasto sorgente dai soli dati dati, vuoti dichiarati. */
fun buildMealCopyUiState(
    templates: List<MealTemplate>,
    sourceItems: List<FoodItemRecord> = emptyList(),
    sourceMealType: String = "lunch",
    lastCopy: FoodMealRecord? = null,
): MealCopyUiState = MealCopyUiState(templates, sourceItems, sourceMealType, lastCopy)

/** Archivio grezzo dei template (in app: SharedPreferences; host: in memoria). */
interface MealTemplateStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Salvataggio: persiste i template, ritorna lo stato col messaggio. */
fun persistMealTemplates(
    store: MealTemplateStore,
    templates: List<MealTemplate>,
    sourceItems: List<FoodItemRecord> = emptyList(),
    sourceMealType: String = "lunch",
    lastCopy: FoodMealRecord? = null,
    message: String = "Template salvati su questo dispositivo",
): MealCopyUiState {
    store.writeRaw(serializeMealTemplates(templates))
    return buildMealCopyUiState(templates, sourceItems, sourceMealType, lastCopy)
        .copy(savedMessage = message)
}

data class MealCopyState(
    val templates: List<MealTemplate>,
    val statusText: String,
)

/** Stato onesto per la schermata: vuoto dichiarato, conteggi dai soli template validi. */
fun buildMealCopyState(templates: List<MealTemplate>): MealCopyState {
    val status = if (templates.isEmpty()) {
        "Nessun template salvato: crea il primo template da un pasto reale del diario"
    } else {
        "${templates.size} template salvati · ${templates.sumOf { it.items.size }} voci totali"
    }
    return MealCopyState(templates, status)
}

// ---- Persistenza tollerante dei template (una riga per voce, intestazione per template) ----

private fun numField(v: Double?): String = v?.toString() ?: ""
private fun parseNum(s: String): Double? = s.trim().takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it.isFinite() }

fun serializeMealTemplates(templates: List<MealTemplate>): String {
    val lines = mutableListOf<String>()
    for (t in templates) {
        lines += "T|${cleanTemplateName(t.name)}|${t.mealType}"
        for (item in t.items) {
            lines += listOf(
                "I",
                cleanTemplateName(item.foodName),
                numField(item.quantity),
                item.quantityUnit?.let { cleanTemplateName(it) } ?: "",
                numField(item.caloriesKcal),
                numField(item.proteinG),
                numField(item.carbohydrateG),
                numField(item.fatG),
                numField(item.fiberG),
                item.brand?.let { cleanTemplateName(it) } ?: "",
            ).joinToString("|")
        }
    }
    return lines.joinToString("\n")
}

fun parseMealTemplates(raw: String?): List<MealTemplate> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = mutableListOf<MealTemplate>()
    var currentName: String? = null
    var currentType: String? = null
    var currentItems = mutableListOf<FoodItemRecord>()
    fun flush() {
        val n = currentName; val t = currentType
        if (n != null && t != null && currentItems.isNotEmpty()) {
            val template = MealTemplate(n, t, currentItems.toList())
            val idx = result.indexOfFirst { it.name.equals(n, ignoreCase = true) }
            if (idx >= 0) result[idx] = template else result += template
        }
        currentItems = mutableListOf()
    }
    for (line in raw.lines()) {
        val parts = line.split("|")
        when (parts.firstOrNull()) {
            "T" -> {
                flush()
                val n = parts.getOrNull(1)?.trim().orEmpty()
                val t = parts.getOrNull(2)?.trim().orEmpty()
                currentName = n.takeIf { it.isNotEmpty() }
                currentType = t.takeIf { it in MEAL_COPY_TYPES }
                if (currentName == null || currentType == null) { currentName = null; currentType = null }
            }
            "I" -> {
                if (currentName == null || currentType == null) continue
                if (parts.size < 10) continue
                val food = parts[1].trim()
                if (food.isEmpty()) continue
                val qty = parseNum(parts[2])
                if (parts[2].isNotBlank() && qty == null) continue
                if (qty != null && qty <= 0.0) continue
                val nums = (4..8).map { parseNum(parts[it]) }
                if ((4..8).any { parts[it].isNotBlank() && parseNum(parts[it]) == null }) continue
                if (nums.any { it != null && it < 0.0 }) continue
                currentItems += FoodItemRecord(
                    foodName = food,
                    quantity = qty,
                    quantityUnit = parts[3].trim().takeIf { it.isNotEmpty() },
                    caloriesKcal = nums[0],
                    proteinG = nums[1],
                    carbohydrateG = nums[2],
                    fatG = nums[3],
                    fiberG = nums[4],
                    brand = parts[9].trim().takeIf { it.isNotEmpty() },
                )
            }
        }
    }
    flush()
    return result
}
