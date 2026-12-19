package it.evoluzione.evo4.ui.allegati

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Allegati: lo stato nasce solo da fatti locali — nessun
 * allegato storico e' stato verificato sul backend (lista vuota onesta)
 * e la coda vive solo in memoria di sessione. Nessuna rete, nessun
 * upload: con AttachmentUploadPolicy.UPLOADS_ENABLED=false un file
 * accodato resta LOCAL_ONLY e l'esito dichiara il blocco (AllegatiLogic,
 * host-verificata). L'upload reale resta bloccato lato backend.
 */
class AllegatiViewModel : ViewModel() {

    private val _state = MutableStateFlow<AllegatiUiState?>(null)
    val state: StateFlow<AllegatiUiState?> = _state

    private var queue: List<AttachmentItem> = emptyList()

    fun load() {
        _state.value = buildAllegatiState(emptyList(), queue)
    }

    /** Accoda un file scelto localmente: mai un caricamento simulato. */
    fun enqueueLocal(item: AttachmentItem) {
        val result = enqueue(queue, item)
        queue = result.queue
        _state.value = buildAllegatiState(emptyList(), queue).copy(lastReason = result.reason)
    }
}
