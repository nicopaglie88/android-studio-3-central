package it.evoluzione.evo4.ui.sessioni

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Store del registro sessioni manuali (in app: SharedPreferences). */
interface ManualSessionStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/**
 * ViewModel controlli manuali + vista Rilevamenti (passo 356, fronte 7).
 * Avvio/stop passano dalla logica pura del passo 356; lo stop fonde con
 * le sessioni automatiche NOTE al ViewModel: dal passo 358 sono quelle
 * REALI del monitoraggio (setMonitor); senza monitoraggio la fusione
 * dichiara NON_RILEVATA, mai un combacio inventato. Ogni mutazione
 * riuscita persiste subito.
 */
class ManualSessionViewModel(private val store: ManualSessionStore) : ViewModel() {

    private val _control = MutableStateFlow(ManualControlState())
    val control: StateFlow<ManualControlState> = _control

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    // Lotto 494: riquadro di riepilogo di fine sessione — resta visibile
    // finche' Nicola non lo chiude con un suo gesto (dismissSummary).
    private val _summary = MutableStateFlow<MergedSession?>(null)
    val summary: StateFlow<MergedSession?> = _summary

    fun dismissSummary() { _summary.value = null }

    /** Lotto 908 (E93): apre l'analisi di una seduta chiusa del registro
     *  (tap in «Ultime sedute») nel riepilogo esistente. */
    fun showSummary(m: MergedSession) { _summary.value = m }

    private val _view = MutableStateFlow(buildSessionsView(null, emptyList(), monitoringConnected = false))
    val view: StateFlow<SessionsViewState> = _view

    // Lotto 981 (E121, scheda n. 37): righe della riconciliazione
    // server (session_matches) lette dal giro di avvio in MainActivity.
    // Solo memoria: la sede e' il server, si rileggono a ogni giro;
    // nessuna persistenza locale e nessun esito dichiarato senza
    // lettura riuscita (applyServerMatches si chiama solo a FETCHED).
    private var serverMatches: List<it.evoluzione.evo4.data.sync.SessionMatch> = emptyList()

    /** Lotto 981: applica le righe session_matches lette dal server e aggiorna la vista. */
    fun applyServerMatches(matches: List<it.evoluzione.evo4.data.sync.SessionMatch>) {
        serverMatches = matches
        refreshView()
    }

    // Passo 358: risultato REALE del monitoraggio (motore 355 sui tick
    // del controller 357), inoltrato dal SessionMonitorViewModel.
    private var monitorResult: DetectionResult? = null
    private var monitorTicks: List<DetectionTick> = emptyList()
    private var monitorConnected: Boolean = false
    // Passo 382: «collegato» non basta — la vista distingue attivo/fermo;
    // lo stop del monitoraggio aggiorna lo stato, mai «attivo» per sempre.
    private var monitorRunning: Boolean = false

    // Passo 411: base FC a riposo reale (RestingHrBaseLogic via
    // MainActivity) per l'analisi sforzo alla chiusura manuale.
    private var restingHrBaseBpm: Int? = null

    fun setRestingBase(baseBpm: Int?) { restingHrBaseBpm = baseBpm }

    /**
     * Lotto 963 (E107): hook di persistenza server invocato a ogni
     * chiusura riuscita, DOPO la persistenza locale. Il cablaggio
     * (MainActivity) invia la riga su Neon in best-effort: un suo
     * fallimento non blocca mai la chiusura locale (runCatching qui e
     * nel chiamante), e nessun successo viene dichiarato senza invio.
     */
    var onSessionClosed: ((MergedSession) -> Unit)? = null

    /**
     * Lotto 976 (scheda n. 30, E113): hook di cancellazione server
     * invocato a ogni cancellazione riuscita nel registro, DOPO la
     * persistenza locale (tombstone gia' registrata). Il cablaggio
     * (MainActivity) invia la DELETE sulla riga E107 in best-effort:
     * un suo fallimento non ripristina mai la sessione in app — la
     * tombstone la tiene nascosta e il pull non la reimporta.
     */
    var onSessionDeleted: ((MergedSession) -> Unit)? = null

