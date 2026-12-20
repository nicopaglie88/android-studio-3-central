package it.evoluzione.evo4.ui.statosync

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Stato sync unico (checklist P1-45): gli eventi sync e
 * l'istante di riferimento sono DICHIARATI in questa schermata e
 * persistiti in locale (SyncStatusStore, in app SharedPreferences).
 * Il motore di sync reale NON e' collegato: questa vista aggrega
 * solo gli eventi dichiarati. Rifiuto = nessun salvataggio e
 * motivo mostrato.
 */
class SyncStatusViewModel(
    private val store: SyncStatusStore,
) : ViewModel() {

    private val _state = MutableStateFlow<SyncStatusUiState?>(null)
    val state: StateFlow<SyncStatusUiState?> = _state

    private var events: List<DeclaredSyncEvent> = emptyList()
    private var referenceNowMillis: Long = 0L

    private fun current(message: String? = null): SyncStatusUiState {
        val s = buildSyncStatusUiState(events, referenceNowMillis)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistSyncStatusData(store, events, referenceNowMillis, message)
    }

    fun load() {
        events = parseSyncEvents(store.readEventsRaw())
        referenceNowMillis = parseReferenceNowMillis(store.readReferenceRaw())
        _state.value = current()
    }

    fun addEvent(
        sourceId: String,
        outcome: SyncOutcome,
        atText: String,
        errorCodeText: String,
        errorMessageText: String,
        recordsText: String,
    ) {
        val at = atText.trim().toLongOrNull()
        if (at == null) { _state.value = current("Istante «$atText» non numerico: rifiutato, mai corretto"); return }
        val records: Int? = if (recordsText.isBlank()) null else recordsText.trim().toIntOrNull()
        if (recordsText.isNotBlank() && records == null) { _state.value = current("Conteggio record «$recordsText» non numerico: rifiutato, mai corretto"); return }
        val r = addDeclaredSyncEvent(events, DeclaredSyncEvent(sourceId, outcome, at, errorCodeText, errorMessageText, records))
        if (r.reason != null) { _state.value = current(r.reason); return }
        events = r.declared
        persist("Evento sync dichiarato: ${sourceId.trim()} $outcome a $at (solo aggregazione dichiarata, motore di sync reale non collegato)")
    }

    fun removeEvent(sourceId: String, outcome: SyncOutcome, atMillis: Long) {
        val r = removeDeclaredSyncEvent(events, sourceId, outcome, atMillis)
        if (r.reason != null) { _state.value = current(r.reason); return }
        events = r.declared
        persist("Evento sync «${sourceId.trim()}» $outcome a $atMillis rimosso dai dichiarati")
    }

    fun setReference(atText: String) {
        val at = atText.trim().toLongOrNull()
        if (at == null || at <= 0L) { _state.value = current("Istante di riferimento «$atText» non valido: rifiutato, mai corretto ne' presunto dall'orologio"); return }
        referenceNowMillis = at
        persist("Istante di riferimento dichiarato: $at")
    }

    fun clearReference() {
        if (referenceNowMillis <= 0L) { _state.value = current("Nessun istante di riferimento dichiarato: rimozione rifiutata"); return }
        referenceNowMillis = 0L
        persist("Istante di riferimento rimosso: di nuovo NON dichiarato, mai presunto dall'orologio")
    }
}
