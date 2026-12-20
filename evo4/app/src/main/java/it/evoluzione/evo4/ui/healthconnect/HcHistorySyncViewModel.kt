package it.evoluzione.evo4.ui.healthconnect

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Storico e sync Health Connect: permessi dichiarati,
 * lotto dichiarato, storico importato, ultimo sync e data finale
 * sono persistiti in locale (HcHistorySyncStore, in app
 * SharedPreferences).
 *
 * ONESTA': tutto cio' che questa schermata mostra e' DICHIARATO
 * in questa schermata — la lettura reale da Health Connect e
 * l'arruolamento reale del worker WorkManager non sono ancora
 * collegati, quindi nessun valore viene letto dal sistema e il
 * piano in background non viene mai presunto attivo. Ogni azione
 * passa dalla logica pura: rifiuto dichiarato = nessun
 * salvataggio e motivo mostrato.
 */
class HcHistorySyncViewModel(
    private val store: HcHistorySyncStore,
) : ViewModel() {

    private val _state = MutableStateFlow<HcHistorySyncUiState?>(null)
    val state: StateFlow<HcHistorySyncUiState?> = _state

    private var grantedPermissions: Set<String> = emptySet()
    private var pendingRecords: List<HcSample> = emptyList()
    private var historyRecords: List<HcSample> = emptyList()
    private var endDate: String? = null
    private var lastSync: HcLastSync? = null

    private fun current(message: String? = null): HcHistorySyncUiState {
        val s = buildHcHistorySyncUiState(grantedPermissions, pendingRecords, historyRecords, endDate, lastSync)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistHcHistorySyncData(store, grantedPermissions, pendingRecords, historyRecords, endDate, lastSync, message)
    }

    fun load() {
        grantedPermissions = parseHcGrantedPermissions(store.readPermissionsRaw())
        pendingRecords = parseHcSamples(store.readPendingRaw())
        historyRecords = parseHcSamples(store.readHistoryRaw())
        endDate = parseHcSyncEndDate(store.readEndDateRaw())
        lastSync = parseHcLastSync(store.readLastSyncRaw())
        _state.value = current()
    }

    /** Imposta la concessione DICHIARATA di un tipo (tutti i suoi permessi insieme, mai una parte). */
    fun setKindGranted(kind: HcDataKind, granted: Boolean) {
        grantedPermissions = setHcKindGranted(grantedPermissions, kind, granted)
        persist(
            if (granted) "Tipo «${kind.label}» segnato come autorizzato dichiarato su questo dispositivo (verifica di sistema non ancora collegata)"
            else "Tipo «${kind.label}» segnato come non autorizzato dichiarato: i suoi record non vengono importati dal sync")
    }

    /** Imposta la data finale dichiarata della finestra di 7 giorni: data non reale = rifiuto, nessun salvataggio. */
    fun setEndDate(text: String) {
        val parsed = parseHcSyncEndDate(text)
        if (parsed == null) {
            _state.value = current("Data finale «$text» non valida (serve AAAA-MM-GG, data di calendario reale): rifiutata, mai corretta")
            return
        }
        endDate = parsed
        persist("Data finale della finestra dichiarata: $parsed (finestra di $HC_SYNC_WINDOW_DAYS giorni fino a questa data inclusa)")
    }

    /** Aggiunge un record al lotto dichiarato (tipo, data AAAA-MM-GG, valore con virgola o punto): rifiuto dichiarato = nessun salvataggio. */
    fun addPending(kind: HcDataKind, dateText: String, valueText: String) {
        val v = valueText.trim().replace(',', '.').toDoubleOrNull()
        if (v == null) {
            _state.value = current("Valore «$valueText» non numerico: record rifiutato")
            return
        }
        val result = addHcPendingRecord(pendingRecords, HcSample(kind, dateText.trim(), v))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        pendingRecords = result.records
        persist("Record di ${kind.label} del ${dateText.trim()} aggiunto al lotto dichiarato in attesa di sync")
    }

    /** Rimuove un record dal lotto dichiarato: rifiuto dichiarato = nessun salvataggio. */
    fun removePending(sample: HcSample) {
        val result = removeHcPendingRecord(pendingRecords, sample)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        pendingRecords = result.records
        persist("Record di ${sample.kind.label} del ${sample.date} rimosso dal lotto dichiarato")
    }

    /**
     * Esegue il sync DICHIARATO sulla finestra: importa nello
     * storico solo i record validi in finestra del lotto, in modo
     * idempotente (replay = 0 aggiunti dichiarati). Rifiuto
     * dichiarato = nessun salvataggio.
     */
    fun runSync() {
        val result = runHcDeclaredSync(grantedPermissions, historyRecords, pendingRecords, endDate, lastSync)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        historyRecords = result.historyRecords
        lastSync = result.lastSync
        val batch = result.batchState
        persist(
            "Sync dichiarato eseguito: ${result.merge?.statusText}" +
                (if (batch != null) " · lotto: ${batch.rejectedRecords} rifiutati e ${batch.outsideWindowRecords} fuori finestra conteggiati, mai importati" else ""))
    }
}
