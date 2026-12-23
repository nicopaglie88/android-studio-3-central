package it.evoluzione.evo4.ui.evoluzione

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawImportBuild
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRefetchWindow
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionHistoryLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawArchiveHealthLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSessionDeltaLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayCoverageLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSummaryDigestLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeDetailLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawGapAnalysisLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawPresenceTrendLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecoveryPriorityLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawBestDayLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCompleteStreakLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeStreakLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRecencyLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeGapLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCumulativeCoverageLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeFirstSeenLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCumulativeStagnationLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWindowEdgesLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayCountDistributionLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypePairOverlapLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDayToDayChangeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayPatternLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeFrequencyLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeWeekdayCrossLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendSplitLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawArchiveRowShareLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCountStabilityLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRowDensityLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCompositionTurnoverLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendTypeCrossLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfWindowSplitLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordVolumeByTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCoverageSpanLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawEdgeGapsLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeSpanLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawSoloDaysLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawDailyTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWindowQuartersLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeDebutsLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfExclusiveTypesLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawQuarterRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordDayStreakLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfRecordVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTypeRecordConcentrationLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRecordGapStreakLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawHalfTypeVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawQuarterTypeVolumeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekdayTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekBlockTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWeekendTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawMonthTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawMonthDecadeTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarWeekTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarQuarterTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSemesterTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarDecadeTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarCenturyTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarMillenniumTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarElevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwelveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFourteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFifteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventeenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEighteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNineteenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFortyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSixtyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarSeventyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarEightyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetySevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarNinetyNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredOneYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredThreeYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredFourYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredFiveYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredSixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredSevenYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarHundredNineYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarFiftySixYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyTwoYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarThirtyYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCalendarTwentyEightYearTopTypeLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport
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
    /** Consenso OAuth Google concesso da Nicola; false finché il collegamento reale non avviene. */
    private val googleHealthOauthConsentGranted: Boolean = false,
    /**
     * Fetcher server Google Health (Edge Function Supabase futura): null =
     * fetcher non configurato, quindi fonte NON collegata anche con il
     * consenso. Progetto Google Cloud e consenso OAuth sono un intervento
     * specifico di Nicola, da chiedere una volta quando il lotto fetcher
     * e' pronto.
     */
    private val googleHealthFetcher: (suspend (List<String>) -> GoogleHealthFetchOutcome)? = null,
    /**
     * Lettore grezzi google_health_raw (passo 249): null = nessun
     * client collegato in app (oggi: chiave per-progetto assente e
     * percorso di lettura dedicato mancante, vedi readinessText).
     * Quando presente, il giro gira su GoogleHealthRawReadSession e,
     * solo se OK, persiste via applyGoogleHealth.
     */
    private val googleHealthRawReader: (suspend (List<String>) -> GoogleHealthRawReadResult)? = null,
    /**
     * Config grezzi effettiva in app (passo 250): da
     * GoogleHealthRawWiring.configFromBuildKey in MainActivity.
     * Default = chiave assente (stato onesto di oggi senza setup).
     */
    private val googleHealthRawConfig: GoogleHealthRawReadConfig = GoogleHealthRawReadConfig(),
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
    private var ghSummary: String? = null
    private var ghRunning: Boolean = false
    private var ghRawResultText: String? = null
    private var ghRawRunning: Boolean = false
    /**
     * Ultimo giro grezzi OK (passo 253): guida la finestra del giro
     * successivo via GoogleHealthRawRefetchWindow (estesa solo se il
     * piano dichiara righe in archivio fuori finestra). Null finche'
     * nessun giro OK e' stato completato in questa sessione.
     */
    private var ghRawLastBuild: GoogleHealthRawImportBuild? = null
    /** Storico giri grezzi OK di questa sessione (passo 254): solo giri OK registrati. */
    private var ghRawHistory: GoogleHealthRawSessionHistory = GoogleHealthRawSessionHistory.EMPTY

    private val ghServerConfigured: Boolean get() = googleHealthFetcher != null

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
     * Import Google Health (passo 239, ex Fitbit passo 33): collegata SOLO
     * con fetcher server presente E consenso OAuth Google
     * (GoogleHealthImport.isConnected). Senza uno dei due NON scarica e
     * NON scrive nulla: l'esito dichiara il motivo (applied=null). Con
     * entrambi: fetcher sulla finestra di 7 giorni, persistenza via
     * EvoRepository.applyGoogleHealth (idempotente), riepilogo onesto con
     * parziale/scartati dichiarati. Doppia pressione = ignorata.
     */
    fun importGoogleHealth(today: LocalDate = LocalDate.now()) {
        if (ghRunning) return
        ghRunning = true
        _state.value = _state.value?.copy(ghRunning = true)
        viewModelScope.launch {
            val fetcher = googleHealthFetcher
            ghSummary = if (fetcher == null ||
                !GoogleHealthImport.isConnected(ghServerConfigured, googleHealthOauthConsentGranted)) {
                GoogleHealthImport.summarize(ghServerConfigured, googleHealthOauthConsentGranted,
                    GoogleHealthMappingResult(emptyList(), emptyList()), emptyList(), null)
            } else {
                val outcome = fetcher(GoogleHealthImport.windowDates(today.toString()))
                val applied = repository.applyGoogleHealth(outcome.mapping)
                GoogleHealthImport.summarize(true, true, outcome.mapping, outcome.missingDataTypes, applied)
            }
            ghRunning = false
            refresh(today)
        }
    }

    /**
     * Import dai grezzi Google Health (passo 249): senza lettore
     * collegato NON legge e NON scrive nulla: il testo resta la
     * readiness onesta a chiave assente. Con lettore: giro di lettura
     * sulla finestra del passo 253 (base 7 giorni, estesa a 30 se il
     * giro precedente dichiara righe fuori finestra); solo un giro OK persiste, via
     * EvoRepository.applyGoogleHealth (idempotente), e il riepilogo
     * e' quello del ponte con l'esito reale della persistenza; un
     * giro fallito (RLS/rete/malformato) mostra il suo riepilogo
     * dichiarato e non scrive nulla. La fonte NON viene dichiarata
     * collegata da un giro: resta GoogleHealthImport.status.
     * Doppia pressione mentre legge = ignorata.
     */
    fun importGoogleHealthRaw(today: LocalDate = LocalDate.now()) {
        if (ghRawRunning) return
        val reader = googleHealthRawReader
        if (reader == null) {
            ghRawResultText = GoogleHealthRawTransport.readinessText(googleHealthRawConfig)
            viewModelScope.launch { refresh(today) }
            return
        }
        ghRawRunning = true
        _state.value = _state.value?.copy(ghRawRunning = true)
        viewModelScope.launch {
            // Passo 253: la finestra dipende dal giro precedente
            // (null = base 7 giorni; righe fuori finestra = 30).
            val previousBuild = ghRawLastBuild
            val windowDates = GoogleHealthRawRefetchWindow.windowDates(today.toString(), previousBuild)
            val result = reader(windowDates)
            ghRawResultText = if (result.state == GoogleHealthRawReadState.OK && result.build != null) {
                ghRawLastBuild = result.build
                ghRawHistory = GoogleHealthRawSessionHistoryLogic.record(ghRawHistory, result.build)
                val applied = repository.applyGoogleHealth(result.build.outcome.mapping)
                val base = GoogleHealthRawImport.summarize(
                    result.build, applied,
                    freshnessReferenceIso = java.time.Instant.now().toString(),
                ) + " · " + GoogleHealthRawRefetchWindow.windowText(previousBuild) +
                    (GoogleHealthRawSessionHistoryLogic.historyText(ghRawHistory)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawSessionDeltaLogic.deltaText(previousBuild, result.build)?.let { " · $it" } ?: "") +
                    " · " + GoogleHealthRawArchiveHealthLogic.healthText(
                        result.build, java.time.Instant.now().toString()) +
                    (GoogleHealthRawDayCoverageLogic.dayCoverageText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    " · " + GoogleHealthRawSummaryDigestLogic.digestText(
                        result.build, java.time.Instant.now().toString()) +
                    (GoogleHealthRawTypeDetailLogic.typeDetailText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawGapAnalysisLogic.gapText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawPresenceTrendLogic.trendText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawRecoveryPriorityLogic.priorityText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawBestDayLogic.bestDayText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCompleteStreakLogic.streakText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeStreakLogic.streakText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeRecencyLogic.recencyText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeGapLogic.gapText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCumulativeCoverageLogic.cumulativeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeFirstSeenLogic.firstSeenText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCumulativeStagnationLogic.stagnationText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWindowEdgesLogic.edgesText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawDayCountDistributionLogic.distributionText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypePairOverlapLogic.overlapText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawDayToDayChangeLogic.changeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekdayPatternLogic.weekdayText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeFrequencyLogic.frequencyText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeWeekdayCrossLogic.crossText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekendSplitLogic.splitText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    " · " + GoogleHealthRawArchiveRowShareLogic.shareText(result.build) +
                    (GoogleHealthRawCountStabilityLogic.stabilityText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeRowDensityLogic.densityText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCompositionTurnoverLogic.turnoverText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekendTypeCrossLogic.crossText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawRecordVolumeLogic.volumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawHalfWindowSplitLogic.splitText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawRecordVolumeByTypeLogic.volumeByTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekendRecordVolumeLogic.weekendVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCoverageSpanLogic.spanText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawEdgeGapsLogic.edgeGapsText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeSpanLogic.typeSpanText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawSoloDaysLogic.soloDaysText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawDailyTopTypeLogic.dailyTopText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWindowQuartersLogic.quartersText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeDebutsLogic.debutsText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekdayRecordVolumeLogic.weekdayVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawHalfExclusiveTypesLogic.halfExclusiveText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawQuarterRecordVolumeLogic.quarterVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawRecordDayStreakLogic.recordStreakText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawHalfRecordVolumeLogic.halfRecordVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawTypeRecordConcentrationLogic.concentrationText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawRecordGapStreakLogic.recordGapText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawHalfTypeVolumeLogic.halfTypeVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawQuarterTypeVolumeLogic.quarterTypeVolumeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekdayTopTypeLogic.weekdayTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekBlockTopTypeLogic.weekBlockTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawWeekendTopTypeLogic.weekendTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawMonthTopTypeLogic.monthTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawMonthDecadeTopTypeLogic.monthDecadeTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarWeekTopTypeLogic.calendarWeekTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarQuarterTopTypeLogic.calendarQuarterTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSemesterTopTypeLogic.calendarSemesterTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarYearTopTypeLogic.calendarYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiveYearTopTypeLogic.calendarFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarDecadeTopTypeLogic.calendarDecadeTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyYearTopTypeLogic.calendarTwentyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarCenturyTopTypeLogic.calendarCenturyTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarMillenniumTopTypeLogic.calendarMillenniumTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwoYearTopTypeLogic.calendarTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThreeYearTopTypeLogic.calendarThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFourYearTopTypeLogic.calendarFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixYearTopTypeLogic.calendarSixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightYearTopTypeLogic.calendarEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarSevenYearTopTypeLogic.calendarSevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNineYearTopTypeLogic.calendarNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarElevenYearTopTypeLogic.calendarElevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwelveYearTopTypeLogic.calendarTwelveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirteenYearTopTypeLogic.calendarThirteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFourteenYearTopTypeLogic.calendarFourteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFifteenYearTopTypeLogic.calendarFifteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixteenYearTopTypeLogic.calendarSixteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventeenYearTopTypeLogic.calendarSeventeenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEighteenYearTopTypeLogic.calendarEighteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNineteenYearTopTypeLogic.calendarNineteenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyOneYearTopTypeLogic.calendarTwentyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyTwoYearTopTypeLogic.calendarTwentyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyThreeYearTopTypeLogic.calendarTwentyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyFourYearTopTypeLogic.calendarTwentyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyFiveYearTopTypeLogic.calendarTwentyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentySixYearTopTypeLogic.calendarTwentySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentySevenYearTopTypeLogic.calendarTwentySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyEightYearTopTypeLogic.calendarTwentyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarTwentyNineYearTopTypeLogic.calendarTwentyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyYearTopTypeLogic.calendarThirtyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyOneYearTopTypeLogic.calendarThirtyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyTwoYearTopTypeLogic.calendarThirtyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyThreeYearTopTypeLogic.calendarThirtyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyFourYearTopTypeLogic.calendarThirtyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyFiveYearTopTypeLogic.calendarThirtyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtySixYearTopTypeLogic.calendarThirtySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtySevenYearTopTypeLogic.calendarThirtySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyEightYearTopTypeLogic.calendarThirtyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarThirtyNineYearTopTypeLogic.calendarThirtyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyYearTopTypeLogic.calendarFortyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyOneYearTopTypeLogic.calendarFortyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyTwoYearTopTypeLogic.calendarFortyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyThreeYearTopTypeLogic.calendarFortyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyFourYearTopTypeLogic.calendarFortyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyFiveYearTopTypeLogic.calendarFortyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortySixYearTopTypeLogic.calendarFortySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortySevenYearTopTypeLogic.calendarFortySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyEightYearTopTypeLogic.calendarFortyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFortyNineYearTopTypeLogic.calendarFortyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarFiftyYearTopTypeLogic.calendarFiftyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyOneYearTopTypeLogic.calendarFiftyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarFiftyTwoYearTopTypeLogic.calendarFiftyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyThreeYearTopTypeLogic.calendarFiftyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyFourYearTopTypeLogic.calendarFiftyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyFiveYearTopTypeLogic.calendarFiftyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftySixYearTopTypeLogic.calendarFiftySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftySevenYearTopTypeLogic.calendarFiftySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyEightYearTopTypeLogic.calendarFiftyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarFiftyNineYearTopTypeLogic.calendarFiftyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyYearTopTypeLogic.calendarSixtyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyOneYearTopTypeLogic.calendarSixtyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyTwoYearTopTypeLogic.calendarSixtyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyThreeYearTopTypeLogic.calendarSixtyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyFourYearTopTypeLogic.calendarSixtyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyFiveYearTopTypeLogic.calendarSixtyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtySixYearTopTypeLogic.calendarSixtySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtySevenYearTopTypeLogic.calendarSixtySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyEightYearTopTypeLogic.calendarSixtyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSixtyNineYearTopTypeLogic.calendarSixtyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarSeventyYearTopTypeLogic.calendarSeventyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyOneYearTopTypeLogic.calendarSeventyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyTwoYearTopTypeLogic.calendarSeventyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyThreeYearTopTypeLogic.calendarSeventyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarSeventyFourYearTopTypeLogic.calendarSeventyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyFiveYearTopTypeLogic.calendarSeventyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventySixYearTopTypeLogic.calendarSeventySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventySevenYearTopTypeLogic.calendarSeventySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyEightYearTopTypeLogic.calendarSeventyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarSeventyNineYearTopTypeLogic.calendarSeventyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarEightyYearTopTypeLogic.calendarEightyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyOneYearTopTypeLogic.calendarEightyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                    (GoogleHealthRawCalendarEightyTwoYearTopTypeLogic.calendarEightyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyThreeYearTopTypeLogic.calendarEightyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyFourYearTopTypeLogic.calendarEightyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyFiveYearTopTypeLogic.calendarEightyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightySixYearTopTypeLogic.calendarEightySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightySevenYearTopTypeLogic.calendarEightySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyEightYearTopTypeLogic.calendarEightyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarEightyNineYearTopTypeLogic.calendarEightyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyYearTopTypeLogic.calendarNinetyYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyOneYearTopTypeLogic.calendarNinetyOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyTwoYearTopTypeLogic.calendarNinetyTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyThreeYearTopTypeLogic.calendarNinetyThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyFourYearTopTypeLogic.calendarNinetyFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyFiveYearTopTypeLogic.calendarNinetyFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetySixYearTopTypeLogic.calendarNinetySixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetySevenYearTopTypeLogic.calendarNinetySevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyEightYearTopTypeLogic.calendarNinetyEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarNinetyNineYearTopTypeLogic.calendarNinetyNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredYearTopTypeLogic.calendarHundredYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredOneYearTopTypeLogic.calendarHundredOneYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredTwoYearTopTypeLogic.calendarHundredTwoYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredThreeYearTopTypeLogic.calendarHundredThreeYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredFourYearTopTypeLogic.calendarHundredFourYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredFiveYearTopTypeLogic.calendarHundredFiveYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredSixYearTopTypeLogic.calendarHundredSixYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredSevenYearTopTypeLogic.calendarHundredSevenYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredEightYearTopTypeLogic.calendarHundredEightYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "") +
                    (GoogleHealthRawCalendarHundredNineYearTopTypeLogic.calendarHundredNineYearTopTypeText(result.build, windowDates)?.let { " · $it" } ?: "")
                if (result.truncated) {
                    "$base · lettura troncata al tetto pagine: dati oltre il tetto non letti"
                } else {
                    base
                }
            } else {
                result.summary
            }
            ghRawRunning = false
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
            statuses = hcStatuses + GoogleHealthImport.status(ghServerConfigured, googleHealthOauthConsentGranted),
            hcStatusText = hcStatusText,
            hcSummary = hcSummary,
            hcRunning = hcRunning,
            ghStatusText = GoogleHealthImport.statusText(ghServerConfigured, googleHealthOauthConsentGranted),
            ghSummary = ghSummary,
            ghRunning = ghRunning,
            // Passi 248-250: esito dell'ultimo giro grezzi se presente;
            // altrimenti readiness sulla config reale cablata in app
            // (chiave assente, o presente ma RLS senza percorso dedicato).
            ghRawText = ghRawResultText
                ?: GoogleHealthRawTransport.readinessText(googleHealthRawConfig),
            ghRawRunning = ghRawRunning,
            // Passo 254: l'etichetta dichiara la finestra del prossimo giro.
            ghRawImportLabel = GoogleHealthRawRefetchWindow.importLabel(ghRawLastBuild),
            hcCanRequestPermissions = availability != null &&
                HealthConnectPermissionRequest.canRequest(availability, hcMissing),
            hcRequestText = availability?.let {
                HealthConnectPermissionRequest.requestText(it, hcMissing)
            },
        )
    }
}
