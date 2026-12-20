package it.evoluzione.evo4.ui.ocr

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel OCR schede: candidati e righe non riconosciute persistiti
 * in locale (OcrStore/OcrLinesStore, in app SharedPreferences).
 *
 * ONESTA': questa schermata NON esegue OCR — il riconoscitore
 * on-device reale non e' ancora collegato; interpreta le righe di
 * testo che l'utente incolla o scrive, e ogni azione passa dalla
 * logica pura con revisione obbligatoria: rifiuto dichiarato =
 * nessun salvataggio e motivo mostrato. Nulla viene importato nelle
 * schede in questo passo.
 */
class OcrViewModel(
    private val store: OcrStore,
    private val linesStore: OcrLinesStore,
) : ViewModel() {

    private val _state = MutableStateFlow<OcrUiState?>(null)
    val state: StateFlow<OcrUiState?> = _state

    private var candidates: List<OcrCandidate> = emptyList()
    private var unrecognizedLines: List<String> = emptyList()

    private fun current(message: String? = null): OcrUiState {
        val s = buildOcrUiState(candidates, unrecognizedLines)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        candidates = parseOcrCandidates(store.readRaw())
        unrecognizedLines = parseOcrUnrecognized(linesStore.readLinesRaw())
        _state.value = current()
    }

    /** Interpreta righe nuove: sostituisce la revisione precedente e la salva in locale. */
    fun interpret(lines: List<String>) {
        val result = parseOcrLines(lines)
        candidates = result.candidates
        unrecognizedLines = result.unrecognizedLines
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            result.note)
    }

    /** Conferma un candidato: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun confirm(position: Int) {
        val result = confirmOcrCandidate(candidates, position)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidates = result.candidates
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            "Esercizio confermato in revisione e salvato su questo dispositivo")
    }

    /** Corregge un candidato con valori dichiarati: rifiuto dichiarato = nessun salvataggio. */
    fun correct(position: Int, name: String, sets: Int?, reps: Int?, weightKg: Double?) {
        val result = correctOcrCandidate(candidates, position, name, sets, reps, weightKg)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidates = result.candidates
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            "Esercizio corretto in revisione e salvato su questo dispositivo")
    }

    /** Scarta un candidato: resta conteggiato nella revisione, mai importato. */
    fun discard(position: Int) {
        val result = discardOcrCandidate(candidates, position)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        candidates = result.candidates
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            "Esercizio scartato in revisione: resta conteggiato, non verra' importato")
    }
}
