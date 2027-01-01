package it.evoluzione.evo4.ui.evoluzione

import androidx.lifecycle.ViewModel
import it.evoluzione.evo4.data.remote.RefreshRequestLogic
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.googlehealth.GoogleHealthFetchOutcome
import it.evoluzione.evo4.data.googlehealth.GoogleHealthImport
import it.evoluzione.evo4.data.googlehealth.GoogleHealthMappingResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawAuthBridge
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistory
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawFailureHistoryLogic
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadPolicy
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadResult
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadState
import it.evoluzione.evo4.data.googlehealth.RawReadGateInput
import it.evoluzione.evo4.data.googlehealth.RawReadRoundTrip
import it.evoluzione.evo4.data.googlehealth.buildRawReadGate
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
import it.evoluzione.evo4.data.googlehealth.GoogleHealthRawRealWindowSummaryLogic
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
    /**
     * Consenso OAuth Google di Nicola (passo 415): VERIFICATO il
     * 2026-12-22 (concesso da lui, fetcher server ha letto dati veri);
     * il default e' la costante verificata in GoogleHealthImport, non
     * piu' un false stantio che dichiarava «intervento di Nicola»
     * per un intervento gia' avvenuto.
     */
    private val googleHealthOauthConsentGranted: Boolean = GoogleHealthImport.OAUTH_CONSENT_VERIFIED,
    /**
     * Fetcher server Google Health lato app: null = nessun import
     * diretto da app (il fetcher reale vive lato server, Edge
     * Function Supabase: vedi [googleHealthServerFetcherVerified]).
     * L'import diretto resta disattivato senza lambda; lo stato
     * «collegata» della fonte viene dai fatti server verificati,
     * mai da questa lambda.
     */
    private val googleHealthFetcher: (suspend (List<String>) -> GoogleHealthFetchOutcome)? = null,
    /**
     * Fetcher server verificato lato backend (passo 415): default =
     * costante verificata in GoogleHealthImport (Edge Function ACTIVE
     * + webhook ACTIVE + prima lettura reale, 2026-12-22). Dice che
     * il fetcher esiste e ha letto; la freschezza dei dati la
     * dichiara solo il giro grezzi reale.
     */
    private val googleHealthServerFetcherVerified: Boolean = GoogleHealthImport.SERVER_FETCHER_VERIFIED,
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
    /**
     * Ponte sessione Auth -> lettore grezzi (passo 353): provider
     * valutato A OGNI giro, cosi' il lettore usa il token della
     * sessione di accesso CORRENTE (salvata da Account dopo il login),
     * non quello — assente — al momento della creazione del ViewModel.
     * Null = solo lettore/config fissi sopra (test host e default).
     */
    private val googleHealthRawReaderProvider: (() -> (suspend (List<String>) -> GoogleHealthRawReadResult)?)? = null,
    private val googleHealthRawConfigProvider: (() -> GoogleHealthRawReadConfig)? = null,
    /**
     * Lettore grezzi con RIPRESA (passo 418): come il lettore
     * ordinario ma accetta l'esito parziale conservato dal custode
     * (passi 416/417) e parte dalla pagina del fallimento. Null =
     * nessuna ripresa cablata: i giri partono sempre da zero,
     * comportamento storico invariato.
     */
    private val googleHealthRawResumeReader: (suspend (List<String>, GoogleHealthRawReadResult?) -> GoogleHealthRawReadResult)? = null,
    private val googleHealthRawResumeReaderProvider: (() -> (suspend (List<String>, GoogleHealthRawReadResult?) -> GoogleHealthRawReadResult)?)? = null,
    /**
     * Derivazioni checklist INC-01/INC-10 (passo 384): provider
     * valutati a ogni refresh sugli stati REALI delle schermate
     * Aggiornamenti/Allegati (canale OTA, coda allegati). Null =
     * nessun fornitore cablato: evidenze assenti col testo
     * generico del passo 383, mai presunte.
     */
    private val otaChecklistProvider: (() -> ChecklistDerivation?)? = null,
    private val attachmentChecklistProvider: (() -> ChecklistDerivation?)? = null,
    /**
     * Derivazioni checklist INC-03/INC-04 (passo 385): provider
     * valutati a ogni refresh sugli stati REALI delle schermate
     * Backup/Storici. Null = ripiego 383 sui giorni locali.
     */
    private val backupChecklistProvider: (() -> ChecklistDerivation?)? = null,
    private val storiciChecklistProvider: (() -> ChecklistDerivation?)? = null,
    /**
     * Lotto 700 (E45 residuo c): profilo per il presunto del motore
     * energia nel dettaglio analisi del mattino (passo 471), stessa
     * fonte di Home/Diario/Andamento (prefs impostazioni in
     * MainActivity). Null = energia NON calcolabile onesta.
     */
    private val morningProfileProvider: (() -> it.evoluzione.evo4.ui.impostazioni.EvoSettings?)? = null,
    /**
     * Persistenza storico fallimenti grezzi (passo 399): loader/saver
     * opzionali sul testo serializzato (in app: SharedPreferences da
     * MainActivity). Null = solo memoria di sessione, comportamento
     * storico invariato. Il caricamento avviene una sola volta, al
     * primo refresh o giro; un ripristino non vuoto e' dichiarato in
     * vista come provenienza, mai spacciato per sessione corrente.
     */
    private val rawFailureHistoryLoader: (() -> String?)? = null,
    private val rawFailureHistorySaver: ((String) -> Unit)? = null,
    /**
     * Persistenza della RIPRESA grezzi (passo 419): loader/saver
     * opzionali per slot (breve/storico) sul record serializzato del
     * parziale (in app: SharedPreferences da MainActivity). Null =
     * ripresa solo in memoria, comportamento del passo 418. Il
     * caricamento avviene una sola volta per giro, al primo round;
     * un record guasto o di un'altra finestra non riprende nulla.
     */
    private val rawResumeLoader: ((String) -> String?)? = null,
    private val rawResumeSaver: ((String, String?) -> Unit)? = null,
    /** Passo 423: persistenza dell'ESITO della ripresa (stesso schema del passo 419). */
    private val rawResumeOutcomeLoader: ((String) -> String?)? = null,
    private val rawResumeOutcomeSaver: ((String, String?) -> Unit)? = null,
    /**
     * Lotto 1000 (E129): persistenza delle marche ultimo-aggiornamento
     * (combinata/Google/Zepp, record DirectRefreshLogic): loader/saver
     * opzionali (in app: SharedPreferences da MainActivity). Null =
     * marche solo di sessione, comportamento dei lotti 923/977.
     */
    private val sourceMarksLoader: (() -> String?)? = null,
    private val sourceMarksSaver: ((String?) -> Unit)? = null,
    /**
     * Segnalino «Aggiorna» on-demand su Neon (lotto 497): client del
     * canale refresh_requests, valutato a ogni tocco (la config porta
     * il JWT della sessione CORRENTE). Null = canale non cablato:
     * lo stato dichiara NOT_CONFIGURED come al passo 479, mai un
     * REGISTERED presunto. Il sender gira fuori dal thread principale
     * (chiamata HTTP bloccante) dentro manualRefresh.
     */
    private val refreshSignalSender: (() -> it.evoluzione.evo4.data.remote.RefreshSignalSendResult)? = null,
    /** Lotto 497: rilettura dello stato della propria richiesta (pending -> done/failed) a ogni refresh. */
    private val refreshSignalStatusReader: ((Long) -> it.evoluzione.evo4.data.remote.RefreshRequestRecord?)? = null,
    /**
     * Lotto 837 (Aggiorna DIRETTO, decisione Nicola 2026-12-28 10:23):
     * caller del canale diretto POST /aggiorna-ora sul Worker
     * evo-canale (lotto 836). Se cablato, manualRefresh gira il giro
     * diretto con polling bounded e il segnalino 497 resta solo il
     * ripiego dei contesti non cablati. Null = percorso storico.
     */
    private val directRefreshCaller: (() -> it.evoluzione.evo4.data.remote.DirectRefreshCall)? = null,
    /**
     * Lotto 839 (E79 «Collega chat pasti»): caller di delega di
     * sessione verso POST /diario/delega sul Worker evo-canale
     * (lotto 838). Null = canale non cablato: il tasto dichiara
     * NON cablato, mai un collegamento presunto.
     */
    private val mealDelegateCaller: (() -> it.evoluzione.evo4.data.remote.MealDelegateCall)? = null,
    /**
     * Invio schede/sedute verso Neon (lotti 499/500): provider che legge
     * schede/sedute locali e le invia con verifica conteggi. Null = non
     * cablato: nessuna dichiarazione di invio. Gira in manualRefresh
     * fuori dal thread principale, come il segnalino 497.
     */
    private val workoutSyncPusher: (suspend () -> it.evoluzione.evo4.data.sync.WorkoutSyncResult)? = null,
    /**
     * Ripristino schede/sedute da Neon (lotto 503): provider che scarica
     * le 6 tabelle e importa in locale solo gli id assenti. Gira in
     * manualRefresh SOLO dopo un invio completo o con locale vuoto
     * (WorkoutPullLogic.pullAllowed): mai sopra un invio parziale.
     */
    private val workoutPuller: (suspend () -> it.evoluzione.evo4.data.sync.WorkoutPullResult)? = null,
    /**
     * Propagazione cancellazioni schede/sedute verso Neon (lotto 505):
     * provider che rilegge l'istantanea server e cancella le righe
     * assenti in locale. Gira in manualRefresh SOLO dopo un invio
     * completo (WorkoutDeleteLogic.deletionAllowed) e PRIMA del
     * ripristino: se il ripristino girasse prima, reimporterebbe le
     * righe cancellate sul telefono. Locale vuoto = blocco lato client.
     */
    private val workoutDeleter: (suspend () -> it.evoluzione.evo4.data.sync.WorkoutDeleteResult)? = null,
    /**
     * Propagazione cancellazioni pasti verso Neon (lotto 918, E102):
     * gira in manualRefresh DOPO le cancellazioni sedute e PRIMA del
     * ripristino/sync pasti, che altrimenti reimporterebbe i pasti
     * cancellati in app. Esito onesto appeso al testo di stato.
     */
    private val mealDeleter: (suspend () -> it.evoluzione.evo4.data.sync.MealDeleteResult)? = null,
    /**
     * Lotto 510 (correzione innesco storico corpo): callback di fine
     * giro «Aggiorna» — in app ricarica la Home, cosi' i valori dello
     * storico appena scaricati compaiono senza gesti di Nicola.
     * Null = nessun ascoltatore (test host e default).
     */
    private val onManualRefreshCompleted: (() -> Unit)? = null,
    /**
     * Lotto 927 (A8/T6-42): marca dell'ultimo giro di aggiornamento
     * completato su questo dispositivo (millis), persistita dal
     * chiamante (in app: prefs Diagnostica) e letta dalla Diagnostica
     * come «ultimo aggiornamento» — sostituisce la data del watermark
     * change_log, che e' la data dell'ultima modifica lato server e
     * restava ferma al 2026-12-21 con giri quotidiani riusciti.
     * Null = nessuna persistenza cablata (test host e default).
     */
    private val onSyncApplied: ((Long) -> Unit)? = null,
) : ViewModel() {

    /**
     * Custodi della ripresa (passo 418): uno per giro, perche'
     * breve e storico hanno finestre diverse. Conservano l'ultimo
     * esito parziale coerente (passo 416) SOLO per la sua finestra:
     * il giro successivo sulla stessa finestra riprende dalla
     * pagina del fallimento; su finestra diversa o dopo un giro
     * non parziale nessuna ripresa e' tentata ne' presunta.
     */
    private val ghRawShortResumeHolder = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder()
    private val ghRawHistoryResumeHolder = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder()

    /**
     * Esegue un giro grezzi con la ripresa del passo 418: se il
     * custode ha un candidato per QUESTA finestra e il lettore con
     * ripresa e' cablato, il giro parte dalla pagina del
     * fallimento; altrimenti giro ordinario da zero. L'esito (anche
     * l'eccezione guardata del chiamante) va registrato dal
     * chiamante nel custode.
     */
    /** Passo 419: ripristino una-tantum del parziale persistito, per slot di giro. */
    private var ghRawResumeRestoredShort: Boolean = false
    private var ghRawResumeRestoredHistory: Boolean = false

    private fun ensureRawResumeRestored(
        holder: it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder,
        slot: String,
        nowEpochMillis: Long,
    ) {
        val already = if (slot == it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY) {
            ghRawResumeRestoredHistory
        } else {
            ghRawResumeRestoredShort
        }
        if (already) return
        if (slot == it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY) {
            ghRawResumeRestoredHistory = true
        } else {
            ghRawResumeRestoredShort = true
        }
        // Passo 423: al primo giro per slot, l'esito persistito torna
        // visibile se in questa sessione non ce n'e' ancora uno.
        // Passo 436: il ripristino dentro il giro segue le stesse
        // regole dell'apertura (passi 425/426) su ENTRAMBI gli slot:
        // il fresco vince sullo stantio anche se lo stantio e' dello
        // slot del giro, e l'esito fresco dell'altro slot non sparisce
        // se lo slot del giro non ha un record.
        rawResumeOutcomeLoader?.let { loader ->
            runCatching {
                val store = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
                val shortRec = store.parseOutcomeRecord(loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT))
                val historyRec = store.parseOutcomeRecord(loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY))
                // Passo 442: il ripristino dentro il giro passa dal
                // fascio con guardia di sessione: se un giro ha gia'
                // toccato la sessione (anche fissando un esito null),
                // il persistito non resuscita primario, secondario
                // ne' nota di stantio — come all'apertura (passo 424).
                // Passo 437: dentro il giro si dichiarano anche
                // l'esito secondario dello slot breve (434) e la
                // nota di stantio dello slot storico (435), che
                // finora si calcolavano solo all'apertura.
                // Passo 453: primario e compagni hanno guardie
                // separate, come all'apertura (passi 424/434/435):
                // il primario si assegna solo se assente, e i
                // compagni si calcolano con la loro funzione pura
                // anche quando il primario e' gia' presente — non
                // piu' ostaggio della guardia sul primario.
                // Passo 458: primario e compagni passano da UN'UNICA
                // scelta pura outcomeRestoreBundleInRound con UN solo
                // istante campionato: prima le due chiamate separate
                // (fascio 442 per il primario, compagni 453)
                // campionavano System.currentTimeMillis() due volte e
                // sul confine di stantio potevano divergere. Ogni
                // valore si assegna solo se assente (guardie 453).
                // Passo 463: l'istante NON si campiona qui: e'
                // nowEpochMillis, l'istante unico del giro passato
                // da runRawRound (passo 462 esteso al ripristino
                // in-giro) — prima questo fascio e il restoreFrom
                // sotto campionavano due istanti propri, prima
                // ancora dell'istante del giro, e sul confine di
                // stantio potevano divergere dalle altre decisioni
                // di ripresa dello stesso giro.
                val bundle = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore.outcomeRestoreBundleInRound(
                    sessionTouched = ghRawResumeOutcomeSessionTouched,
                    shortText = shortRec?.text,
                    shortEpochMillis = shortRec?.createdEpochMillis ?: 0,
                    historyText = historyRec?.text,
                    historyEpochMillis = historyRec?.createdEpochMillis ?: 0,
                    nowEpochMillis = nowEpochMillis,
                )
                if (ghRawResumeOutcomeText == null && bundle.primary != null) ghRawResumeOutcomeText = bundle.primary
                if (ghRawResumeSecondaryOutcomeText == null) {
                    ghRawResumeSecondaryOutcomeText = bundle.secondary
                }
                if (ghRawResumeStaleHistoryNoteText == null) {
                    ghRawResumeStaleHistoryNoteText = bundle.staleHistoryNote
                }
            }
        }
        if (holder.hasStoredPartial()) return
        val loader = rawResumeLoader ?: return
        // Un record guasto non riprende nulla (restoreFrom lo rifiuta);
        // passo 420: nemmeno un record stantio (oltre 7 giorni) riprende.
        // Passo 463: anche il ripristino del custode usa
        // l'istante unico del giro (nowEpochMillis), non un
        // istante proprio: vedi il commento al passo 458 sopra.
        runCatching { holder.restoreFrom(loader(slot), nowEpochMillis) }
    }

    /** Passo 419: registra l'esito nel custode e persiste il record di ripresa (null = cancellato). */
    private fun recordRawResume(
        holder: it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder,
        slot: String,
        result: GoogleHealthRawReadResult,
        dates: List<String>,
        savedEpochMillis: Long,
    ) {
        holder.record(result, dates)
        // Passo 420: il record porta l'istante di salvataggio, cosi' al
        // ripristino la sua eta' e' dichiarabile e lo stantio rifiutabile.
        // Passo 466: l'istante e' quello UNICO del giro
        // (roundNowEpochMillis, campionato dal chiamante prima del
        // giro e passato anche a runRawRound e a recordRawRoundTrip):
        // i tre record persistiti dello stesso giro (ripresa, esito,
        // storico fallimenti) portano lo stesso istante, mai tre
        // campionature separate che sul confine di stantio
        // (7 giorni) possono divergere al ripristino.
        rawResumeSaver?.let { saver -> runCatching { saver(slot, holder.exportRecord(savedEpochMillis)) } }
    }

    private suspend fun runRawRound(
        reader: suspend (List<String>) -> GoogleHealthRawReadResult,
        holder: it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeHolder,
        dates: List<String>,
        slot: String = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT,
        roundNowEpochMillis: Long = System.currentTimeMillis(),
    ): GoogleHealthRawReadResult {
        // Passo 449: origine dei compagni esito — valori presenti
        // PRIMA del ripristino in-giro, per distinguere a fine
        // giro i compagni assegnati dentro QUESTO giro dal
        // fascio del passo 437 (via ensureRawResumeRestored) da
        // quelli ripristinati prima (superati dalla regola 445).
        val secondaryOutcomeBeforeRound = ghRawResumeSecondaryOutcomeText
        val staleHistoryNoteBeforeRound = ghRawResumeStaleHistoryNoteText
        // Passo 463: l'istante unico del giro si campiona QUI, in
        // testa al giro, PRIMA del ripristino in-giro: il passo 462
        // lo campionava dopo ensureRawResumeRestored, che dentro
        // di se' campionava due istanti propri (fascio esiti 458
        // e restoreFrom del custode) — sul confine di stantio il
        // ripristino in-giro poteva divergere dalle decisioni del
        // fascio custode (461) e del fascio avvisi (459) dello
        // stesso giro. Ora roundNowEpochMillis vale per TUTTE le
        // decisioni di ripresa del giro, ripristino incluso.
        // Passo 466: roundNowEpochMillis NON si campiona piu' qui:
        // e' il parametro passato dal chiamante, che lo campiona
        // una sola volta prima del giro e lo riusa per i record
        // persistiti del giro (recordRawResume e recordRawRoundTrip),
        // cosi' decisioni in-giro e istanti persistiti coincidono.
        ensureRawResumeRestored(holder, slot, roundNowEpochMillis)
        // Passo 421: l'avviso di ripresa si calcola PRIMA del candidato
        // (che puo' svuotare il custode per stantio): la decisione del
        // passo 420 diventa cosi' visibile in schermata, mai silenziosa.
        // Passo 461: avviso (421) e candidato (420) dello stesso
        // parziale passano dal fascio unico noticeAndCandidateFor
        // con UN solo istante campionato: prima erano due chiamate
        // con due istanti diversi e sul confine di stantio potevano
        // divergere (avviso riprendibile / candidato scartato, o
        // viceversa). Il candidato del fascio si usa sotto, al posto
        // della seconda chiamata.
        // Passo 462: l'istante del giro si campiona UNA sola volta
        // e vale per TUTTE le decisioni di ripresa del giro:
        // anche il fascio avvisi in-giro del passo 459, che prima
        // campionava un secondo System.currentTimeMillis() nel suo
        // ramo, riceve lo stesso istante — sul confine di stantio
        // (7 giorni) il fascio custode (461) e il fascio avvisi
        // in-giro (459) non possono piu' divergere sullo stesso
        // parziale nella stessa riga (es. candidato valido dal
        // custode e avvisi persistiti dichiarati stantii, o
        // viceversa).
        // Passo 463: l'istante e' roundNowEpochMillis, campionato
        // in testa al giro prima del ripristino in-giro (vedi
        // sopra), non qui: nessuna seconda campionatura.
        val noticeAndCandidate = holder.noticeAndCandidateFor(dates, roundNowEpochMillis)
        val currentNotice = noticeAndCandidate.notice
        // Passo 452: il primario PRE-giro (es. ripristinato
        // all'apertura, passo 432) si cattura PRIMA di ogni
        // sovrascrittura: se il custode del giro e' muto e il
        // fascio non viene calcolato (guardia sui compagni
        // gia' completi), il primario pre-giro non deve
        // sparire in silenzio — la scelta e' nella logica
        // pura primaryNoticeInRound, applicata sotto.
        val preRoundNoticeText = ghRawResumeNoticeText
        var inRoundBundleComputed = false
        var inRoundBundlePrimary: String? = null
        // Passo 438: dentro il giro l'avviso non viene piu' dal solo
        // custode dello slot del giro. Se quel custode non dichiara
        // nulla, l'avviso persistito dell'altro slot (parziale in
        // attesa o scarto dichiarato, passi 432/421) torna come
        // primario via noticeInRound; nei giri dello slot storico,
        // con avvisi su entrambi gli slot, anche l'avviso secondario
        // dello slot breve (passo 433) si dichiara via
        // secondaryNoticeInRound. Le finestre sono quelle reali:
        // la finestra del giro per il suo slot, le finestre
        // standard (refetch breve / storica del ponte auth) per
        // l'altro slot, come al ripristino all'apertura (432).
        // Passo 448: origine dei compagni avvisi — valori presenti
        // PRIMA del fascio in-giro, per distinguere a fine giro i
        // compagni assegnati dentro QUESTO giro (passo 440) da
        // quelli ripristinati prima (superati dalla regola 445).
        val secondaryNoticeBeforeRound = ghRawResumeSecondaryNoticeText
        val historyNoticeBeforeRound = ghRawResumeHistoryNoticeText
        if (currentNotice == null || ghRawResumeSecondaryNoticeText == null || ghRawResumeHistoryNoticeText == null) {
            rawResumeLoader?.let { loader ->
                runCatching {
                    val todayIso = LocalDate.now().toString()
                    val isHistory = slot == it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY
                    val shortDates = if (isHistory) {
                        GoogleHealthRawRefetchWindow.windowDates(todayIso, ghRawLastBuild)
                    } else {
                        dates
                    }
                    val historyDates = if (isHistory) {
                        dates
                    } else {
                        GoogleHealthRawAuthBridge.historyWindowDates(todayIso)
                    }
                    // Passo 443: primario, secondario e storico dentro
                    // il giro passano dal fascio con guardia di
                    // sessione: se un giro ha gia' toccato la sessione,
                    // i record persistiti non resuscitano nessun avviso
                    // superato — come all'apertura (passo 432) e come
                    // gli esiti (passo 442).
                    // Passo 444: il fascio e' consapevole dello slot
                    // del giro: restituisce SOLO cio' che questo giro
                    // deve assegnare (primario solo col custode vuoto,
                    // secondario breve nei giri storici o nei brevi
                    // col custode vuoto — passo 440 —, storico
                    // etichettato solo nei giri brevi col primario del
                    // custode — passi 439/441), mai valori da ignorare
                    // a memoria come col fascio 443.
                    // Passo 450: il fascio distingue i due custodi —
                    // la soppressione del primario dipende dal custode
                    // DEL GIRO (currentNotice), la dedup dello storico
                    // e il secondario breve dal custode BREVE, non
                    // confuso col custode del giro come col passo 444.
                    // Passo 451: nei giri dello slot STORICO il
                    // fascio non dipende dal flag del custode breve
                    // (secondario breve sempre, storico etichettato
                    // mai): la funzione dedicata non lo chiede e il
                    // custode breve live — ripristinato solo se un
                    // giro breve e' gia' partito — non viene piu'
                    // interrogato per un valore che non decide nulla.
                    // Nei giri brevi resta il fascio 450, dove il
                    // custode del giro E' quello breve e i due flag
                    // coincidono con currentNotice.
                    // Passo 459: primario, secondario e storico
                    // dentro il giro passano da UN'UNICA scelta
                    // pura noticeRestoreBundleInRound con UN solo
                    // istante campionato e la scelta di slot
                    // DENTRO la funzione: prima il ViewModel
                    // sceglieva tra due chiamate separate (451 nei
                    // giri storici, 450 nei giri brevi), ognuna col
                    // suo istante campionato nel ramo.
                    // Passo 462: l'istante NON si campiona qui: e'
                    // roundNowEpochMillis, lo stesso istante unico
                    // del giro gia' usato dal fascio custode (461)
                    // sopra — un solo orologio per tutte le
                    // decisioni di ripresa del giro.
                    val noticeBundle = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore.noticeRestoreBundleInRound(
                        sessionTouched = ghRawResumeOutcomeSessionTouched,
                        isHistory = isHistory,
                        roundHolderNoticePresent = currentNotice != null,
                        shortRaw = loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT),
                        historyRaw = loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY),
                        shortDates = shortDates,
                        historyDates = historyDates,
                        nowEpochMillis = roundNowEpochMillis,
                    )
                    // Passo 452: il primario del fascio si
                    // registra, non si assegna qui: l'assegnazione
                    // passa da primaryNoticeInRound sotto, che
                    // distingue fascio calcolato da fascio saltato.
                    inRoundBundleComputed = true
                    inRoundBundlePrimary = noticeBundle.primary
                    if (ghRawResumeSecondaryNoticeText == null) {
                        ghRawResumeSecondaryNoticeText = noticeBundle.secondary
                    }
                    if (ghRawResumeHistoryNoticeText == null) {
                        ghRawResumeHistoryNoticeText = noticeBundle.history
                    }
                }
            }
        }
        // Passo 452: primario del giro dalla logica pura —
        // custode che dichiara vince, fascio calcolato vale
        // (anche null, assenza dichiarata sulle finestre del
        // giro), fascio saltato = il primario pre-giro resta,
        // mai cancellato in silenzio coi compagni in riga.
        ghRawResumeNoticeText =
            it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore.primaryNoticeInRound(
                preRoundNotice = preRoundNoticeText,
                holderNotice = currentNotice,
                bundleComputed = inRoundBundleComputed,
                bundlePrimary = inRoundBundlePrimary,
            )
        // Passo 420: candidato con controllo di stantio sull'orologio reale.
        // Passo 461: il candidato e' quello del fascio unico sopra
        // (stesso istante dell'avviso), non una seconda chiamata.
        val candidate = noticeAndCandidate.candidate
        val resumeReader = if (candidate != null) resolveProviderOrFallback(googleHealthRawResumeReaderProvider, googleHealthRawResumeReader) else null
        val roundResult = if (resumeReader != null && candidate != null) {
            resumeReader(dates, candidate)
        } else {
            reader(dates)
        }
        // Passo 422: l'ESITO della ripresa si dichiara dopo il giro —
        // completata, di nuovo parziale o fallita senza progresso —
        // mai dedotto dal solo avviso pre-giro del passo 421.
        ghRawResumeOutcomeText = if (resumeReader != null) {
            it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcome.outcomeFor(candidate, roundResult)
        } else {
            null
        }
        // Passo 424: da questo giro in poi l'esito e' quello della
        // sessione corrente (anche null): il ripristino all'apertura
        // non deve mai resuscitare il record persistito.
        ghRawResumeOutcomeSessionTouched = true
        // Passo 423: l'esito dichiarato si PERSISTE per slot, cosi'
        // sopravvive alla chiusura dell'app; nessun esito = record
        // cancellato, mai un esito stantio di un giro precedente.
        rawResumeOutcomeSaver?.let { saver ->
            runCatching {
                // Passo 466: istante unico del giro, non una
                // campionatura propria: il record esito dello
                // stesso giro porta lo stesso istante del record
                // di ripresa (recordRawResume) e dello storico
                // fallimenti (recordRawRoundTrip).
                saver(slot, it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore.serializeOutcome(candidate, roundResult, roundNowEpochMillis))
            }
        }
        // Passo 445: a fine giro i compagni persistiti DELLO SLOT
        // del giro sono superati dal giro stesso e non restano in
        // riga come attuali (esito secondario breve e nota di
        // stantio storico per gli esiti; avviso secondario breve
        // e avviso storico etichettato per gli avvisi); i compagni
        // dell'ALTRO slot restano validi, il giro non li tocca.
        val isHistoryRound = slot == it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY
        // Passo 449: i compagni esito assegnati dentro QUESTO
        // giro dal ripristino in-giro (passo 437) non sono
        // compagni persistiti superati: restano. Per i
        // preesistenti vale la regola 445.
        val outcomeCompanions = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore.companionsAfterRoundInRoundAware(
            isHistory = isHistoryRound,
            secondary = ghRawResumeSecondaryOutcomeText,
            staleHistoryNote = ghRawResumeStaleHistoryNoteText,
            secondaryAssignedInRound = secondaryOutcomeBeforeRound == null && ghRawResumeSecondaryOutcomeText != null,
            staleHistoryAssignedInRound = staleHistoryNoteBeforeRound == null && ghRawResumeStaleHistoryNoteText != null,
        )
        ghRawResumeSecondaryOutcomeText = outcomeCompanions.secondary
        ghRawResumeStaleHistoryNoteText = outcomeCompanions.staleHistoryNote
        // Passo 448: i compagni assegnati dentro QUESTO giro dal
        // fascio 444 (es. secondario breve del passo 440 nei giri
        // brevi col custode vuoto) non sono compagni persistiti
        // superati: restano. Per i preesistenti vale la regola 445.
        val noticeCompanions = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore.companionsAfterRoundInRoundAware(
            isHistory = isHistoryRound,
            secondary = ghRawResumeSecondaryNoticeText,
            history = ghRawResumeHistoryNoticeText,
            secondaryAssignedInRound = secondaryNoticeBeforeRound == null && ghRawResumeSecondaryNoticeText != null,
            historyAssignedInRound = historyNoticeBeforeRound == null && ghRawResumeHistoryNoticeText != null,
        )
        ghRawResumeSecondaryNoticeText = noticeCompanions.secondary
        ghRawResumeHistoryNoticeText = noticeCompanions.history
        // Passo 446: se questo giro ha TENTATO la ripresa, l'avviso
        // primario pre-giro (passo 421) e' superato dall'esito del
        // giro (passo 422): non resta in riga con la pagina vecchia
        // accanto all'esito nuovo. Senza ripresa tentata l'avviso
        // del custode (scarto/stantio dichiarati) resta valido.
        // Passo 447: l'azzeramento del passo 446 vale solo per
        // l'avviso DELLO SLOT del giro (custode che dichiara):
        // se il primario viene dal ripiego cross-slot (passo
        // 438, custode del giro vuoto), e' l'avviso dell'altro
        // slot e la ripresa tentata in questo giro non lo
        // supera — resta in riga.
        ghRawResumeNoticeText =
            it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore.primaryNoticeAfterRoundForSlot(
                resumeAttempted = resumeReader != null,
                preRoundNoticeFromRoundSlot = currentNotice != null,
                preRoundNotice = ghRawResumeNoticeText,
            )
        return roundResult
    }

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
    /** Passo 479: stato onesto del tasto «Aggiorna» entrambi i canali (ManualRefreshLogic). */
    private var manualRefreshText: String? = null
    private var manualRefreshRunning: Boolean = false
    /** Lotto 839 (E79): stato onesto della delega «Collega chat pasti» in questa sessione. */
    private var mealDelegateText: String? = null
    private var mealDelegateRunning: Boolean = false
    /** Lotto 923 (A4/T6-39): orario dell'ultimo aggiornamento tenuto in sessione, come manualRefreshText: senza il campo VM la ricostruzione di stato in refresh() lo azzerava appena impostato dal giro diretto. */
    private var lastSourceUpdateText: String? = null
    /** Lotto 977 (scheda n. 32): marche per canale dell'ultimo giro diretto, tenute in sessione come lastSourceUpdateText (schema 923); un giro senza marca per un canale non cancella l'ultima nota di quel canale. */
    private var googleLastUpdateText: String? = null
    private var zeppLastUpdateText: String? = null
    /** Lotto 1000 (E129): ripristino marche persistite tentato una sola volta; la sessione vince sul persistito. */
    private var sourceMarksRestored: Boolean = false
    private var manualRefreshRequestedAtIso: String? = null
    /** Lotto 497: id dell'ultima richiesta on-demand registrata in questa sessione (per la rilettura di stato). */
    private var manualRefreshRequestId: Long? = null
    /** Lotto 598: attesa attiva della richiesta on-demand in corso (una sola). */
    private var refreshWaitRunning: Boolean = false
    /** Lotto 598: aggiornamento all'apertura gia' eseguito in questa sessione. */
    private var openRefreshDone: Boolean = false
    private var ghRawResultText: String? = null
    /** Passo 421: avviso di ripresa grezzi dichiarato in schermata (null = nessun parziale). */
    private var ghRawResumeNoticeText: String? = null
    /** Passo 422: esito della ripresa grezzi dichiarato in schermata (null = nessuna ripresa tentata). */
    private var ghRawResumeOutcomeText: String? = null
    /** Passo 424: ripristino all'apertura dell'esito persistito (423) gia' tentato in questa sessione. */
    private var ghRawResumeOutcomeRestoredAtOpen: Boolean = false
    /** Passo 424: un giro di questa sessione ha gia' fissato/cancellato l'esito: il persistito non resuscita. */
    private var ghRawResumeOutcomeSessionTouched: Boolean = false
    /** Passo 432: ripristino all'apertura dell'avviso di ripresa persistito gia' tentato in questa sessione. */
    private var ghRawResumeNoticeRestoredAtOpen: Boolean = false
    /** Passo 433: avviso secondario (slot breve) all'apertura, quando entrambi gli slot portano un avviso. */
    private var ghRawResumeSecondaryNoticeText: String? = null
    /** Passo 434: esito secondario (slot breve) all'apertura, quando entrambi gli slot portano un esito. */
    private var ghRawResumeSecondaryOutcomeText: String? = null
    /** Passo 435: nota di stantio dello slot storico all'apertura, quando il primario e' il breve fresco. */
    private var ghRawResumeStaleHistoryNoteText: String? = null
    /** Passo 439: avviso dello slot storico nei giri dello slot breve, quando entrambi gli slot portano un avviso. */
    private var ghRawResumeHistoryNoticeText: String? = null

    /**
     * Passo 424: all'apertura di Evoluzione (refresh) l'esito di
     * ripresa persistito dal passo 423 torna visibile SENZA dover
     * lanciare un giro: prima del 424 si ripristinava solo dentro
     * il primo giro della sessione. La scelta tra i due slot e la
     * precedenza della sessione sono nella logica pura
     * GoogleHealthRawResumeOutcomeRestore; i record guasti sono
     * gia' null dopo il parse del passo 423.
     */
    private fun ensureRawResumeOutcomeRestoredAtOpen(nowEpochMillis: Long) {
        if (ghRawResumeOutcomeRestoredAtOpen) return
        ghRawResumeOutcomeRestoredAtOpen = true
        if (ghRawResumeOutcomeSessionTouched) return
        val loader = rawResumeOutcomeLoader ?: return
        runCatching {
            val shortRec = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
                .parseOutcomeRecord(loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT))
            val historyRec = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeStore
                .parseOutcomeRecord(loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY))
            // Passo 425: all'apertura vale la scelta con scadenza onesta:
            // uno slot stantio non si mostra come attuale, lo stantio si dichiara.
            // Passo 426: l'esito scelto porta l'ETA' dichiarata se l'istante e' noto.
            // Passo 434: con esiti su entrambi gli slot, anche quello
            // dello slot breve (non vincitore ai passi 424-426) si dichiara.
            // Passo 435: con breve fresco e storico STANTIO, il
            // primario (425) mostra il breve e lo stantio dello
            // storico va dichiarato, non scartato in silenzio.
            // Passo 455: i due compagni passano dalla loro funzione
            // pura unica outcomeCompanionsAtOpen (speculare al
            // passo 454 per gli avvisi), con guardie separate:
            // ogni compagno si assegna solo se assente.
            // Passo 456: primario e compagni passano da UN'UNICA
            // scelta pura outcomeBundleAtOpen con UN solo istante
            // campionato: prima le due chiamate separate
            // campionavano System.currentTimeMillis() due volte e
            // sul confine di stantio potevano divergere.
            // Passo 464: l'istante NON si campiona qui: e'
            // nowEpochMillis, l'istante unico dell'apertura
            // passato da refresh e condiviso col ripristino
            // avvisi (passo 457) — prima i due ripristini
            // all'apertura campionavano due istanti propri e sul
            // confine di stantio (7 giorni) potevano divergere
            // nella stessa schermata (esito mostrato fresco con
            // avviso dichiarato stantio, o viceversa).
            val bundle =
                it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeOutcomeRestore.outcomeBundleAtOpen(
                    sessionTouched = ghRawResumeOutcomeSessionTouched,
                    sessionText = ghRawResumeOutcomeText,
                    shortText = shortRec?.text,
                    shortEpochMillis = shortRec?.createdEpochMillis ?: 0,
                    historyText = historyRec?.text,
                    historyEpochMillis = historyRec?.createdEpochMillis ?: 0,
                    nowEpochMillis = nowEpochMillis,
                )
            if (bundle.primary != null && ghRawResumeOutcomeText == null) ghRawResumeOutcomeText = bundle.primary
            if (ghRawResumeSecondaryOutcomeText == null) {
                ghRawResumeSecondaryOutcomeText = bundle.secondary
            }
            if (ghRawResumeStaleHistoryNoteText == null) {
                ghRawResumeStaleHistoryNoteText = bundle.staleHistoryNote
            }
        }
    }

    /**
     * Passo 432: all'apertura di Evoluzione (refresh) anche
     * l'AVVISO di ripresa del passo 421 torna visibile SENZA dover
     * lanciare un giro: finora si calcolava solo dentro runRawRound,
     * quindi dopo un riavvio un parziale persistito (passo 419) in
     * attesa di ripresa non era dichiarato in schermata, mentre
     * l'esito persistito lo era gia' (passo 424). La scelta tra i
     * due slot e la precedenza della sessione sono nella logica
     * pura GoogleHealthRawResumeNoticeRestore; le finestre sono
     * quelle reali dei due giri (breve: finestra di refetch con
     * build di sessione, all'apertura nulla = base; storico:
     * finestra storica del ponte auth).
     */
    private fun ensureRawResumeNoticeRestoredAtOpen(today: LocalDate, nowEpochMillis: Long) {
        if (ghRawResumeNoticeRestoredAtOpen) return
        ghRawResumeNoticeRestoredAtOpen = true
        if (ghRawResumeOutcomeSessionTouched) return
        // Passo 454: nessun ritorno anticipato sul primario gia'
        // presente (speculare al passo 453 per gli esiti): primario
        // e compagno hanno guardie separate, come nel ripristino
        // esiti all'apertura (passi 434/435) — il primario si
        // assegna solo se assente, il compagno (passo 433) si
        // calcola con la sua funzione anche col primario presente.
        val loader = rawResumeLoader ?: return
        runCatching {
            // Passo 433: con avvisi su entrambi gli slot, anche quello
            // dello slot breve (non vincitore al passo 432) si dichiara.
            // Passo 454: il compagno passa dalla sua funzione pura,
            // indipendente dal primario (vedi sopra).
            // Passo 457: primario e compagno passano da UN'UNICA
            // scelta pura noticeBundleAtOpen con UN solo istante
            // campionato e i record caricati una sola volta:
            // prima le due chiamate separate campionavano
            // System.currentTimeMillis() due volte e sul confine
            // di stantio potevano divergere.
            // Passo 464: l'istante NON si campiona qui: e'
            // nowEpochMillis, l'istante unico dell'apertura
            // passato da refresh e condiviso col ripristino
            // esiti (passo 456) — vedi il commento al passo 464
            // in ensureRawResumeOutcomeRestoredAtOpen.
            val bundle =
                it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeNoticeRestore.noticeBundleAtOpen(
                    sessionTouched = ghRawResumeOutcomeSessionTouched,
                    shortRaw = loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT),
                    historyRaw = loader(it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY),
                    shortDates = GoogleHealthRawRefetchWindow.windowDates(today.toString(), ghRawLastBuild),
                    historyDates = GoogleHealthRawAuthBridge.historyWindowDates(today.toString()),
                    nowEpochMillis = nowEpochMillis,
                )
            if (bundle.primary != null && ghRawResumeNoticeText == null) ghRawResumeNoticeText = bundle.primary
            if (ghRawResumeSecondaryNoticeText == null) {
                ghRawResumeSecondaryNoticeText = bundle.secondary
            }
        }
    }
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

    /** Esito dell'ultimo giro grezzi per il cancello di lettura (passo 387): NONE finche' nessun giro e' stato tentato in sessione. */
    private var ghRawLastRoundTrip: RawReadRoundTrip =
        RawReadRoundTrip.NONE
    private var ghRawLastRoundTripRows: Int? = null
    private var ghRawLastRoundTripDetail: String? = null
    /** Storico giri grezzi FALLITI di questa sessione (passo 397): separato dallo storico OK del passo 254. */
    private var ghRawFailureHistory: GoogleHealthRawFailureHistory = GoogleHealthRawFailureHistory.EMPTY

    /** Aggregati reali dell'ultimo giro Health Connect (passo 380): alimentano il ponte freschezza. */
    private var hcLastAggregates: List<it.evoluzione.evo4.data.health.HcDayAggregate> = emptyList()

    /**
     * Letture reali per il ponte freschezza (passo 380): costruite
     * dalla logica pura [buildFreshnessAutoFeed] sugli esiti reali
     * dei giri di QUESTA sessione (aggregati HC dell'ultimo import
     * + fetched_at dell'ultimo giro grezzi OK). Nessun giro reale =
     * lista vuota: la schermata Freschezza resta sulle misure
     * dichiarate e lo dichiara, mai un collegamento a vuoto.
     */
    /** Passo 399: caricamento una-tantum dello storico fallimenti persistito; ripristino dichiarato. */
    private var ghRawFailureHistoryLoaded: Boolean = false
    private var ghRawFailureHistoryRestored: Boolean = false

    private fun ensureRawFailureHistoryLoaded() {
        if (ghRawFailureHistoryLoaded) return
        ghRawFailureHistoryLoaded = true
        val loader = rawFailureHistoryLoader ?: return
        val restored = GoogleHealthRawFailureHistoryLogic.parseFailureHistory(loader())
        if (restored.failuresTotal > 0) {
            ghRawFailureHistory = restored
            ghRawFailureHistoryRestored = true
        }
    }

    /** Passo 387: registra l'esito reale di un giro grezzi per il cancello del passo 350. */
    // Passo 466: l'istante del fallimento e' quello unico del giro
    // passato dal chiamante, non una campionatura propria per ramo:
    // lo storico fallimenti dello stesso giro porta lo stesso
    // istante dei record di ripresa e di esito del giro.
    private fun recordRawRoundTrip(result: GoogleHealthRawReadResult, roundEpochMillis: Long) {
        ensureRawFailureHistoryLoaded()
        if (result.state == GoogleHealthRawReadState.OK && result.build != null && !result.partial) {
            ghRawLastRoundTrip = RawReadRoundTrip.OK
            ghRawLastRoundTripRows = result.build.rawRowsUsed
            ghRawLastRoundTripDetail = null
            ghRawFailureHistory = GoogleHealthRawFailureHistoryLogic.recordSuccess(ghRawFailureHistory)
        } else if (result.partial && result.build != null) {
            // Passo 416: giro parziale = NON un giro riuscito per il
            // cancello (resta FAILED col dettaglio), ma le righe delle
            // pagine conservate sono un fatto reale e si registrano.
            ghRawLastRoundTrip = RawReadRoundTrip.FAILED
            ghRawLastRoundTripRows = result.build.rawRowsUsed
            ghRawLastRoundTripDetail = result.summary
            ghRawFailureHistory = GoogleHealthRawFailureHistoryLogic.recordFailure(ghRawFailureHistory, result.summary, roundEpochMillis)
        } else {
            ghRawLastRoundTrip = RawReadRoundTrip.FAILED
            ghRawLastRoundTripRows = null
            ghRawLastRoundTripDetail = result.summary
            ghRawFailureHistory = GoogleHealthRawFailureHistoryLogic.recordFailure(ghRawFailureHistory, result.summary, roundEpochMillis)
        }
        // Passo 399: ogni giro persiste lo storico aggiornato (anche un OK,
        // che azzera i consecutivi: il ripristino non deve resuscitarli).
        rawFailureHistorySaver?.invoke(GoogleHealthRawFailureHistoryLogic.serializeFailureHistory(ghRawFailureHistory))
    }

    /** Passo 387: testo del cancello di lettura grezzi alimentato dai fatti reali (config di sessione + ultimo giro). */
    private fun rawGateText(): String {
        val cfg = resolveProviderOrFallback(googleHealthRawConfigProvider, googleHealthRawConfig)
        return buildRawReadGate(
            RawReadGateInput(
                keyWired = cfg.isConfigured,
                policyAppliedVerified = GoogleHealthRawReadPolicy.POLICY_APPLIED_VERIFIED,
                userTokenPresent = cfg.accessToken.isNotBlank(),
                roundTrip = ghRawLastRoundTrip,
                roundTripRows = ghRawLastRoundTripRows,
                roundTripDetail = ghRawLastRoundTripDetail,
            )
        ).statusText
    }

    fun freshnessAutoReadings(): List<RealSourceReading> =
        buildFreshnessAutoFeed(hcLastAggregates, ghRawLastBuild?.latestFetchedAtIso).readings

    private val ghServerConfigured: Boolean
        get() = googleHealthFetcher != null || googleHealthServerFetcherVerified

    fun load(today: LocalDate = LocalDate.now()) {
        viewModelScope.launch { refresh(today) }
    }

    fun syncNow(today: LocalDate = LocalDate.now()) {
        if (syncRunning) return
        syncRunning = true
        _state.value = _state.value?.copy(syncRunning = true)
        viewModelScope.launch {
            val totals = repository.syncRecent(today.toString(), MANUAL_SYNC_DAYS)
            // Lotto 507 (correzione misure corpo): scarico storico
            // daily per data da ottobre 2026 — la finestra di 7 giorni
            // non raggiungeva mai la famiglia CORPO storica (ultimo
            // set BIA reale 2026-12-15) e la Home restava a N/D.
            val dailyHistoryText = if (repository.isRemoteConnected()) {
                it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.statusText(
                    repository.syncDailyHistory(
                        it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO,
                        today.toString(),
                    ),
                    remoteConnected = true,
                )
            } else null
            // Storico pasti completo per il catalogo chat alimenti (passo 361):
            // la finestra di 7 giorni non lo raggiungeva; esito dichiarato a parte.
            // Sync storico PAGINATA (passo 365): progresso conservato per
            // pagina, parziale dichiarato, mai eccezione che azzera tutto.
            val historyText = if (repository.isRemoteConnected()) {
                it.evoluzione.evo4.data.sync.PagedHistoryStatusText
                    .forEvoluzione(repository.syncMealsHistoryPaged())
            } else null
            lastSyncSummary = SyncCoordinator.summarize(totals, repository.isRemoteConnected()) +
                (dailyHistoryText?.let { " · $it" } ?: "") +
                (historyText?.let { " · $it" } ?: "")
            // Lotto 927: giro completato con remoto collegato = marca vera.
            if (repository.isRemoteConnected()) onSyncApplied?.invoke(System.currentTimeMillis())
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
                hcLastAggregates = reader.lastWindowAggregates
                val applied = repository.applyHealthConnect(mapping)
                HealthConnectImport.summarize(availability, missing, mapping, applied)
            }
            hcRunning = false
            refresh(today)
        }
    }

    /**
     * Tasto «Aggiorna» entrambi i canali (passo 479, decisione Nicola
     * 2026-12-24 08:01): (a) rilegge SUBITO Health Connect riusando
     * [importHealthConnect] (stesso percorso provato, inclusa la bilancia
     * Zepp come fonte distinta); (b) segnalino server: dal lotto 497
     * il canale refresh_requests su Neon e' cablato (client iniettato
     * da MainActivity): la richiesta parte col JWT della sessione e
     * l'esito reale (REGISTERED/NO_SESSION/NETWORK_ERROR) arriva da
     * RefreshRequestLogic; senza client cablato resta la dichiarazione
     * NOT_CONFIGURED del passo 479. «Aggiornato» si
     * dichiara solo in refresh() se un giro grezzi reale posteriore alla
     * richiesta viene letto in app (ManualRefreshLogic.isUpdated).
     * Doppia pressione mentre la rilettura locale gira = ignorata.
     */
    fun manualRefresh(today: LocalDate = LocalDate.now()) {
        if (!ManualRefreshLogic.canStart(manualRefreshRunning, hcRunning, refreshWaitRunning)) return
        manualRefreshRunning = true
        manualRefreshRequestedAtIso = java.time.Instant.now().toString()
        _state.value = _state.value?.copy(manualRefreshRunning = true)
        importHealthConnect(today)
        val sender = refreshSignalSender
        if (sender == null) {
            // Canale non cablato: dichiarazione storica del passo 479.
            manualRefreshText = ManualRefreshLogic.statusText(
                RefreshSignalOutcome.NOT_CONFIGURED,
                manualRefreshRequestedAtIso!!,
                hcReadDone = healthConnectReader != null,
            )
            manualRefreshRunning = false
            viewModelScope.launch { refresh(today); onManualRefreshCompleted?.invoke() }
            return
        }
        // Lotto 497: registrazione vera su Neon (HTTP bloccante fuori
        // dal thread principale). Esiti onesti: REGISTERED solo con la
        // riga creata riletta dalla risposta; NO_SESSION e
        // NETWORK_ERROR dichiarati, mai mascherati da «aggiornato».
        viewModelScope.launch {
            val hcPart = if (healthConnectReader != null) {
                "Rilettura Health Connect avviata ora sul telefono (esito nella card Health Connect). "
            } else {
                "Rilettura Health Connect non avviata: lettore non disponibile su questo dispositivo. "
            }
            // Lotto 877 (K1): misura del segmento CANALE del giro
            // (attesa server, diretto o segnalino) — vedi
            // RefreshSegmentLogic: la riga segmenti si appende a fine
            // giro, nessun comportamento cambia.
            val segCanaleStart = System.nanoTime()
            // Lotto 837: col caller diretto cablato il giro server e'
            // quello DIRETTO sul Worker (niente segnalino ne' attesa
            // poller); senza caller resta il percorso 497 qui sotto.
            val direct = directRefreshCaller
            if (direct != null) {
                manualRefreshText = hcPart + runDirectRefresh(direct)
            } else {
            val result = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { sender() }
            }.getOrNull()
            manualRefreshText = hcPart + when (result?.outcome) {
                it.evoluzione.evo4.data.remote.RefreshSignalSendOutcome.REGISTERED -> {
                    manualRefreshRequestId = result.request?.id
                    result.request?.let { req ->
                        it.evoluzione.evo4.data.remote.RefreshRequestLogic.statusText(req)
                    } ?: "Richiesta registrata: aggiornamento Google Health e Zepp in arrivo entro pochi minuti. Non ancora aggiornato."
                }
                it.evoluzione.evo4.data.remote.RefreshSignalSendOutcome.NO_SESSION ->
                    it.evoluzione.evo4.data.remote.RefreshRequestLogic.NO_SESSION_TEXT
                else -> it.evoluzione.evo4.data.remote.RefreshRequestLogic.NETWORK_ERROR_TEXT
            }
            }
            val segCanaleMs = it.evoluzione.evo4.data.remote.RefreshSegmentLogic
                .elapsedMs(segCanaleStart, System.nanoTime())
            // Lotto 877 (K1): inizio misura segmento INVIO telefono→Neon.
            val segInvioStart = System.nanoTime()
            // Lotti 499/500: invio schede/sedute verso Neon nello
            // stesso tocco «Aggiorna» (esito onesto appeso al testo:
            // inviato solo se completo, verificato solo se i conteggi
            // riletti coincidono; parziale/fallito dichiarati).
            val workoutResult = workoutSyncPusher?.let { pusher ->
                runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { pusher() }
                }.getOrNull()
            }
            if (workoutResult != null) {
                manualRefreshText = manualRefreshText + " " +
                    it.evoluzione.evo4.data.sync.WorkoutSyncLogic.statusText(workoutResult)
            }
            // Lotto 505: propagazione delle cancellazioni locali
            // verso Neon, solo con invio completo e PRIMA del
            // ripristino (che altrimenti reimporterebbe le righe
            // cancellate sul telefono). Esito onesto appeso al testo.
            if (workoutResult != null &&
                it.evoluzione.evo4.data.sync.WorkoutDeleteLogic.deletionAllowed(workoutResult.outcome)) {
                val deleteResult = workoutDeleter?.let { deleter ->
                    runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { deleter() }
                    }.getOrNull()
                }
                if (deleteResult != null) {
                    manualRefreshText = manualRefreshText + " " +
                        it.evoluzione.evo4.data.sync.WorkoutDeleteLogic.statusText(deleteResult)
                }
            }
            // Lotto 918 (E102): propagazione cancellazioni pasti verso
            // Neon, PRIMA del ripristino e della sync pasti qui sotto:
            // se girasse dopo, il pull reimporterebbe i pasti cancellati.
            val mealDeleteResult = mealDeleter?.let { deleter ->
                runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { deleter() }
                }.getOrNull()
            }
            if (mealDeleteResult != null) {
                manualRefreshText = manualRefreshText + " " +
                    it.evoluzione.evo4.data.sync.MealDeleteLogic.statusText(mealDeleteResult)
            }
            val segInvioMs = it.evoluzione.evo4.data.remote.RefreshSegmentLogic
                .elapsedMs(segInvioStart, System.nanoTime())
            // Lotto 877 (K1): inizio misura segmento RILETTURA da Neon
            // (pull + storico daily qui sotto).
            val segRiletturaStart = System.nanoTime()
            // Lotto 503: ripristino da Neon nello stesso tocco, solo
            // con invio completo o locale vuoto (pullAllowed): importa
            // gli id assenti in locale, mai sovrascrive il locale.
            if (workoutResult != null &&
                it.evoluzione.evo4.data.sync.WorkoutPullLogic.pullAllowed(workoutResult.outcome)) {
                val pullResult = workoutPuller?.let { puller ->
                    runCatching {
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { puller() }
                    }.getOrNull()
                }
                if (pullResult != null) {
                    manualRefreshText = manualRefreshText + " " +
                        it.evoluzione.evo4.data.sync.WorkoutPullLogic.statusText(pullResult)
                }
            }
            // Lotto 510 (correzione innesco storico corpo): il tasto
            // «Aggiorna» scarica ANCHE lo storico daily_values da
            // ottobre 2026 (stesso giro del lotto 507 in syncNow):
            // prima lo storico CORPO scendeva solo da Evoluzione e
            // la Home restava a N/D per chi non ci passava. Esito
            // onesto appeso al testo; remoto non collegato = giro
            // saltato senza dichiarazioni false.
            if (repository.isRemoteConnected()) {
                val historyText = runCatching {
                    it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.statusText(
                        repository.syncDailyHistory(
                            it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO,
                            today.toString(),
                        ),
                        remoteConnected = true,
                    )
                }.getOrNull()
                if (historyText != null) {
                    manualRefreshText = manualRefreshText + " " + historyText + "."
                }
            }
            // Lotto 877 (K1): riga segmenti appesa all'esito del giro
            // (misure vere di questo giro; gambe non percorse = tempi
            // ~0 misurati, mai valori inventati).
            manualRefreshText = manualRefreshText + " " +
                it.evoluzione.evo4.data.remote.RefreshSegmentLogic.segmentLine(
                    it.evoluzione.evo4.data.remote.RefreshSegmentTimes(
                        canaleMs = segCanaleMs,
                        invioNeonMs = segInvioMs,
                        riletturaNeonMs = it.evoluzione.evo4.data.remote.RefreshSegmentLogic
                            .elapsedMs(segRiletturaStart, System.nanoTime()),
                    ),
                )
            manualRefreshRunning = false
            refresh(today)
            // Lotto 510: a giro finito la Home si ricarica da sola.
            onSyncApplied?.invoke(System.currentTimeMillis()) // Lotto 927: giro Aggiorna completato = marca vera
            onManualRefreshCompleted?.invoke()
            // Lotto 598: attesa ATTIVA della richiesta on-demand — il
            // giro si chiude in app, senza riapertura (prima i valori
            // nuovi arrivavano solo alla riapertura, provato sul campo).
            manualRefreshRequestId?.let { reqId -> awaitRefreshCompletion(today, reqId) }
        }
    }

    /**
     * Lotto 839 (E79): «Collega chat pasti» — invia la delega di
     * sessione al Worker (POST /diario/delega, lotto 838) con le
     * credenziali correnti. Esiti onesti: non cablato dichiarato,
     * NO_SESSION/NETWORK_ERROR distinti, attiva SOLO sulla risposta
     * del Worker (MealDelegateLogic.statusText). Un solo giro alla
     * volta: la guardia mealDelegateRunning ignora i tocchi doppi.
     * La delega si rinnova da sola a ogni login (hook Account).
     */
    fun collegaChatPasti() {
        if (mealDelegateRunning) return
        val caller = mealDelegateCaller
        if (caller == null) {
            mealDelegateText = "Chat pasti: collegamento non cablato in questa build, nessun collegamento dichiarato."
            _state.value = _state.value?.copy(mealDelegateText = mealDelegateText)
            return
        }
        mealDelegateRunning = true
        mealDelegateText = "Collegamento chat pasti in corso…"
        _state.value = _state.value?.copy(
            mealDelegateText = mealDelegateText, mealDelegateRunning = true)
        viewModelScope.launch {
            val call = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { caller() }
            }.getOrNull()
            mealDelegateText = when (call?.outcome) {
                it.evoluzione.evo4.data.remote.MealDelegateCallOutcome.NO_SESSION ->
                    it.evoluzione.evo4.data.remote.MealDelegateLogic.NO_SESSION_TEXT
                it.evoluzione.evo4.data.remote.MealDelegateCallOutcome.OK ->
                    // Lotto 1005 (E130): preferito lo status completo (codice/causa errore canale).
                    call.status?.let { st -> it.evoluzione.evo4.data.remote.MealDelegateLogic.statusText(st) }
                        ?: call.state?.let { st -> it.evoluzione.evo4.data.remote.MealDelegateLogic.statusText(st) }
                        ?: it.evoluzione.evo4.data.remote.MealDelegateLogic.NETWORK_ERROR_TEXT
                else -> it.evoluzione.evo4.data.remote.MealDelegateLogic.NETWORK_ERROR_TEXT
            }
            mealDelegateRunning = false
            _state.value = _state.value?.copy(
                mealDelegateText = mealDelegateText, mealDelegateRunning = false)
        }
    }

    /**
     * Lotto 1000 (E129): ripristino una-tantum delle marche
     * ultimo-aggiornamento persistite: a processo riavviato le
     * superfici mostrano l'ultimo orario noto invece di «non ancora
     * noto». La sessione vince: se un giro di questa sessione ha gia'
     * fissato una marca per un canale, il persistito non la tocca.
     * Record guasto = parse null (DirectRefreshLogic), nulla ripristinato.
     */
    private fun ensureSourceMarksRestored() {
        if (sourceMarksRestored) return
        sourceMarksRestored = true
        val loader = sourceMarksLoader ?: return
        val marks = runCatching {
            it.evoluzione.evo4.data.remote.DirectRefreshLogic.parseMarksRecord(loader())
        }.getOrNull() ?: return
        if (lastSourceUpdateText == null) lastSourceUpdateText = marks.combined
        if (googleLastUpdateText == null) googleLastUpdateText = marks.google
        if (zeppLastUpdateText == null) zeppLastUpdateText = marks.zepp
    }

    /** Lotto 1000 (E129): salva le marche correnti di sessione nel record persistente (no-op senza saver o senza marche). */
    private fun persistSourceMarks() {
        val saver = sourceMarksSaver ?: return
        val record = it.evoluzione.evo4.data.remote.DirectRefreshLogic.marksRecord(
            lastSourceUpdateText, googleLastUpdateText, zeppLastUpdateText)
        if (record != null) runCatching { saver(record) }
    }

    /**
     * Lotto 837: giro DIRETTO sul Worker — richiama /aggiorna-ora
     * finche' lo stato e' in_corso (attesa [DirectRefreshLogic.POLL_INTERVAL_MS],
     * tetto [DirectRefreshLogic.MAX_POLLS]), mostrando l'avanzamento
     * nello stato. Esiti onesti: NO_SESSION/NETWORK_ERROR distinti,
     * finale dal Worker (aggiornato/parziale/errore_auth), tetto =
     * TIMEOUT dichiarato, mai un aggiornato presunto. Ritorna il solo
     * testo della gamba server; le fasi locali di manualRefresh
     * (sedute, storico, refresh) proseguono dopo, invariate.
     */
    private suspend fun runDirectRefresh(
        caller: () -> it.evoluzione.evo4.data.remote.DirectRefreshCall,
    ): String {
        var polls = 0
        while (true) {
            val call = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { caller() }
            }.getOrNull() ?: return it.evoluzione.evo4.data.remote.DirectRefreshLogic.NETWORK_ERROR_TEXT
            when (call.outcome) {
                it.evoluzione.evo4.data.remote.DirectRefreshCallOutcome.NO_SESSION ->
                    return it.evoluzione.evo4.data.remote.DirectRefreshLogic.NO_SESSION_TEXT
                it.evoluzione.evo4.data.remote.DirectRefreshCallOutcome.NETWORK_ERROR ->
                    return it.evoluzione.evo4.data.remote.DirectRefreshLogic.NETWORK_ERROR_TEXT
                it.evoluzione.evo4.data.remote.DirectRefreshCallOutcome.OK -> {
                    val status = call.status
                        ?: return it.evoluzione.evo4.data.remote.DirectRefreshLogic.NETWORK_ERROR_TEXT
                    if (!it.evoluzione.evo4.data.remote.DirectRefreshLogic.shouldPollAgain(status.state)) {
                        // Lotto 911 (E99): l'orario dell'ultimo
                        // aggiornamento esposto dal canale resta
                        // nello stato per la striscia Aggiorna; un
                        // giro senza dati di freschezza non cancella
                        // l'ultimo orario noto della sessione.
                        it.evoluzione.evo4.data.remote.DirectRefreshLogic.lastSourceTimeText(status)?.let { t ->
                            lastSourceUpdateText = t
                            _state.value = _state.value?.copy(lastSourceUpdateText = t)
                        }
                        // Lotto 977: marche per canale dallo stesso
                        // giro — Google Health (ultimi_punti/
                        // freschezza) e Zepp (ultima pesata) sulle
                        // rispettive card, via i campi di sessione.
                        it.evoluzione.evo4.data.remote.DirectRefreshLogic.googleSourceTimeText(status)?.let { t ->
                            googleLastUpdateText = t
                        }
                        it.evoluzione.evo4.data.remote.DirectRefreshLogic.zeppSourceTimeText(status)?.let { t ->
                            zeppLastUpdateText = t
                        }
                        _state.value = _state.value?.copy(
                            googleLastUpdateText = googleLastUpdateText,
                            zeppLastUpdateText = zeppLastUpdateText,
                        )
                        // Lotto 1000 (E129): le marche del giro finale
                        // si persistono, cosi' sopravvivono al riavvio.
                        persistSourceMarks()
                        return it.evoluzione.evo4.data.remote.DirectRefreshLogic.statusText(status)
                    }
                    polls++
                    if (polls >= it.evoluzione.evo4.data.remote.DirectRefreshLogic.MAX_POLLS) {
                        return it.evoluzione.evo4.data.remote.DirectRefreshLogic.TIMEOUT_TEXT
                    }
                    _state.value = _state.value?.copy(
                        manualRefreshText = it.evoluzione.evo4.data.remote.DirectRefreshLogic.statusText(status),
                        manualRefreshRunning = true,
                    )
                    kotlinx.coroutines.delay(it.evoluzione.evo4.data.remote.DirectRefreshLogic.POLL_INTERVAL_MS)
                }
            }
        }
    }

    /**
     * Lotto 598: polling dello stato della richiesta on-demand su Neon
     * ogni [RefreshWaitLogic.POLL_INTERVAL_MS] fino a completamento
     * (tetto [RefreshWaitLogic.MAX_WAIT_MS]). A DONE: rilettura dati e
     * ricarica delle schermate SUL POSTO (refresh + callback Home).
     * A FAILED o a tetto: dichiarazione onesta, mai «aggiornato».
     */
    private suspend fun awaitRefreshCompletion(today: LocalDate, requestId: Long) {
        if (refreshWaitRunning) return
        val reader = refreshSignalStatusReader ?: return
        refreshWaitRunning = true
        val startedAtMs = System.currentTimeMillis()
        var pollCount = 0
        var consecutiveUnreadable = 0 // lotto 628: letture di stato fallite di fila
        try {
            while (true) {
                kotlinx.coroutines.delay(RefreshWaitLogic.POLL_INTERVAL_MS)
                pollCount++
                val elapsed = System.currentTimeMillis() - startedAtMs
                val record = runCatching {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { reader(requestId) }
                }.getOrNull()
                consecutiveUnreadable = if (record == null) consecutiveUnreadable + 1 else 0
                when (RefreshWaitLogic.nextActionForRecord(record, elapsed, consecutiveUnreadable)) {
                    RefreshWaitLogic.WaitAction.RELOAD_IN_PLACE -> {
                        manualRefreshText = record?.let {
                            RefreshRequestLogic.statusText(it)
                        } ?: manualRefreshText
                        manualRefreshRequestId = null
                        refresh(today)
                        onSyncApplied?.invoke(System.currentTimeMillis()) // Lotto 927: giro Aggiorna completato = marca vera
                        onManualRefreshCompleted?.invoke()
                        return
                    }
                    RefreshWaitLogic.WaitAction.STOP_FAILED -> {
                        manualRefreshText = record?.let {
                            RefreshRequestLogic.statusText(it)
                        } ?: manualRefreshText
                        manualRefreshRequestId = null
                        refresh(today)
                        return
                    }
                    RefreshWaitLogic.WaitAction.STOP_UNKNOWN_CLOSED -> {
                        // Lotto 628: giro chiuso lato server con stato
                        // non riconosciuto ma handled_at presente: si
                        // dichiara chiuso (testo UNKNOWN), mai attesa.
                        manualRefreshText = record?.let {
                            RefreshRequestLogic.statusText(it)
                        } ?: manualRefreshText
                        manualRefreshRequestId = null
                        refresh(today)
                        return
                    }
                    RefreshWaitLogic.WaitAction.STOP_UNREADABLE -> {
                        // Lotto 628: canale di lettura rotto: attesa
                        // chiusa onestamente; l'id RESTA, cosi' una
                        // refresh() successiva che riesca a leggere lo
                        // stato reale lo dichiara (e chiude l'id).
                        manualRefreshText = RefreshWaitLogic.UNREADABLE_TEXT
                        refresh(today)
                        return
                    }
                    RefreshWaitLogic.WaitAction.STOP_TIMEOUT -> {
                        manualRefreshText = RefreshWaitLogic.TIMEOUT_TEXT
                        // Lotto 628: id azzerato come negli altri rami
                        // terminali: prima restava valorizzato e una
                        // refresh() successiva rileggeva la richiesta
                        // PENDING e rimetteva la riga su «in corso»
                        // dopo la dichiarazione di timeout.
                        manualRefreshRequestId = null
                        refresh(today)
                        // Lotto 601: anche a tetto scaduto la Home si
                        // ricarica sul posto con gli ultimi dati letti.
                        onSyncApplied?.invoke(System.currentTimeMillis()) // Lotto 927: giro Aggiorna completato = marca vera
                        onManualRefreshCompleted?.invoke()
                        return
                    }
                    RefreshWaitLogic.WaitAction.KEEP_WAITING -> {
                        // Lotto 601: rilettura intermedia sul posto —
                        // se un giro server di un'altra richiesta ha
                        // portato dati nuovi, le schermate si
                        // aggiornano senza attendere questa richiesta.
                        if (RefreshWaitLogic.shouldInterimReload(pollCount)) {
                            refresh(today)
                            onSyncApplied?.invoke(System.currentTimeMillis()) // Lotto 927: giro Aggiorna completato = marca vera
                            onManualRefreshCompleted?.invoke()
                        }
                        manualRefreshText = RefreshWaitLogic.waitingText(elapsed)
                        _state.value = _state.value?.copy(
                            manualRefreshText = manualRefreshText,
                            manualRefreshRunning = false,
                        )
                    }
                }
            }
        } finally {
            refreshWaitRunning = false
        }
    }

    /**
     * Lotto 598: aggiornamento ALL'APERTURA (una volta per sessione di
     * processo, chiamato da MainActivity alla creazione): rilegge
     * Health Connect e lo storico daily_values da Neon SUL POSTO e
     * ricarica la Home; se i dati server sono fermi oltre la soglia di
     * [RefreshWaitLogic] (istante grezzi > 2 ore o nessun dato di oggi
     * in locale), registra anche la richiesta on-demand riusando
     * [manualRefresh] — mai una richiesta a ogni apertura con dati
     * freschi, mai «aggiornato» dichiarato senza lettura in app.
     */
    fun refreshOnOpen(today: LocalDate = LocalDate.now()) {
        if (openRefreshDone) return
        openRefreshDone = true
        viewModelScope.launch {
            importHealthConnect(today)
            if (repository.isRemoteConnected()) {
                runCatching {
                    repository.syncDailyHistory(
                        it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO,
                        today.toString(),
                    )
                }
            }
            refresh(today)
            onSyncApplied?.invoke(System.currentTimeMillis()) // Lotto 927: giro Aggiorna completato = marca vera
            onManualRefreshCompleted?.invoke()
            val latestSnapshotDate = runCatching {
                repository.snapshotsBetween(
                    it.evoluzione.evo4.data.sync.DailyHistorySyncLogic.HISTORY_START_ISO,
                    today.toString(),
                ).maxByOrNull { it.recordDate }?.recordDate
            }.getOrNull()
            val stale = RefreshWaitLogic.shouldRequestOnOpen(
                ghRawLastBuild?.latestFetchedAtIso, java.time.Instant.now().toString(),
            ) || !RefreshWaitLogic.dataCoversToday(latestSnapshotDate, today.toString())
            if (stale && !manualRefreshRunning) manualRefresh(today)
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
        val reader = resolveProviderOrFallback(googleHealthRawReaderProvider, googleHealthRawReader)
        if (reader == null) {
            ghRawResultText = GoogleHealthRawTransport.readinessText(resolveProviderOrFallback(googleHealthRawConfigProvider, googleHealthRawConfig))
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
            // Passo 406: guardia anti-crash — un'eccezione del giro
            // diventa un esito fallito DICHIARATO in schermata, mai
            // un'uscita silenziosa dall'app (la cancellazione no).
            // Passo 466: istante unico del giro, campionato una
            // sola volta prima del giro: vale per le decisioni
            // in-giro (parametro di runRawRound) e per tutti i
            // record persistiti del giro (ripresa, esito, storico
            // fallimenti).
            val roundNowEpochMillis = System.currentTimeMillis()
            val result = try {
                runRawRound(reader, ghRawShortResumeHolder, windowDates, roundNowEpochMillis = roundNowEpochMillis)
            } catch (e: Exception) {
                if (GoogleHealthRawCrashGuard.isCancellation(e)) throw e
                GoogleHealthRawCrashGuard.guardedFailureResult(e)
            }
            // Passo 418: l'esito alimenta il custode di ripresa
            // (un parziale coerente resta per il giro successivo
            // sulla stessa finestra; ogni altro esito lo svuota).
            recordRawResume(ghRawShortResumeHolder, it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_SHORT, result, windowDates, roundNowEpochMillis)
            recordRawRoundTrip(result, roundNowEpochMillis)
            ghRawResultText = if (result.build != null) {
                ghRawLastBuild = result.build
                ghRawHistory = GoogleHealthRawSessionHistoryLogic.record(ghRawHistory, result.build)
                // Passo 406: anche la persistenza e' guardata: un
                // suo fallimento dichiara applied=null (non scritto),
                // mai un'uscita silenziosa dall'app.
                val applied = try {
                    repository.applyGoogleHealth(result.build.outcome.mapping)
                } catch (e: Exception) {
                    if (GoogleHealthRawCrashGuard.isCancellation(e)) throw e
                    null
                }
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
                    (GoogleHealthRawRealWindowSummaryLogic.realWindowSummaryText(result.build, windowDates)?.let { " · $it" } ?: "")
                when {
                    // Passo 416: parziale dichiarato in coda, mai spacciato per giro completo.
                    result.partial -> "$base · ${result.summary}"
                    result.truncated -> "$base · lettura troncata al tetto pagine: dati oltre il tetto non letti"
                    else -> base
                }
            } else {
                result.summary
            }
            ghRawRunning = false
            refresh(today)
        }
    }

    /**
     * Sincronizzazione STORICO dai grezzi (passo 353, obiettivo serale:
     * accesso -> dati in Home). Stesso lettore del giro breve, ma sulla
     * finestra storica completa di [GoogleHealthRawAuthBridge]
     * (archivio dal 2026-10-07 a oggi): solo un giro OK persiste, via
     * EvoRepository.applyGoogleHealth (idempotente, nessun duplicato
     * al giro successivo), e i valori giornalieri persistiti sono gli
     * stessi che la Home carica dai snapshot locali — al ritorno da
     * Evoluzione MainActivity ricarica la Home (onBack -> load), che
     * mostra dati veri, obiettivi e analisi del mattino. Senza lettore
     * (chiave assente) o senza sessione valida il giro dichiara
     * l'esito reale (readiness / rifiuto RLS): mai dati presunti.
     * Doppia pressione mentre legge = ignorata.
     */
    fun importGoogleHealthRawHistory(today: LocalDate = LocalDate.now()) {
        if (ghRawRunning) return
        val reader = resolveProviderOrFallback(googleHealthRawReaderProvider, googleHealthRawReader)
        if (reader == null) {
            ghRawResultText = GoogleHealthRawTransport.readinessText(resolveProviderOrFallback(googleHealthRawConfigProvider, googleHealthRawConfig))
            viewModelScope.launch { refresh(today) }
            return
        }
        val windowDates = GoogleHealthRawAuthBridge.historyWindowDates(today.toString())
        if (windowDates.isEmpty()) {
            ghRawResultText = GoogleHealthRawAuthBridge.historyWindowText(windowDates)
            viewModelScope.launch { refresh(today) }
            return
        }
        ghRawRunning = true
        _state.value = _state.value?.copy(ghRawRunning = true)
        viewModelScope.launch {
            // Passo 406: guardia anti-crash (vedi giro breve): il
            // crash provato sul campo 2026-12-23 era su QUESTO tocco.
            // Passo 466: istante unico del giro storico, come nel
            // giro breve (vedi sopra).
            val roundNowEpochMillis = System.currentTimeMillis()
            val result = try {
                runRawRound(reader, ghRawHistoryResumeHolder, windowDates, it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY, roundNowEpochMillis)
            } catch (e: Exception) {
                if (GoogleHealthRawCrashGuard.isCancellation(e)) throw e
                GoogleHealthRawCrashGuard.guardedFailureResult(e)
            }
            // Passo 418: custode di ripresa dello storico (finestra
            // storica, separata da quella del giro breve).
            recordRawResume(ghRawHistoryResumeHolder, it.evoluzione.evo4.data.googlehealth.GoogleHealthRawResumeStore.SLOT_HISTORY, result, windowDates, roundNowEpochMillis)
            recordRawRoundTrip(result, roundNowEpochMillis)
            ghRawResultText = if (result.build != null) {
                ghRawLastBuild = result.build
                ghRawHistory = GoogleHealthRawSessionHistoryLogic.record(ghRawHistory, result.build)
                // Passo 406: persistenza guardata come nel giro breve.
                val applied = try {
                    repository.applyGoogleHealth(result.build.outcome.mapping)
                } catch (e: Exception) {
                    if (GoogleHealthRawCrashGuard.isCancellation(e)) throw e
                    null
                }
                GoogleHealthRawAuthBridge.historyWindowText(windowDates) + " · " +
                    GoogleHealthRawImport.summarize(
                        result.build, applied,
                        freshnessReferenceIso = java.time.Instant.now().toString(),
                    ) +
                    when {
                        // Passo 416: lo storico parziale persiste le pagine lette e lo dichiara.
                        result.partial -> " · ${result.summary}"
                        result.truncated -> " · lettura troncata al tetto pagine: dati oltre il tetto non letti"
                        else -> ""
                    }
            } else {
                GoogleHealthRawAuthBridge.historyWindowText(windowDates) + " · " + result.summary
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
        ensureRawFailureHistoryLoaded()
        // Passo 464: l'istante unico dell'apertura si campiona
        // QUI, una sola volta, e vale per ENTRAMBI i ripristini
        // all'apertura (esiti 456 e avvisi 457): prima ognuno
        // campionava un proprio System.currentTimeMillis() e sul
        // confine di stantio (7 giorni) le due dichiarazioni
        // potevano divergere nella stessa schermata.
        // Passo 465: lo stesso istante vale anche per il fascio
        // testi fallimenti (passo 460) composto sotto in ghRawText:
        // nessuna terza campionatura nella stessa schermata.
        val openNowEpochMillis = System.currentTimeMillis()
        // Passo 424: esito ripresa persistito visibile gia' all'apertura.
        ensureRawResumeOutcomeRestoredAtOpen(openNowEpochMillis)
        // Passo 432: avviso di ripresa persistito visibile gia' all'apertura.
        ensureRawResumeNoticeRestoredAtOpen(today, openNowEpochMillis)
        // Lotto 1000 (E129): marche ultimo-aggiornamento persistite visibili gia' all'apertura.
        ensureSourceMarksRestored()
        val otaDerivation = otaChecklistProvider?.invoke()
        val attachmentDerivation = attachmentChecklistProvider?.invoke()
        val backupDerivation = backupChecklistProvider?.invoke()
        val storiciDerivation = storiciChecklistProvider?.invoke()
        // Passo 386: derivazioni INC-09/INC-12 dagli esiti reali
        // tenuti in questa sessione (nessun provider esterno serve:
        // i fatti sono gia' qui). La tracciabilita' conta le
        // evidenze reali presenti, mai presunte.
        val fontiDerivation = deriveFontiChecklistEvidence(
            hcImportOk = hcLastAggregates.isNotEmpty(),
            rawReadOk = ghRawLastBuild != null,
            freshnessRealOk = freshnessAutoReadings().isNotEmpty(),
        )
        val realEvidenceCount = listOf(
            ghRawLastBuild != null,
            hcLastAggregates.isNotEmpty(),
            freshnessAutoReadings().isNotEmpty(),
            otaDerivation?.ok == true,
            attachmentDerivation?.ok == true,
            backupDerivation?.ok == true,
            storiciDerivation?.ok == true,
        ).count { it }
        // Passi 387/388: evidenza base (senza dettaglio artefatto,
        // niente ricorsione), artefatto costruito e riverificato,
        // testo checklist completo con riga artefatto esportabile
        // e prossimo passo di collaudo nominato.
        val localDays = repository.snapshotsBetween("2000-01-01", today.toString()).size
        // Passo 471: dettaglio analisi tecnica del mattino in
        // Evoluzione (la Home dashboard non la mostra piu'): stessi
        // dati locali della Home (35 giorni: baseline 28 + settimana
        // acuta), calcolo puro buildMorningAnalysis via
        // MorningDetailLogic, nessun dato = dichiarazione onesta.
        val morningHistory = repository.snapshotsBetween(today.minusDays(34).toString(), today.toString())
        val morningDiaries = morningHistory.associate { snap ->
            snap.recordDate to repository.diary(snap.recordDate)
        }
        // Lotto 700 (E45 residuo c): profilo cablato come nelle
        // altre viste (lotti 693/696/698): senza profilo l'energia
        // del dettaglio resta NON calcolabile dichiarata.
        val morningProfile700 = morningProfileProvider?.invoke()
        val morningText471 = morningDetailText(
            buildMorningDetail(morningHistory, morningDiaries, today.toString(),
                profileHeightCm = morningProfile700?.heightCm,
                profileBirthYear = morningProfile700?.birthYear,
                profileSex = morningProfile700?.sex)
        )
        // Passo 479: «aggiornato» solo con prova — un giro grezzi reale
        // posteriore alla richiesta del tasto «Aggiorna» letto in app.
        val ghLatest479 = ghRawLastBuild?.latestFetchedAtIso
        if (ghLatest479 != null && ManualRefreshLogic.isUpdated(manualRefreshRequestedAtIso, ghLatest479)) {
            manualRefreshText = ManualRefreshLogic.updatedText(ghLatest479)
        }
        // Lotto 497: rilettura dello stato della richiesta on-demand
        // (pending -> done/failed dal poller) a ogni refresh, finche'
        // la prova grezzi del passo 479 non la supera. Rilettura non
        // riuscita = testo invariato, mai uno stato presunto.
        val pendingRequestId = manualRefreshRequestId
        val statusReader = refreshSignalStatusReader
        if (pendingRequestId != null && statusReader != null &&
            !(ghLatest479 != null && ManualRefreshLogic.isUpdated(manualRefreshRequestedAtIso, ghLatest479))) {
            val record = runCatching {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { statusReader(pendingRequestId) }
            }.getOrNull()
            if (record != null) {
                manualRefreshText = it.evoluzione.evo4.data.remote.RefreshRequestLogic.statusText(record)
                if (record.status != it.evoluzione.evo4.data.remote.RefreshRequestStatus.PENDING) {
                    manualRefreshRequestId = null
                }
            }
        }
        val checklistBaseEvidence = ChecklistEvidence(
            rawReadOk = ghRawLastBuild != null,
            hcImportOk = hcLastAggregates.isNotEmpty(),
            freshnessRealOk = freshnessAutoReadings().isNotEmpty(),
            localDataPresent = localDays > 0,
            otaNextBuildAvailable = otaDerivation?.ok ?: false,
            attachmentTransferOk = attachmentDerivation?.ok ?: false,
            otaMissingDetail = otaDerivation?.missingDetail,
            attachmentMissingDetail = attachmentDerivation?.missingDetail,
            backupOk = backupDerivation?.ok,
            storiciOk = storiciDerivation?.ok,
            backupMissingDetail = backupDerivation?.missingDetail,
            storiciMissingDetail = storiciDerivation?.missingDetail,
            inc09Ok = fontiDerivation.ok,
            inc09MissingDetail = fontiDerivation.missingDetail,
            traceabilityDetail = deriveTraceabilityChecklistDetail(realEvidenceCount),
        )
        val checklistExport = buildChecklistEvidenceExport(buildDeviceChecklist(checklistBaseEvidence))
        val checklistEvidence = checklistBaseEvidence.copy(
            traceabilityDetail = deriveTraceabilityArtifactDetail(
                exportBuilt = true,
                checksumOk = verifyChecklistEvidenceExport(checklistExport),
                itemCount = checklistExport.itemCount,
                realEvidenceCount = realEvidenceCount,
            ),
        )
        // Lotto 567 (audit A11): in Evoluzione va il testo DA UTENTE
        // (niente codici INC ne' termini interni); il testo tecnico
        // completo resta nell'export delle prove (checklistExport).
        val checklistTextFull = deviceChecklistUserText(checklistEvidence)
        val watermark = repository.watermark()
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
            ghStatusText = GoogleHealthImport.statusTextWithLastRaw(ghServerConfigured, googleHealthOauthConsentGranted, ghRawLastBuild?.latestFetchedAtIso),
            ghSummary = ghSummary,
            ghRunning = ghRunning,
            // Passi 248-250: esito dell'ultimo giro grezzi se presente;
            // altrimenti readiness sulla config reale cablata in app
            // (chiave assente, o presente ma RLS senza percorso dedicato).
            ghRawText = (ghRawResultText
                ?: GoogleHealthRawTransport.readinessText(resolveProviderOrFallback(googleHealthRawConfigProvider, googleHealthRawConfig))) +
                " · Cancello lettura: " + rawGateText() +
                (ghRawResumeNoticeText?.let { " · $it" } ?: "") +
                (ghRawResumeSecondaryNoticeText?.let { " · $it" } ?: "") +
                (ghRawResumeHistoryNoticeText?.let { " · $it" } ?: "") +
                (ghRawResumeOutcomeText?.let { " · $it" } ?: "") +
                (ghRawResumeSecondaryOutcomeText?.let { " · $it" } ?: "") +
                (ghRawResumeStaleHistoryNoteText?.let { " · $it" } ?: "") +
                // Passo 460: i quattro testi «fresh» dello storico
                // fallimenti passano dal fascio unico con UN solo
                // istante campionato (prima quattro chiamate con
                // quattro istanti: sul confine di stantio potevano
                // divergere nella stessa riga).
                // Passo 465: l'istante del fascio fallimenti e'
                // openNowEpochMillis, lo stesso istante unico
                // dell'apertura dei ripristini (passo 464): prima
                // il fascio campionava un terzo System.currentTimeMillis()
                // proprio in questa composizione e sul confine di
                // stantio (7 giorni) la stessa riga poteva mostrare
                // esito/avviso di ripresa dichiarati stantii con i
                // testi fallimenti mostrati freschi, o viceversa.
                GoogleHealthRawFailureHistoryLogic.failureTextsFresh(ghRawFailureHistory, ghRawFailureHistoryRestored, openNowEpochMillis).let { bundle ->
                    (bundle.failure?.let { " · $it" } ?: "") +
                    (bundle.recurrence?.let { " · $it" } ?: "") +
                    (bundle.age?.let { " · $it" } ?: "") +
                    (bundle.restored?.let { " · $it" } ?: "")
                },
            ghRawRunning = ghRawRunning,
            // Passo 254: l'etichetta dichiara la finestra del prossimo giro.
            ghRawImportLabel = GoogleHealthRawRefetchWindow.importLabel(ghRawLastBuild),
            // Passi 383/384: prontezza collaudo SOLO dagli esiti
            // reali tenuti in questa sessione (mai da stati
            // dichiarati); INC-01/INC-10 dalle derivazioni oneste
            // sugli stati reali di Aggiornamenti/Allegati.
            checklistText = checklistTextFull,
            morningText = morningText471,
            manualRefreshText = manualRefreshText,
            manualRefreshRunning = manualRefreshRunning,
            // Lotto 977: marche per canale dai campi di sessione,
            // cosi' le righe card le portano a ogni ricostruzione.
            googleUpdateText = googleLastUpdateText,
            zeppUpdateText = zeppLastUpdateText,
            hcCanRequestPermissions = availability != null &&
                HealthConnectPermissionRequest.canRequest(availability, hcMissing),
            hcRequestText = availability?.let {
                HealthConnectPermissionRequest.requestText(it, hcMissing)
            },
        ).copy(
            // Lotto 839 (E79): i campi delega non passano dai builder
            // (firme invariate) e si riapplicano qui dalle variabili
            // di sessione, come gli avanzamenti del giro diretto 837.
            mealDelegateText = mealDelegateText,
            mealDelegateRunning = mealDelegateRunning,
            // Lotto 923 (A4/T6-39): stessa riapplicazione per
            // l'orario dell'ultimo aggiornamento (campo VM gemello).
            lastSourceUpdateText = lastSourceUpdateText,
            // Lotto 977: stessa riapplicazione per le marche per
            // canale (campi VM gemelli, schema 923).
            googleLastUpdateText = googleLastUpdateText,
            zeppLastUpdateText = zeppLastUpdateText,
        )
    }
}

/**
 * Lotto 841 (riparazione CI 1055, TooManyFunctions 25/25): pattern
 * «provider di sessione se presente, altrimenti il valore fisso»,
 * prima duplicato nei tre metodi privati resolveRawReader /
 * resolveRawResumeReader / resolveRawConfig della classe (estratti
 * qui per portare il conteggio reale delle funzioni sotto soglia,
 * come nel lotto 820 — la baseline non sopprime TooManyFunctions).
 * Comportamento invariato: provider?.invoke() ?: fallback.
 */
internal fun <T> resolveProviderOrFallback(provider: (() -> T)?, fallback: T): T =
    provider?.invoke() ?: fallback
