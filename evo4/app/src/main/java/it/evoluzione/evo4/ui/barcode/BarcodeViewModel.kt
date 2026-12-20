package it.evoluzione.evo4.ui.barcode

import androidx.lifecycle.ViewModel
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Barcode: catalogo locale e storico scansioni persistiti
 * in locale (BarcodeStore/BarcodeScansStore, in app
 * SharedPreferences).
 *
 * ONESTA': questa schermata NON usa la camera — lo scanner reale
 * non e' ancora collegato; il codice si digita o incolla (come lo
 * leggerebbe lo scanner) e il lookup avviene SOLO nel catalogo
 * locale: nessuna ricerca in rete e nessun valore inventato. Ogni
 * azione passa dalla logica pura: rifiuto dichiarato = nessun
 * salvataggio e motivo mostrato.
 */
class BarcodeViewModel(
    private val store: BarcodeStore,
    private val scansStore: BarcodeScansStore,
) : ViewModel() {

    private val _state = MutableStateFlow<BarcodeUiState?>(null)
    val state: StateFlow<BarcodeUiState?> = _state

    private var catalog: List<BarcodeFood> = emptyList()
    private var scans: List<BarcodeScan> = emptyList()
    private var lastLookup: BarcodeLookup? = null

    private fun current(message: String? = null): BarcodeUiState {
        val s = buildBarcodeUiState(catalog, scans, lastLookup)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        catalog = parseBarcodeCatalog(store.readCatalogRaw())
        scans = parseBarcodeScans(scansStore.readScansRaw())
        lastLookup = null
        _state.value = current()
    }

    /**
     * Cerca il codice SOLO nel catalogo locale e registra la
     * scansione nello storico (istante reale di dispositivo);
     * codice non valido = motivo dichiarato, nessuna scansione.
     */
    fun lookup(rawInput: String) {
        val result = lookupBarcode(rawInput, catalog)
        lastLookup = result
        if (result.outcome == BarcodeLookupOutcome.CODICE_NON_VALIDO) {
            _state.value = current(result.statusText)
            return
        }
        val (nextScans, reason) = recordBarcodeScan(
            scans, rawInput, result.outcome == BarcodeLookupOutcome.TROVATO,
            System.currentTimeMillis())
        if (reason != null) {
            _state.value = current(reason)
            return
        }
        scans = nextScans
        _state.value = persistBarcodeData(store, scansStore, catalog, scans, lastLookup,
            result.statusText)
    }

    /** Associa un alimento dichiarato al codice: rifiuto dichiarato = nessun salvataggio. */
    fun associate(rawInput: String, name: String, nutrients: LabelNutrients) {
        val result = associateBarcodeFood(catalog, rawInput, name, nutrients)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        catalog = result.catalog
        lastLookup = lookupBarcode(rawInput, catalog)
        _state.value = persistBarcodeData(store, scansStore, catalog, scans, lastLookup,
            "Alimento associato al codice e salvato nel catalogo locale")
    }

    /** Rimuove l'associazione di un codice: rifiuto dichiarato = nessun salvataggio. */
    fun remove(rawInput: String) {
        val result = removeBarcodeFood(catalog, rawInput)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        catalog = result.catalog
        _state.value = persistBarcodeData(store, scansStore, catalog, scans, lastLookup,
            "Associazione rimossa dal catalogo locale")
    }
}
