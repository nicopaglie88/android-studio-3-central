package it.evoluzione.evo4.ui.ocrlabel

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel OCR etichette: candidato e righe non riconosciute
 * persistiti in locale (OcrLabelStore/OcrLabelLinesStore, in app
 * SharedPreferences).
 *
 * ONESTA': questa schermata NON esegue OCR — il riconoscitore
 * on-device reale non e' ancora collegato; interpreta le righe di
 * testo che l'utente incolla o scrive, e ogni azione passa dalla
 * logica pura con revisione obbligatoria: rifiuto dichiarato =
 * nessun salvataggio e motivo mostrato. Nulla viene importato nel
 * diario in questo passo.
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