    /**
     * Lotto 976: cancella una sessione chiusa dal registro (gesto di
     * pressione lunga con conferma in Allenamento e Storici). Ritorna
     * true se la cancellazione e' avvenuta; a rifiuto (sessione
     * assente) il messaggio dichiara il motivo e nulla cambia.
     */
    fun deleteClosed(session: MergedSession): Boolean {
        val result = deleteClosedManual(_control.value, session)
        if (result.reason != null) { _message.value = result.reason; return false }
        _control.value = result.state
        store.writeRaw(serializeManualControl(result.state))
        _message.value = "sessione ${session.type} cancellata dal registro"
        if (_summary.value == session) _summary.value = null
        runCatching { onSessionDeleted?.invoke(session) }
        refreshView()
        return true
    }

    /**
     * Lotto 963 (E107): applica il pull di riconciliazione da Neon —
     * importa nel registro SOLO le sessioni assenti (mai duplicati,
     * mai sovrascritture del locale), persiste e aggiorna la vista.
     * Ritorna quante sessioni sono state davvero importate.
     */
    fun applyPulled(pulled: List<MergedSession>): Int {
        // Lotto 976: le tombstone del registro filtrano il pull — una
        // sessione cancellata da Nicola non viene mai reimportata.
        val merged = it.evoluzione.evo4.data.sync.ManualSessionSyncLogic.applyReconciled(
            _control.value.closed, pulled, _control.value.deletedKeys)
        val added = merged.size - _control.value.closed.size
        if (added <= 0) return 0
        _control.value = _control.value.copy(closed = merged)
        store.writeRaw(serializeManualControl(_control.value))
        refreshView()
        return added
    }

    fun load() {
        _control.value = parseManualControl(store.readRaw())
        refreshView()
    }

    /** Il monitoraggio dichiara le sue automatiche: da qui la vista le mostra e lo stop manuale fonde con esse. */
    fun setMonitor(result: DetectionResult, ticks: List<DetectionTick>, running: Boolean = false) {
        monitorResult = result
        monitorTicks = ticks
        monitorConnected = true
        monitorRunning = running
        refreshView()
    }

    private fun refreshView() {
        _view.value = buildSessionsView(monitorResult, _control.value.closed, monitoringConnected = monitorConnected, monitoringRunning = monitorRunning, serverMatches = serverMatches)
    }

    private fun apply(result: ManualControlResult) {
        if (result.reason != null) { _message.value = result.reason; return }
        _control.value = result.state
        store.writeRaw(serializeManualControl(result.state))
        _message.value = result.closedNow?.let { "sessione ${it.type} chiusa: ${verdictText(it)}" }
        if (result.closedNow != null) {
            _summary.value = result.closedNow
            // Lotto 963 (E107): riga server alla chiusura, best-effort —
            // l'hook gira fuori dal percorso di chiusura locale e un suo
            // errore non la invalida mai.
            runCatching { onSessionClosed?.invoke(result.closedNow) }
        }
        refreshView()
    }

    fun start(type: ManualSessionType, nowSec: Long) = apply(startManual(_control.value, type, nowSec))

    /** Lotto 914 (E96, scheda n. 18): avvio Cardio con la modalita' scelta
     *  nel dialogo (CardioModeLogic); la scelta resta nello stato attivo
     *  persistito, visibile in sessione. */
    fun startCardio(choice: CardioModeChoice, nowSec: Long) =
        apply(startManual(_control.value, ManualSessionType.CARDIO, nowSec, cardio = choice))

    fun stop(nowSec: Long) {
        val start = _control.value.activeStartSec
        val hr = if (start != null) SessionMonitorLogic.hrSamplesIn(monitorTicks, start, nowSec) else emptyList()
        // Passo 409: anche i campioni respiro dei tick alimentano
        // l'analisi sforzo della sessione manuale chiusa.
        val breath = if (start != null) SessionMonitorLogic.breathSamplesIn(monitorTicks, start, nowSec) else emptyList()
        apply(stopManual(_control.value, nowSec, monitorResult?.sessions ?: emptyList(), hr, breath, restingHrBaseBpm = restingHrBaseBpm))
    }
}
