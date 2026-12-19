package it.evoluzione.evo4.ui.cancellazione

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel Cancellazione guidata: inventario da soli conteggi reali
 * locali (provider del chiamante, in app da EvoRepository), record
 * persistito in locale (CancellazioneStore, in app SharedPreferences).
 *
 * ONESTA': l'esecutore che cancella davvero i dati locali (Room) e il
 * backend NON sono ancora collegati. La conferma qui viene solo
 * validata (parola esatta, inventario non vuoto) e l'esito dichiara
 * che nessun dato e' stato cancellato; nessun record viene creato
 * dalla schermata. L'annullamento invece opera sul record reale se
 * l'esecutore ne ha salvato uno: lo marca ripristinato entro la
 * finestra e lo persiste, con rifiuti dichiarati fuori finestra.
 */
class CancellazioneViewModel(
    private val store: CancellazioneStore,
    private val inventoryProvider: suspend () -> DataInventory = { DataInventory() },
    private val clock: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val _state = MutableStateFlow<CancellazioneUiState?>(null)
    val state: StateFlow<CancellazioneUiState?> = _state

    fun load() {
        viewModelScope.launch {
            val inventory = inventoryProvider()
            _state.value = buildCancellazioneState(inventory, parseRecord(store.readRaw()), clock())
        }
    }

    private fun current(): CancellazioneUiState =
        _state.value ?: buildCancellazioneState(DataInventory(), parseRecord(store.readRaw()), clock())

    /**
     * Valida la richiesta di cancellazione SENZA eseguirla: l'esecutore
     * locale non e' ancora collegato, quindi nessun dato viene toccato
     * e nessun record viene creato — l'esito lo dichiara sempre.
     */
    fun confirmDeletion(typed: String) {
        val st = current()
        val result = createDeletion(st.inventory, typed, clock(), "pending")
        _state.value = st.copy(
            savedMessage = if (result.reason != null)
                "${result.reason}: nessuna cancellazione eseguita"
            else
                "Conferma valida e anteprima verificata (${st.inventory.total} elementi): " +
                    "l'esecutore della cancellazione locale non e' ancora collegato, " +
                    "nessun dato e' stato cancellato e nessun record e' stato creato"
        )
    }

    /** Annulla una cancellazione registrata dall'esecutore, entro la finestra di 30 giorni. */
    fun undoDeletion() {
        val st = current()
        val result = undoDeletion(st.record, clock())
        if (result.reason != null) {
            _state.value = st.copy(savedMessage = "${result.reason}: nessun annullamento applicato")
            return
        }
        _state.value = persistCancellazioneRecord(
            store, result.record, st.inventory, clock(),
            "Annullamento registrato: la cancellazione risulta annullata entro la finestra di 30 giorni"
        )
    }
}
