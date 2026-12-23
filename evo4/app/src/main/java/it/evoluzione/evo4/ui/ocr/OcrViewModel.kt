package it.evoluzione.evo4.ui.ocr

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel OCR schede: candidati e righe non riconosciute persistiti
 * in locale (OcrStore/OcrLinesStore, in app SharedPreferences).
 *
 * ONESTA': dal passo 342 il motore OCR on-device e' collegato
 * (ML Kit, via MainActivity/OcrScreen: foto -> blocchi -> righe ->
 * interpretFromEngine) e l'importazione nelle schede e' collegata
 * (importPlan -> EvoRepository.savePlan). Restano possibili le righe
 * incollate o scritte a mano. Ogni azione passa dalla logica pura
 * con revisione obbligatoria: rifiuto dichiarato = nessun
 * salvataggio e motivo mostrato. Il riconoscimento reale si prova
 * solo sul dispositivo, non su host.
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

    /** Esito del motore OCR on-device: blocchi -> righe -> stessa interpretazione delle righe incollate. */
    fun interpretFromEngine(blocks: List<String>?, error: String?) {
        val lines = blocks?.let { ocrLinesFromEngineBlocks(it) }
        if (error != null || lines.isNullOrEmpty()) {
            _state.value = current(ocrEngineOutcomeText(lines, error))
            return
        }
        val result = parseOcrLines(lines)
        candidates = result.candidates
        unrecognizedLines = result.unrecognizedLines
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            ocrEngineOutcomeText(lines, null))
    }

    /** Importa gli esercizi revisionati in una scheda vera: rifiuto dichiarato = nessuna scheda. */
    fun importPlan(planName: String, dayLabel: String,
                   existingPlans: List<it.evoluzione.evo4.data.model.WorkoutPlanRecord> = emptyList(),
                   save: (it.evoluzione.evo4.data.model.WorkoutPlanRecord) -> Unit) {
        val result = buildPlanFromOcrImport(
            candidates, java.util.UUID.randomUUID().toString(), planName, dayLabel,
            java.time.Instant.now().toString(), existingPlans)
        if (result.plan == null) {
            _state.value = current(result.reason ?: "Importazione rifiutata: nessuna scheda creata")
            return
        }
        save(result.plan)
        // Passo 400: import riuscito = revisione CONSUMATA e persistita
        // chiusa, cosi' la stessa lettura non puo' essere re-importata
        // (neppure riavviando l'app) creando una scheda doppia.
        val consumed = consumeOcrReviewAfterImport(result.plan)
        candidates = consumed.candidates
        unrecognizedLines = consumed.unrecognizedLines
        _state.value = persistOcrReview(store, linesStore, candidates, unrecognizedLines,
            consumed.text)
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
