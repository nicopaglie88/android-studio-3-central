package it.evoluzione.evo4.ui.backup

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Export Excel multischeda (P1-24, passo 140): i fogli
 * sono SOLO DICHIARATI in schermata Backup / Export e persistiti
 * in locale (ExcelExportStore, in app SharedPreferences).
 *
 * ONESTA': il writer XLSX reale NON e' collegato — nessun file
 * .xlsx viene generato o condiviso qui; la schermata mostra solo
 * il piano dei fogli dichiarati e l'anteprima TSV per foglio.
 * Ogni azione passa dalla logica pura: rifiuto dichiarato =
 * nessun salvataggio e motivo mostrato.
 */
class ExcelExportViewModel(
    private val store: ExcelExportStore,
) : ViewModel() {

    private val _state = MutableStateFlow<ExcelExportUiState?>(null)
    val state: StateFlow<ExcelExportUiState?> = _state

    private var declaredSheets: List<ExcelSheetInput> = emptyList()

    private fun current(message: String? = null): ExcelExportUiState {
        val s = buildExcelExportUiState(declaredSheets)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistExcelExportData(store, declaredSheets, message)
    }

    fun load() {
        declaredSheets = parseExcelSheets(store.readRaw() ?: "")
        _state.value = current()
    }

    /**
     * Dichiara un foglio: intestazioni separate da «;», righe una
     * per riga con celle separate da «;» (riga vuota nel testo =
     * nessuna riga dichiarata per quella posizione, mai riempita).
     * Dati non validi secondo le regole Excel dichiarate = rifiuto
     * dichiarato, nessun salvataggio.
     */
    fun addSheet(name: String, headersText: String, rowsText: String) {
        val headers = headersText.split(";").map { it.trim() }
        val rows = rowsText.lines().map { it.trim() }.filter { it.isNotEmpty() }
            .map { line -> line.split(";").map { it.trim() } }
        val result = addExcelSheet(declaredSheets, name, headers, rows)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredSheets = result.sheets
        persist("Foglio «${name.trim()}» dichiarato: ${rows.size} righe dichiarate — resta un piano dichiarato, nessun file .xlsx generato (writer non collegato)")
    }

    /** Rimuove un foglio dichiarato per nome: assente = rifiuto dichiarato. */
    fun removeSheet(name: String) {
        val result = removeExcelSheet(declaredSheets, name)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredSheets = result.sheets
        persist("Foglio «$name» rimosso dai fogli dichiarati")
    }
}
