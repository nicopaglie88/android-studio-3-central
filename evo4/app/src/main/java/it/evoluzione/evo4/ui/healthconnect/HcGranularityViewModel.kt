package it.evoluzione.evo4.ui.healthconnect

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Granularita' Health Connect: permessi dichiarati e
 * campioni dichiarati sono persistiti in locale (HcGranularityStore,
 * in app SharedPreferences).
 *
 * ONESTA': i permessi qui sono quelli DICHIARATI dall'utente in
 * questa schermata — la verifica reale dei permessi di sistema
 * Health Connect e la lettura reale dei dati non sono ancora
 * collegate a questa schermata, quindi nessun valore viene letto
 * dal sistema e nessun permesso viene presunto concesso da
 * Android. Ogni azione passa dalla logica pura: rifiuto
 * dichiarato = nessun salvataggio e motivo mostrato.
 */
class HcGranularityViewModel(
    private val store: HcGranularityStore,
) : ViewModel() {

    private val _state = MutableStateFlow<HcGranularityUiState?>(null)
    val state: StateFlow<HcGranularityUiState?> = _state

    private var grantedPermissions: Set<String> = emptySet()
    private var samples: List<HcSample> = emptyList()

    private fun current(message: String? = null): HcGranularityUiState {
        val s = buildHcGranularityUiState(grantedPermissions, samples)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    private fun persist(message: String) {
        _state.value = persistHcGranularityData(store, grantedPermissions, samples, message)
    }

    fun load() {
        grantedPermissions = parseHcGrantedPermissions(store.readPermissionsRaw())
        samples = parseHcSamples(store.readSamplesRaw())
        _state.value = current()
    }

    /** Imposta la concessione DICHIARATA di un tipo (tutti i suoi permessi insieme, mai una parte). */
    fun setKindGranted(kind: HcDataKind, granted: Boolean) {
        grantedPermissions = setHcKindGranted(grantedPermissions, kind, granted)
        persist(
            if (granted) "Tipo «${kind.label}» segnato come autorizzato dichiarato su questo dispositivo (verifica di sistema non ancora collegata)"
            else "Tipo «${kind.label}» segnato come non autorizzato dichiarato: i suoi campioni non vengono piu' usati")
    }

    /** Aggiunge un campione dichiarato (tipo, data AAAA-MM-GG, valore con virgola o punto): rifiuto dichiarato = nessun salvataggio. */
    fun addSample(kind: HcDataKind, dateText: String, valueText: String) {
        val v = valueText.trim().replace(',', '.').toDoubleOrNull()
        if (v == null) {
            _state.value = current("Valore «$valueText» non numerico: campione rifiutato")
            return
        }
        val result = addHcSample(grantedPermissions, samples, HcSample(kind, dateText.trim(), v))
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        samples = result.samples
        persist(
            if (result.replacedSameKindDay) "Campione di ${kind.label} del ${dateText.trim()} sostituito e salvato su questo dispositivo"
            else "Campione di ${kind.label} del ${dateText.trim()} salvato su questo dispositivo")
    }

    /** Rimuove il campione di un tipo in una data: rifiuto dichiarato = nessun salvataggio. */
    fun removeSample(kind: HcDataKind, date: String) {
        val result = removeHcSample(samples, kind, date)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        samples = result.samples
        persist("Campione di ${kind.label} del $date rimosso")
    }
}
