package it.evoluzione.evo4.ui.evoluzione

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.fitbit.FitbitFetchOutcome
import it.evoluzione.evo4.data.fitbit.FitbitImport
import it.evoluzione.evo4.data.fitbit.FitbitMappingResult
import it.evoluzione.evo4.data.health.HealthConnectImport
import it.evoluzione.evo4.data.health.HealthConnectPermissionRequest
import it.evoluzione.evo4.data.health.HealthConnectReader
import it.evoluzione.evo4.data.health.HcAvailability
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.evoluzione.SourceStatus
import it.evoluzione.evo4.data.sync.SyncCoordinator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * ViewModel sezione Evoluzione: legge da Room solo fatti locali verificabili
 * (watermark sync persistito e numero di giorni con dati). Le fonti restano
 * «Non collegata» finché un collegamento reale non esiste: nessuno stato finto.
 *
 * Sync manuale: [syncNow] chiama EvoRepository.syncRecent (finestra
 * MANUAL_SYNC_DAYS fino a oggi) e mostra il riepilogo ONESTO di
 * SyncCoordinator.summarize — senza chiave/remoto la sync non viene eseguita
 * e l'esito lo dichiara (mai un finto «aggiornato»). Doppia pressione mentre
 * una sync è in corso = ignorata. WorkManager periodico resta un passo
 * successivo: qui nessun lavoro in background viene fatto credere attivo.
 */
