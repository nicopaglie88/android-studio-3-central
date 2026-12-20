package it.evoluzione.evo4.ui.screenshotqa

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Prove screenshot JVM (checklist P1-47): lo strumento e i
 * risultati delle prove sono DICHIARATI in questa schermata e
 * persistiti in locale (ScreenshotQaStore, in app SharedPreferences).
 * Il runner screenshot JVM reale (Paparazzi/Roborazzi) NON e'
 * collegato: questa vista aggrega solo risultati dichiarati, mai
 * screenshot eseguiti. Rifiuto = nessun salvataggio e motivo mostrato.
 */
class ScreenshotQaViewModel(
    private val store: ScreenshotQaStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ScreenshotQaUiState?>(null)
    val state: StateFlow<ScreenshotQaUiState?> = _state

    private var declaredTool: String? = null
    private var declaredResults: List<DeclaredScreenshotResult> = emptyList()

    private fun current(message: String? = null): ScreenshotQaUiState {
        val s = buildScreenshotQaUiState(declaredTool, declaredResults)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistScreenshotQaData(store, declaredTool, declaredResults, message)
    }

    fun load() {
        declaredTool = parseDeclaredScreenshotTool(store.readToolRaw())
        declaredResults = parseScreenshotResults(store.readResultsRaw())
        _state.value = current()
    }

    fun setTool(tool: String?) {
        val r = setDeclaredScreenshotTool(declaredTool, tool)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredTool = r.tool
        persist("Strumento screenshot dichiarato: ${declaredTool ?: "NON dichiarato, mai presunto"}")
    }

    fun clearTool() {
        declaredTool = null
        persist("Strumento screenshot rimosso: di nuovo NON dichiarato, mai presunto")
    }

    fun addResult(caseId: String, fontId: String, themeId: String, outcome: ScreenshotOutcome) {
        val r = addDeclaredScreenshotResult(declaredResults, DeclaredScreenshotResult(caseId, fontId, themeId, outcome))
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Risultato screenshot dichiarato: $caseId/$fontId/$themeId ${outcome.name}")
    }

    fun removeResult(caseId: String, fontId: String, themeId: String) {
        val r = removeDeclaredScreenshotResult(declaredResults, caseId, fontId, themeId)
        if (r.reason != null) { _state.value = current(r.reason); return }
        declaredResults = r.results
        persist("Risultato screenshot $caseId/$fontId/$themeId rimosso dai dichiarati")
    }
}
