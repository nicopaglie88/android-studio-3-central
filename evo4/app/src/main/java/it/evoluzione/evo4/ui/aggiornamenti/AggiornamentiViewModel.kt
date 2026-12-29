package it.evoluzione.evo4.ui.aggiornamenti

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.remote.UpdateChannelCall
import it.evoluzione.evo4.data.remote.UpdateChannelLogic
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * ViewModel Aggiornamenti esteso (P1-23, passo 136): la versione
 * installata arriva da MainActivity (PackageManager, unica fonte
 * reale sul dispositivo); aggiornamento disponibile, versione
 * precedente, differimento e istante di riferimento sono SOLO
 * DICHIARATI in schermata e persistiti in locale (OtaStore, in
 * app SharedPreferences).
 *
 * ONESTA': il canale OTA reale NON e' collegato — nessun
 * controllo, download o installazione avviene qui, nessun «sei
 * aggiornato» presunto. Ogni azione passa dalla logica pura:
 * rifiuto dichiarato = nessun salvataggio e motivo mostrato.
 */
class AggiornamentiViewModel(
    private val store: OtaStore,
) : ViewModel() {

    private val _state = MutableStateFlow<OtaUiState?>(null)
    val state: StateFlow<OtaUiState?> = _state

    private var installedName: String? = null
    private var installedCode: Long = 0
    private var declaredAvailable: OtaAvailableUpdate? = null
    private var deferral: OtaDeferral? = null
    private var declaredPrevious: OtaVersion? = null
    private var referenceAt: String? = null
    private var installedRelease: String? = null

    /**
     * Lotto 916 (E98): checker del canale «APK Yoghi» iniettato da
     * MainActivity (JWT corrente a ogni controllo, pattern lotto 837).
     * Null = canale non cablato su questo percorso: il controllo
     * dichiara onestamente il canale non collegato, mai un esito finto.
     */
    var channelChecker: (() -> UpdateChannelCall)? = null

    private var channelState: UpdateChannelLogic.UpdateChannelState =
        UpdateChannelLogic.UpdateChannelState()

    private fun current(message: String? = null): OtaUiState {
        val s = buildOtaUiState(installedName, installedCode, declaredAvailable, deferral, declaredPrevious, referenceAt, installedRelease)
            .copy(channel = channelState)
        return if (message == null) s else s.copy(savedMessage = message)
    }

    /**
     * Controllo VERO del canale aggiornamenti (lotto 916): una GET al
     * Worker via [channelChecker]; l'esito (build piu' nuova / nessuna
     * novita' / canale non ancora attivo / sessione / rete) arriva
     * solo dalla risposta reale, mai presunto.
     */
    fun checkChannel() {
        val checker = channelChecker
        if (checker == null) {
            channelState = UpdateChannelLogic.UpdateChannelState(
                status = UpdateChannelLogic.ChannelStatus.CHANNEL_NOT_ACTIVE,
                statusText = "Canale aggiornamenti non collegato su questo dispositivo: nessun controllo eseguito.",
            )
            _state.value = current()
            return
        }
        channelState = channelState.copy(
            status = UpdateChannelLogic.ChannelStatus.CHECKING,
            statusText = "Controllo aggiornamenti in corso…",
        )
        _state.value = current()
        viewModelScope.launch {
            val call = withContext(Dispatchers.IO) { checker() }
            channelState = UpdateChannelLogic.stateFromCall(
                call, UpdateChannelLogic.parseReleaseLabel(installedRelease))
            _state.value = current()
        }
    }

    private fun persist(message: String) {
        _state.value = persistOtaData(store, installedName, installedCode, declaredAvailable, deferral, declaredPrevious, referenceAt, message, installedRelease)
            .copy(channel = channelState)
    }

    fun load(versionName: String?, versionCode: Long, releaseLabel: String? = null) {
        installedName = versionName
        installedCode = versionCode
        installedRelease = releaseLabel
        val (avail, prev) = parseOtaDeclared(store.readDeclaredRaw())
        declaredAvailable = avail
        declaredPrevious = prev
        deferral = parseOtaDeferral(store.readDeferralRaw())
        referenceAt = parseOtaInstant(store.readReferenceRaw())
        _state.value = current()
    }

    /** Imposta l'istante di riferimento DICHIARATO: non reale = rifiuto, nessun salvataggio, mai un «adesso» presunto. */
    fun setReference(text: String) {
        val parsed = parseOtaInstant(text)
        if (parsed == null) {
            _state.value = current("Istante di riferimento «$text» non valido (serve AAAA-MM-GGTHH:MM, data e ora reali): rifiutato, mai sostituito con un adesso presunto")
            return
        }
        referenceAt = parsed
        persist("Istante di riferimento dichiarato: $parsed (lo stato del rinvio si giudica solo rispetto a questo istante dichiarato)")
    }

    /** Dichiara una versione disponibile con note: dati non validi = rifiuto dichiarato, nessun salvataggio. Non e' un controllo OTA. */
    fun setAvailable(name: String, codeText: String, notesText: String, publishedAt: String) {
        val code = codeText.trim().toLongOrNull()
        if (code == null) {
            _state.value = current("Codice build «$codeText» non numerico: dichiarazione rifiutata")
            return
        }
        val result = setOtaDeclaredAvailable(name, code, notesText.split("\n"), publishedAt.trim().ifBlank { null })
        if (result.reason != null || result.available == null) {
            _state.value = current(result.reason ?: "Dichiarazione rifiutata")
            return
        }
        declaredAvailable = result.available
        persist("Versione disponibile dichiarata in schermata: ${result.available.version.versionName} (build ${result.available.version.versionCode}) — dichiarazione locale, non un esito del canale OTA (non collegato)")
    }

    /** Rimuove la dichiarazione di versione disponibile: assente = rifiuto dichiarato. */
    fun clearAvailable() {
        if (declaredAvailable == null) {
            _state.value = current("Nessuna versione disponibile dichiarata da rimuovere: operazione rifiutata")
            return
        }
        declaredAvailable = null
        persist("Dichiarazione di versione disponibile rimossa: nessuna versione disponibile dichiarata, mai «sei aggiornato» presunto")
    }

    /** Dichiara la versione precedente per le istruzioni di rollback: dati non validi = rifiuto dichiarato. */
    fun setPrevious(name: String, codeText: String) {
        val code = codeText.trim().toLongOrNull()
        if (code == null) {
            _state.value = current("Codice build «$codeText» non numerico: dichiarazione rifiutata")
            return
        }
        val result = setOtaDeclaredPrevious(name, code)
        if (result.reason != null || result.previous == null) {
            _state.value = current(result.reason ?: "Dichiarazione rifiutata")
            return
        }
        declaredPrevious = result.previous
        persist("Versione precedente dichiarata: ${result.previous.versionName} (build ${result.previous.versionCode}) — le istruzioni di rollback si generano solo da questa dichiarazione")
    }

    /**
     * Rinvia il promemoria dell'aggiornamento DICHIARATO di 1/3/7
     * giorni a partire dall'istante di riferimento dichiarato:
     * senza aggiornamento dichiarato o senza riferimento valido =
     * rifiuto dichiarato. Il rinvio sposta solo il promemoria.
     */
    fun defer(days: Long) {
        if (declaredAvailable == null) {
            _state.value = current("Nessun aggiornamento dichiarato da rinviare: rinvio rifiutato")
            return
        }
        val from = referenceAt
        if (from == null) {
            _state.value = current("Nessun istante di riferimento dichiarato valido: rinvio rifiutato, mai usato un adesso presunto — imposta prima il riferimento")
            return
        }
        val result = deferOtaUpdate(deferral, days, from)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        deferral = result.deferral
        persist("Promemoria rinviato di $days giorni: fino al ${result.deferral?.deferredUntil} (rinvio n. ${result.deferral?.deferCount} dichiarato) — nessun download o installazione avviato")
    }

    /** Annulla il rinvio dichiarato: assente = rifiuto dichiarato. */
    fun clearDeferral() {
        val result = clearOtaDeferral(deferral)
        if (result.reason != null) {
            _state.value = current(result.reason)
            return
        }
        deferral = null
        persist("Rinvio annullato: il promemoria dell'aggiornamento dichiarato e' di nuovo visibile")
    }
}
