package it.evoluzione.evo4.ui.diagnostica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel Diagnostica: fatti tecnici forniti dal chiamante (in app da
 * MainActivity: versione/build installati, Android/API, conteggi locali
 * reali da EvoRepository), preferenza opt-in persistita in locale
 * (DiagnosticaStore, in app SharedPreferences). Gli eventi restano in
 * memoria di sessione: non vengono persistiti ne' inviati.
 *
 * ONESTA': la raccolta automatica degli errori di sistema e la copia
 * negli appunti Android NON sono ancora collegate — la schermata lo
 * dichiara e la copia qui non copia nulla, dichiara solo il non-eseguito.
 * Nessun invio esiste in questa sezione: l'unico canale futuro e' la
 * copia manuale dell'anteprima da parte dell'utente.
 */
class DiagnosticaViewModel(
    private val store: DiagnosticaStore,
    private val factsProvider: suspend () -> DiagnosticFacts,
    /**
     * Lotto 620 (E4-ter): lettura del record OCR dell'ultima foto
     * alimenti (prefs «evo4_diagnostica», chiave «last_ocr», scritto
     * dal lotto 617). Default null = nessun canale collegato, la
     * sezione dichiara «nessuna foto registrata».
     */
    private val ocrRecordProvider: () -> String? = { null },
    /** Lotto 767 (E49-b): record dell'ultimo esito Gemini (chiave «last_gemini», solo metadati). */
    private val geminiRecordProvider: () -> String? = { null },
) : ViewModel() {

    private val _state = MutableStateFlow<DiagnosticaUiState?>(null)
    val state: StateFlow<DiagnosticaUiState?> = _state

    private var facts: DiagnosticFacts? = null
    private var events: List<CrashEvent> = emptyList()
    private var lastOcrRaw: String? = null

    fun load() {
        viewModelScope.launch {
            val f = factsProvider()
            facts = f
            lastOcrRaw = ocrRecordProvider()
            _state.value = buildDiagnosticaState(f, parseCrashPrefs(store.readRaw()), events, lastOcrRaw, geminiRecordProvider())
        }
    }

    private fun currentPrefs(): CrashPrefs =
        _state.value?.prefs ?: parseCrashPrefs(store.readRaw())

    private fun currentFacts(): DiagnosticFacts =
        facts ?: DiagnosticFacts("", 0L, "", 0)

    /** Attiva/disattiva le segnalazioni opt-in: persiste solo il flag. */
    fun setCrashEnabled(enabled: Boolean) {
        _state.value = saveCrashPrefs(
            store, CrashPrefs(enabled), currentFacts(), events,
            if (enabled) "Segnalazioni attivate su questo dispositivo: gli eventi restano locali, nessun invio automatico"
            else "Segnalazioni disattivate: nessun evento viene registrato",
            records = DiagnosticRecords(ocrRecord = lastOcrRaw, geminiRecord = geminiRecordProvider()),
        )
    }

    /** Svuota il registro eventi di sessione: solo locale, nessun invio. */
    fun clearEvents() {
        events = clearCrashEvents()
        _state.value = buildDiagnosticaState(currentFacts(), currentPrefs(), events, lastOcrRaw)
            .copy(savedMessage = "Registro eventi svuotato su questo dispositivo: nessun invio e' avvenuto")
    }

    /**
     * Copia controllata: la copia negli appunti Android non e' ancora
     * collegata, quindi qui NON viene copiato nulla e l'esito lo dichiara.
     * Il testo copiabile resta esattamente l'anteprima mostrata.
     */
    fun copyPreview() {
        val st = _state.value ?: return
        _state.value = st.copy(
            savedMessage = "Copia negli appunti non ancora collegata: nessun testo e' stato copiato. " +
                "Il testo copiabile e' esattamente l'anteprima mostrata (${st.preview.size} righe)"
        )
    }

    /**
     * Export OCR per il banco prove (lotto 654): stessa onesta' di
     * [copyPreview] — la copia negli appunti non e' collegata, non viene
     * copiato nulla e l'esito lo dichiara; il testo di export e' quello
     * in `ocrExportText` (formato del record, ri-parsabile senza perdite).
     */
    fun copyOcrExport() {
        val st = _state.value ?: return
        val diag = parseOcrDiagnostic(lastOcrRaw)
        _state.value = st.copy(
            savedMessage = if (diag == null) {
                "Export OCR: nessuna foto registrata su questo dispositivo, nulla da esportare"
            } else {
                "Copia negli appunti non ancora collegata: nessun testo e' stato copiato. " +
                    "L'export OCR pronto contiene la classificazione ${diag.kind} e ${diag.blocks.size} blocchi nel formato del banco prove"
            }
        )
    }
}
