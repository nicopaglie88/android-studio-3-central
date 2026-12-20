package it.evoluzione.evo4.ui.backup

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Schema JSON (P1-25, passo 144): il documento da
 * validare e' SOLO DICHIARATO in schermata Backup / Export e
 * persistito in locale (JsonSchemaStore, in app SharedPreferences).
 *
 * ONESTA': questa schermata mostra lo schema dichiarato v1 e la
 * validazione STRUTTURALE del documento dichiarato; l'integrita'
 * crittografica del checksum resta della verifica backup
 * (verifyExport), mai presunta qui. Ogni azione passa dalla
 * logica pura: rifiuto dichiarato = nessun salvataggio e motivo
 * mostrato.
 */
class JsonSchemaViewModel(
    private val store: JsonSchemaStore,
) : ViewModel() {

    private val _state = MutableStateFlow<JsonSchemaUiState?>(null)
    val state: StateFlow<JsonSchemaUiState?> = _state

    private var declaredDocument: String = ""

    private fun current(message: String? = null): JsonSchemaUiState {
        val s = buildJsonSchemaUiState(declaredDocument)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistJsonSchemaData(store, declaredDocument, message)
    }

    fun load() {
        declaredDocument = parseJsonSchemaDeclaredDocument(store.readRaw())
        _state.value = current()
    }

    /**
     * Dichiara il documento da validare, conservato esatto e mai
     * corretto: testo vuoto = rifiuto dichiarato, nessun
     * salvataggio. Un documento non conforme viene salvato e la
     * validazione ne dichiara gli errori.
     */
    fun setDocument(text: String) {
        val result = setJsonSchemaDeclaredDocument(declaredDocument, text)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredDocument = result.document
        val validation = buildJsonSchemaUiState(declaredDocument).validation
        persist(
            if (validation?.valid == true) {
                "Documento dichiarato salvato: conforme allo schema dichiarato (validazione strutturale; integrita' del checksum resta alla verifica backup)"
            } else {
                "Documento dichiarato salvato: NON conforme allo schema dichiarato — ${validation?.errors?.size ?: 0} errori dichiarati sotto, mai nascosti o corretti"
            }
        )
    }

    /** Rimuove il documento dichiarato: nessuno presente = rifiuto dichiarato. */
    fun clearDocument() {
        val result = clearJsonSchemaDeclaredDocument(declaredDocument)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        declaredDocument = result.document
        persist("Documento dichiarato rimosso: nessuna validazione strutturale eseguita")
    }
}
