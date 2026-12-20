package it.evoluzione.evo4.ui.copiapasti

import androidx.lifecycle.ViewModel
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Copia pasti e template: i template sono persistiti in
 * locale (MealTemplateStore, in app SharedPreferences); il pasto
 * sorgente e le copie preparate sono solo di sessione.
 *
 * ONESTA': la lettura dei pasti reali dal diario Room e la
 * scrittura della copia nel diario NON sono ancora collegate —
 * qui il pasto sorgente si compone con voci dichiarate dall'utente
 * e la copia viene preparata e mostrata dalla logica pura, senza
 * fingere un salvataggio nel diario. Ogni azione passa dalla
 * logica pura: rifiuto dichiarato = nessun salvataggio e motivo
 * mostrato.
 */
class MealCopyViewModel(
    private val store: MealTemplateStore,
) : ViewModel() {

    private val _state = MutableStateFlow<MealCopyUiState?>(null)
    val state: StateFlow<MealCopyUiState?> = _state

    private var templates: List<MealTemplate> = emptyList()
    private var sourceItems: List<FoodItemRecord> = emptyList()
    private var sourceMealType: String = "lunch"
    private var lastCopy: FoodMealRecord? = null

    private fun current(message: String? = null): MealCopyUiState {
        val s = buildMealCopyUiState(templates, sourceItems, sourceMealType, lastCopy)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        templates = parseMealTemplates(store.readRaw())
        sourceItems = emptyList()
        sourceMealType = "lunch"
        lastCopy = null
        _state.value = current()
    }

    /** Aggiunge una voce dichiarata al pasto sorgente: rifiuto dichiarato = nessuna aggiunta. */
    fun addSourceItem(
        foodName: String,
        quantity: Double?,
        quantityUnit: String?,
        caloriesKcal: Double?,
        proteinG: Double?,
        carbohydrateG: Double?,
        fatG: Double?,
        fiberG: Double?,
        brand: String?,
    ) {
        val (item, reason) = buildSourceItem(
            foodName, quantity, quantityUnit, caloriesKcal, proteinG,
            carbohydrateG, fatG, fiberG, brand)
        if (item == null) {
            _state.value = current(reason)
            return
        }
        sourceItems = sourceItems + item
        _state.value = current("Voce «${item.foodName}» aggiunta al pasto sorgente")
    }

    /** Rimuove una voce del pasto sorgente per posizione; posizione assente = rifiuto dichiarato. */
    fun removeSourceItem(index: Int) {
        if (index !in sourceItems.indices) {
            _state.value = current("Voce non presente: nulla da rimuovere")
            return
        }
        sourceItems = sourceItems.filterIndexed { i, _ -> i != index }
        _state.value = current("Voce rimossa dal pasto sorgente")
    }

    /** Cambia il tipo del pasto sorgente: solo i 4 tipi chiusi del Diario. */
    fun setSourceMealType(mealType: String) {
        if (mealType !in MEAL_COPY_TYPES) {
            _state.value = current("Tipo pasto «$mealType» non riconosciuto: tipo non cambiato")
            return
        }
        sourceMealType = mealType
        _state.value = current()
    }

    /**
     * Prepara la copia esatta del pasto sorgente nella data di
     * destinazione (id nuovo con istante reale). La copia viene
     * mostrata; la scrittura nel diario reale non e' ancora
     * collegata e viene dichiarata, mai finta.
     */
    fun copySource(targetDate: String) {
        val result = copyMeal(
            buildSourceMeal(sourceItems, sourceMealType), targetDate,
            "copia-${System.currentTimeMillis()}", emptyList())
        if (result.meal == null) {
            _state.value = current(result.reason ?: "Copia rifiutata")
            return
        }
        lastCopy = result.meal
        _state.value = current(
            "Copia preparata per il ${result.meal.mealDate}: ${result.meal.items.size} voci, " +
                "valori identici all'originale. La scrittura nel diario reale non e' ancora collegata")
    }

    /** Salva il pasto sorgente come template: stesso nome = sostituzione dichiarata e persistita. */
    fun saveTemplateFromSource(name: String) {
        val result = saveTemplate(templates, name, buildSourceMeal(sourceItems, sourceMealType))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        templates = result.templates
        _state.value = persistMealTemplates(store, templates, sourceItems, sourceMealType, lastCopy,
            if (result.replaced) "Template «${name.trim()}» sostituito e salvato su questo dispositivo"
            else "Template «${name.trim()}» salvato su questo dispositivo")
    }

    /**
     * Applica un template nella data scelta: prepara il pasto con
     * le voci del template (tipo del template o tipo sorgente se
     * richiesto) e lo mostra; scrittura nel diario non collegata.
     */
    fun applyTemplate(name: String, targetDate: String, useSourceType: Boolean) {
        val template = templates.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
        val result = applyTemplate(
            template, targetDate, "tpl-${System.currentTimeMillis()}", emptyList(),
            mealTypeOverride = if (useSourceType) sourceMealType else null)
        if (result.meal == null) {
            _state.value = current(result.reason ?: "Applicazione rifiutata")
            return
        }
        lastCopy = result.meal
        _state.value = current(
            "Template «${name.trim()}» applicato: pasto preparato per il ${result.meal.mealDate} " +
                "(${mealTypeLabel(result.meal.mealType)}). La scrittura nel diario reale non e' ancora collegata")
    }

    /** Rimuove un template per nome: rifiuto dichiarato = nessun salvataggio. */
    fun removeTemplate(name: String) {
        val result = removeTemplate(templates, name)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        templates = result.templates
        _state.value = persistMealTemplates(store, templates, sourceItems, sourceMealType, lastCopy,
            "Template «${name.trim()}» rimosso")
    }
}