class EvoluzioneViewModel(
    private val repository: EvoRepository,
    private val healthConnectReader: HealthConnectReader? = null,
    /** Consenso OAuth Fitbit concesso da Nicola; false finché il collegamento reale non avviene. */
    private val fitbitOauthConsentGranted: Boolean = false,
    /**
     * Fetcher server Fitbit (Edge Function futura): null = fetcher non
     * configurato, quindi fonte NON collegata anche con il consenso.
     * La registrazione dell'app Fitbit è un intervento specifico di Nicola.
     */
    private val fitbitFetcher: (suspend (List<String>) -> FitbitFetchOutcome)? = null,
) : ViewModel() {

    private val _state = MutableStateFlow<EvoluzioneUiState?>(null)
    val state: StateFlow<EvoluzioneUiState?> = _state

    private var lastSyncSummary: String? = null
    private var syncRunning: Boolean = false
    private var hcStatuses: List<SourceStatus> = emptyList()
    private var hcStatusText: String? = null
    private var hcSummary: String? = null
    private var hcRunning: Boolean = false
    private var hcAvailability: HcAvailability? = null
    private var hcMissing: Set<String> = emptySet()
    private var fitbitSummary: String? = null
    private var fitbitRunning: Boolean = false

    private val fitbitServerConfigured: Boolean get() = fitbitFetcher != null

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch { refresh(today) }
    }

    fun syncNow(today: LocalDate = LocalDate.now()) {
        if (syncRunning) return
        syncRunning = true
        _state.value = _state.value?.copy(syncRunning = true)
        viewModelScope.launch {
            val totals = repository.syncRecent(today.toString(), MANUAL_SYNC_DAYS)
            lastSyncSummary = SyncCoordinator.summarize(totals, repository.isRemoteConnected())
            syncRunning = false
            refresh(today)
        }
    }

    /**
     * Import Health Connect (passo 28): legge la finestra di 7 giorni con il
     * lettore reale e persiste via EvoRepository.applyHealthConnect.
     * Senza lettore, senza disponibilità o con permessi mancanti NON legge
     * e NON scrive nulla: l'esito lo dichiara (HealthConnectImport.summarize
     * con applied=null). La richiesta permessi runtime avviene col launcher
     * di sistema cablato in MainActivity (passo 29): l'esito arriva a
     * [onHealthConnectPermissionsResult]. Doppia pressione mentre legge = ignorata.
     */
    fun importHealthConnect(today: LocalDate = LocalDate.now()) {
        val reader = healthConnectReader ?: return
        if (hcRunning) return
        hcRunning = true
        _state.value = _state.value?.copy(hcRunning = true)
        viewModelScope.launch {
            val availability = reader.availability()
            val missing = reader.missingPermissions()
            hcAvailability = availability; hcMissing = missing
            hcStatuses = HealthConnectImport.statuses(availability, missing)
            hcStatusText = HealthConnectImport.statusText(availability, missing)
            hcSummary = if (!HealthConnectImport.isConnected(availability, missing)) {
                HealthConnectImport.summarize(availability, missing,
                    it.evoluzione.evo4.data.health.HcMappingResult(emptyList(), emptyList()), null)
            } else {
                val mapping = reader.readWindow(today.toString(), HealthConnectImport.IMPORT_DAYS)
                val applied = repository.applyHealthConnect(mapping)
                HealthConnectImport.summarize(availability, missing, mapping, applied)
            }
            hcRunning = false
            refresh(today)
        }
    }

    /**
     * Import Fitbit (passo 33): collegata SOLO con fetcher server presente
     * E consenso OAuth (FitbitImport.isConnected). Senza uno dei due NON
     * scarica e NON scrive nulla: l'esito dichiara il motivo (applied=null).
     * Con entrambi: fetcher sulla finestra di 7 giorni, persistenza via
     * EvoRepository.applyFitbit (idempotente), riepilogo onesto con
     * parziale/scartati dichiarati. Doppia pressione mentre importa = ignorata.
     */
    fun importFitbit(today: LocalDate = LocalDate.now()) {
        if (fitbitRunning) return
        fitbitRunning = true
        _state.value = _state.value?.copy(fitbitRunning = true)
        viewModelScope.launch {
            val fetcher = fitbitFetcher
            fitbitSummary = if (fetcher == null ||
                !FitbitImport.isConnected(fitbitServerConfigured, fitbitOauthConsentGranted)) {
                FitbitImport.summarize(fitbitServerConfigured, fitbitOauthConsentGranted,
                    FitbitMappingResult(emptyList(), emptyList()), emptyList(), null)
            } else {
                val outcome = fetcher(FitbitImport.windowDates(today.toString()))
                val applied = repository.applyFitbit(outcome.mapping)
                FitbitImport.summarize(true, true, outcome.mapping, outcome.missingEndpoints, applied)
            }
            fitbitRunning = false
            refresh(today)
        }
    }

    /**
     * Esito del launcher permessi HC (passo 29): [granted] è l'insieme
     * REALE restituito da PermissionController.createRequestPermissionResultContract.
     * Aggiorna stato fonte ed esito dichiarato; non legge e non scrive dati
     * (l'import resta un'azione esplicita successiva).
     */
    fun onHealthConnectPermissionsResult(granted: Set<String>, today: LocalDate = LocalDate.now()) {
        val reader = healthConnectReader ?: return
        viewModelScope.launch {
            val availability = reader.availability()
            val missing = HealthConnectPermissionRequest.missingAfterResult(granted)
            hcAvailability = availability; hcMissing = missing
            hcStatuses = HealthConnectImport.statuses(availability, missing)
            hcStatusText = HealthConnectImport.statusText(availability, missing)
            hcSummary = HealthConnectPermissionRequest.outcomeText(availability, granted)
            refresh(today)
        }
    }

    private suspend fun refresh(today: LocalDate) {
        val watermark = repository.watermark()
        val localDays = repository.snapshotsBetween("2000-01-01", today.toString()).size
        val reader = healthConnectReader
        if (reader != null && hcStatusText == null) {
            val availability = reader.availability()
            val missing = reader.missingPermissions()
            hcAvailability = availability; hcMissing = missing
            hcStatuses = HealthConnectImport.statuses(availability, missing)
            hcStatusText = HealthConnectImport.statusText(availability, missing)
        }
        val availability = hcAvailability
        _state.value = currentEvoluzioneState(
            localDays = localDays,
            syncWatermarkId = if (watermark.lastId > 0) watermark.lastId else null,
            lastSyncSummary = lastSyncSummary,
            syncRunning = syncRunning,
            statuses = hcStatuses + FitbitImport.status(fitbitServerConfigured, fitbitOauthConsentGranted),
            hcStatusText = hcStatusText,
            hcSummary = hcSummary,
            hcRunning = hcRunning,
            fitbitStatusText = FitbitImport.statusText(fitbitServerConfigured, fitbitOauthConsentGranted),
            fitbitSummary = fitbitSummary,
            fitbitRunning = fitbitRunning,
            hcCanRequestPermissions = availability != null &&
                HealthConnectPermissionRequest.canRequest(availability, hcMissing),
            hcRequestText = availability?.let {
                HealthConnectPermissionRequest.requestText(it, hcMissing)
            },
        )
    }
}
