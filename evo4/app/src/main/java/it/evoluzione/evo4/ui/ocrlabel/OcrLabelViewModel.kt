package it.evoluzione.evo4.ui.ocrlabel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel OCR etichette: candidato e righe non riconosciute
 * persistiti in locale (OcrLabelStore/OcrLabelLinesStore, in app
 * SharedPreferences).
 *
 * ONESTA': dal passo 342 l'importazione nel diario e' collegata
 * (importMeal -> EvoRepository.saveMeal) e il motore OCR on-device
 * (ML Kit) e' collegato nella schermata schede; qui restano le righe
 * incollate o scritte. Ogni azione passa dalla logica pura con
 * revisione obbligatoria: rifiuto dichiarato = nessun salvataggio e
 * motivo mostrato.
 */
class OcrLabelViewModel(
    private val store: OcrLabelStore,
    private val linesStore: OcrLabelLinesStore,
) : ViewModel() {

    private val _state = MutableStateFlow<OcrLabelUiState?>(null)
    val state: StateFlow<OcrLabelUiState?> = _state

    private var candidate: LabelCandidate? = null
    private var unrecognizedLines: List<String> = emptyList()

    private fun current(message: String? = null): OcrLabelUiState {
        val s = buildOcrLabelUiState(candidate, unrecognizedLines)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        candidate = parseLabelCandidate(store.readRaw())
        unrecognizedLines = parseLabelUnrecognized(linesStore.readLinesRaw())
        _state.value = current()
    }

    /** Importa l'alimento revisionato in un pasto vero del diario: rifiuto dichiarato = nessun pasto. */
    fun importMeal(
        mealDate: String,
        mealType: String,
        declaredGrams: Double? = null,
        existingMeals: List<it.evoluzione.evo4.data.model.FoodMealRecord> = emptyList(),
        onCatalogEntry: ((it.evoluzione.evo4.data.model.FoodItemRecord) -> Unit)? = null,
        save: (it.evoluzione.evo4.data.model.FoodMealRecord) -> Unit,
    ) {
        val result = buildMealFromOcrLabel(
            candidate, java.util.UUID.randomUUID().toString(), mealDate, mealType, declaredGrams, existingMeals)
        if (result.meal == null) {
            _state.value = current(result.reason ?: "Importazione rifiutata: nessun pasto creato")
            return
        }
        save(result.meal)
        // Passo 363: l'alimento revisionato entra anche nel database
        // alimenti della chat (solo se ha la kcal scritta, dichiarato).
        // Va letto PRIMA del consumo della revisione (passo 401).
        if (onCatalogEntry != null) labelFoodCatalogEntry(candidate)?.let(onCatalogEntry)
        // Passo 401: import riuscito = revisione CONSUMATA e persistita
        // chiusa, cosi' la stessa lettura non puo' essere re-importata
        // (neppure riavviando l'app) creando un pasto doppio.
        val consumed = consumeOcrLabelReviewAfterImport(result.meal)
        candidate = consumed.candidate
        unrecognizedLines = consumed.unrecognizedLines
        _state.value = persistLabelReview(store, linesStore, candidate, unrecognizedLines,
            consumed.text)
    }

    /** Interpreta righe nuove: sostituisce la revisione precedente e la salva in locale. */
    fun interpret(lines: List<String>) {
        val result = parseLabelLines(lines)
        candidate = result.candidate
        unrecognizedLines = result.unrecognizedLines
        _state.value = persistLabelReview(store, linesStore, candidate, unrecognizedLines,
            result.note)
    }

    /** Conferma il candidato: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun confirm() {
        val result = confirmLabelCandidate(candidate)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidate = result.candidate
        _state.value = persistLabelReview(store, linesStore, candidate, unrecognizedLines,
            "Etichetta confermata in revisione e salvata su questo dispositivo")
    }

    /** Corregge il candidato con nome e valori dichiarati: rifiuto dichiarato = nessun salvataggio. */
    fun correct(name: String, nutrients: LabelNutrients) {
        val result = correctLabelCandidate(candidate, name, nutrients)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidate = result.candidate
        _state.value = persistLabelReview(store, linesStore, candidate, unrecognizedLines,
            "Etichetta corretta in revisione e salvata su questo dispositivo")
    }

    /** Scarta il candidato: resta dichiarato nella revisione, mai importato. */
    fun discard() {
        val result = discardLabelCandidate(candidate)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidate = result.candidate
        _state.value = persistLabelReview(store, linesStore, candidate, unrecognizedLines,
            "Etichetta scartata in revisione: non verra' importata")
    }
}
