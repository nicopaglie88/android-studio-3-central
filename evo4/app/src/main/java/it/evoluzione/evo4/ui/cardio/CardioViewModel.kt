package it.evoluzione.evo4.ui.cardio

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * ViewModel Cardio: sedute e riferimento FCmax persistiti in locale
 * (CardioStore/CardioRefStore, in app SharedPreferences).
 *
 * ONESTA': le sedute sono dichiarate dall'utente in questa schermata
 * e salvate SOLO su questo dispositivo (nessuna lettura automatica
 * dalle fonti Health Connect/Fitbit in questo passo); le zone sono
 * calcolate solo dal riferimento FCmax dichiarato — misurata o
 * stimata dall'eta' e dichiarata come stima — e dalla FC media, come
 * approssimazione dichiarata. Aggiunta solo via addCardioSession:
 * rifiuto dichiarato = nessun salvataggio e motivo mostrato.
 */
class CardioViewModel(
    private val store: CardioStore,
    private val refStore: CardioRefStore,
) : ViewModel() {

    private val _state = MutableStateFlow<CardioUiState?>(null)
    val state: StateFlow<CardioUiState?> = _state

    private var sessions: List<CardioSession> = emptyList()
    private var maxHr: MaxHrReference? = null

    private fun current(message: String? = null): CardioUiState {
        val s = buildCardioUiState(sessions, maxHr)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    fun load() {
        sessions = parseCardioSessions(store.readRaw())
        maxHr = parseMaxHrReference(refStore.readRefRaw())
        _state.value = current()
    }

    /** Aggiunge una seduta: rifiuto dichiarato = nessun salvataggio, motivo mostrato. */
    fun addSession(session: CardioSession) {
        val result = addCardioSession(sessions, session)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        sessions = result.sessions
        _state.value = persistCardioSessions(store, sessions, maxHr,
            "Seduta «${session.activity.trim()}» salvata su questo dispositivo")
    }

    /** Rimuove una seduta per posizione nell'elenco completo: rifiuto dichiarato = nessun salvataggio. */
    fun removeSession(position: Int) {
        val result = removeCardioSession(sessions, position)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        sessions = result.sessions
        _state.value = persistCardioSessions(store, sessions, maxHr,
            "Seduta rimossa: elenco salvato su questo dispositivo")
    }

    /** Imposta la FCmax misurata dichiarata: fuori 120-230 = rifiuto dichiarato, riferimento invariato. */
    fun setMeasuredMaxHr(bpm: Int) {
        val ref = measuredMaxHr(bpm)
        if (ref == null) {
            _state.value = current("FCmax misurata fuori intervallo (120-230 bpm): riferimento non salvato")
            return
        }
        maxHr = ref
        refStore.writeRefRaw(serializeMaxHrReference(ref))
        _state.value = current("FCmax misurata ${ref.bpm} bpm salvata su questo dispositivo")
    }

    /** Imposta la FCmax stimata da Tanaka (208 - 0,7 x eta'): la stima e' dichiarata come tale, mai spacciata per misura. */
    fun setEstimatedMaxHr(ageYears: Int) {
        val ref = estimatedMaxHrFromAge(ageYears)
        if (ref == null) {
            _state.value = current("Eta' fuori intervallo (10-100): FCmax stimata non salvata")
            return
        }
        maxHr = ref
        refStore.writeRefRaw(serializeMaxHrReference(ref))
        _state.value = current("FCmax stimata dall'eta' (Tanaka, $ageYears anni): ${ref.bpm} bpm, salvata come stima dichiarata")
    }

    /** Rimuove il riferimento FCmax: da qui nessuna zona viene calcolata. */
    fun clearMaxHr() {
        maxHr = null
        refStore.writeRefRaw(serializeMaxHrReference(null))
        _state.value = current("Riferimento FCmax rimosso: nessuna zona calcolata finche' non lo dichiari di nuovo")
    }
}
