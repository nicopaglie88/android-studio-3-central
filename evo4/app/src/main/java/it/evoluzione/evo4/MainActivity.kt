package it.evoluzione.evo4

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import it.evoluzione.evo4.data.local.room.EvoDatabaseFactory
import it.evoluzione.evo4.data.remote.AppRemoteConfig
import it.evoluzione.evo4.data.remote.RemoteSourceFactory
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.allenamento.AllenamentoScreen
import it.evoluzione.evo4.ui.allenamento.AllenamentoViewModel
import it.evoluzione.evo4.ui.detail.DetailKind
import it.evoluzione.evo4.ui.detail.DetailScreen
import it.evoluzione.evo4.ui.detail.DetailViewModel
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneScreen
import it.evoluzione.evo4.ui.evoluzione.EvoluzioneViewModel
import it.evoluzione.evo4.ui.evoluzione.deriveAttachmentChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.deriveBackupChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.deriveOtaChecklistEvidence
import it.evoluzione.evo4.ui.evoluzione.deriveStoriciChecklistEvidence
import it.evoluzione.evo4.ui.backup.verifyExport
import it.evoluzione.evo4.ui.home.HomeScreen
import it.evoluzione.evo4.ui.home.HomeViewModel
import it.evoluzione.evo4.ui.altro.AltroScreen
import it.evoluzione.evo4.ui.altro.AltroViewModel
import it.evoluzione.evo4.ui.storici.StoriciScreen
import it.evoluzione.evo4.ui.aggiornamenti.AggiornamentiScreen
import it.evoluzione.evo4.ui.aggiornamenti.AggiornamentiViewModel
import it.evoluzione.evo4.ui.account.AccountScreen
import it.evoluzione.evo4.ui.allegati.AllegatiScreen
import it.evoluzione.evo4.ui.allegati.AllegatiViewModel
import it.evoluzione.evo4.ui.allegati.UploadState
import it.evoluzione.evo4.ui.notifiche.NotificheScreen
import it.evoluzione.evo4.ui.notifiche.NotificheStore
import it.evoluzione.evo4.ui.notifiche.NotificheViewModel
import it.evoluzione.evo4.ui.sicurezza.SicurezzaScreen
import it.evoluzione.evo4.ui.sicurezza.SicurezzaStore
import it.evoluzione.evo4.ui.sicurezza.SicurezzaViewModel
import it.evoluzione.evo4.ui.cancellazione.CancellazioneScreen
import it.evoluzione.evo4.ui.cancellazione.CancellazioneStore
import it.evoluzione.evo4.ui.cancellazione.CancellazioneViewModel
import it.evoluzione.evo4.ui.cancellazione.DataInventory
import it.evoluzione.evo4.ui.diagnostica.DiagnosticFacts
import it.evoluzione.evo4.ui.diagnostica.DiagnosticaScreen
import it.evoluzione.evo4.ui.diagnostica.DiagnosticaStore
import it.evoluzione.evo4.ui.diagnostica.DiagnosticaViewModel
import it.evoluzione.evo4.ui.registro.RegistroScreen
import it.evoluzione.evo4.ui.registro.RegistroStore
import it.evoluzione.evo4.ui.registro.RegistroViewModel
import it.evoluzione.evo4.ui.misurepers.MisurePersScreen
import it.evoluzione.evo4.ui.misurepers.MisurePersStore
import it.evoluzione.evo4.ui.misurepers.MisurePersViewModel
import it.evoluzione.evo4.ui.pianificazione.PianificazioneScreen
import it.evoluzione.evo4.ui.pianificazione.PianificazioneStore
import it.evoluzione.evo4.ui.pianificazione.PianificazioneViewModel
import it.evoluzione.evo4.ui.cardio.CardioRefStore
import it.evoluzione.evo4.ui.cardio.CardioScreen
import it.evoluzione.evo4.ui.cardio.CardioStore
import it.evoluzione.evo4.ui.cardio.CardioViewModel
import it.evoluzione.evo4.ui.ocr.OcrLinesStore
import it.evoluzione.evo4.ui.ocr.OcrScreen
import it.evoluzione.evo4.ui.ocr.OcrStore
import it.evoluzione.evo4.ui.ocr.OcrViewModel
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelLinesStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelScreen
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelStore
import it.evoluzione.evo4.ui.ocrlabel.OcrLabelViewModel
import it.evoluzione.evo4.ui.barcode.BarcodeScansStore
import it.evoluzione.evo4.ui.barcode.BarcodeScreen
import it.evoluzione.evo4.ui.barcode.BarcodeStore
import it.evoluzione.evo4.ui.barcode.BarcodeViewModel
import it.evoluzione.evo4.ui.copiapasti.MealCopyScreen
import it.evoluzione.evo4.ui.copiapasti.MealCopyViewModel
import it.evoluzione.evo4.ui.copiapasti.MealTemplateStore
import it.evoluzione.evo4.ui.barcode.parseBarcodeCatalog
import it.evoluzione.evo4.ui.foodsearch.FoodSearchRecentsStore
import it.evoluzione.evo4.ui.foodsearch.FoodSearchScreen
import it.evoluzione.evo4.ui.foodsearch.FoodSearchStore
import it.evoluzione.evo4.ui.foodsearch.FoodSearchViewModel
import it.evoluzione.evo4.ui.dimagrimento.WeightLossExtrasStore
import it.evoluzione.evo4.ui.dimagrimento.WeightLossScreen
import it.evoluzione.evo4.ui.dimagrimento.WeightLossStore
import it.evoluzione.evo4.ui.dimagrimento.WeightLossViewModel
import it.evoluzione.evo4.ui.grafici.ChartsScreen
import it.evoluzione.evo4.ui.grafici.ChartsStore
import it.evoluzione.evo4.ui.grafici.ChartsViewModel
import it.evoluzione.evo4.ui.healthconnect.HcGranularityScreen
import it.evoluzione.evo4.ui.healthconnect.HcGranularityStore
import it.evoluzione.evo4.ui.healthconnect.HcGranularityViewModel
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncScreen
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncStore
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncViewModel
import it.evoluzione.evo4.ui.evoluzione.FreshnessScreen
import it.evoluzione.evo4.ui.evoluzione.FreshnessStore
import it.evoluzione.evo4.ui.evoluzione.FreshnessViewModel
import it.evoluzione.evo4.ui.accessibilita.AccessibilityScreen
import it.evoluzione.evo4.ui.accessibilita.AccessibilityStore
import it.evoluzione.evo4.ui.accessibilita.AccessibilityViewModel
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationScreen
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationStore
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationViewModel
import it.evoluzione.evo4.ui.carico.PerceivedLoadScreen
import it.evoluzione.evo4.ui.carico.PerceivedLoadStore
import it.evoluzione.evo4.ui.carico.PerceivedLoadViewModel
import it.evoluzione.evo4.ui.formule.FormulasScreen
import it.evoluzione.evo4.ui.formule.FormulasStore
import it.evoluzione.evo4.ui.formule.FormulasViewModel
import it.evoluzione.evo4.ui.statosync.SyncStatusScreen
import it.evoluzione.evo4.ui.statosync.SyncStatusStore
import it.evoluzione.evo4.ui.statosync.SyncStatusViewModel
import it.evoluzione.evo4.ui.guidachat.ChatGuideScreen
import it.evoluzione.evo4.ui.guidachat.ChatGuideStore
import it.evoluzione.evo4.ui.guidachat.ChatGuideViewModel
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsScreen
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsStore
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsViewModel
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesScreen
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesStore
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesViewModel
import it.evoluzione.evo4.ui.widget.WidgetShortcutsScreen
import it.evoluzione.evo4.ui.widget.WidgetShortcutsStore
import it.evoluzione.evo4.ui.widget.WidgetShortcutsViewModel
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceScreen
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceStore
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceViewModel
import it.evoluzione.evo4.ui.prove.DeviceTestPlanScreen
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessStore
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessViewModel
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesScreen
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesStore
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesViewModel
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaScreen
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaStore
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaViewModel
import it.evoluzione.evo4.ui.sostituzioni.SostituzioniScreen
import it.evoluzione.evo4.ui.sostituzioni.SostituzioniStore
import it.evoluzione.evo4.ui.sostituzioni.SostituzioniViewModel
import it.evoluzione.evo4.ui.impostazioni.ImpostazioniScreen
import it.evoluzione.evo4.ui.impostazioni.ImpostazioniViewModel
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsViewModel
import it.evoluzione.evo4.ui.backup.BackupScreen
import it.evoluzione.evo4.ui.backup.BackupViewModel
import it.evoluzione.evo4.ui.storici.StoriciViewModel
import it.evoluzione.evo4.ui.diario.DiarioScreen
import it.evoluzione.evo4.ui.diario.DiarioViewModel
import it.evoluzione.evo4.ui.foodchat.FoodChatStore
import it.evoluzione.evo4.ui.foodchat.FoodChatViewModel
import it.evoluzione.evo4.ui.misura.MisuraScreen
import it.evoluzione.evo4.ui.misura.MisuraViewModel
import it.evoluzione.evo4.ui.scheda.PlanEditScreen
import it.evoluzione.evo4.ui.scheda.PlanEditViewModel
import it.evoluzione.evo4.ui.seduta.SedutaScreen
import it.evoluzione.evo4.ui.seduta.SedutaViewModel
import it.evoluzione.evo4.ui.theme.EvoTheme
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Home EVO 4.0 (SPEC-HOME, disegno approvato da Nicola il 2026-12-19).
 * Dati REALI da Room via HomeViewModel/EvoRepository: finché Room è vuota
 * le card mostrano gli stati vuoti/N-D onesti di SPEC-HOME — nessun dato finto.
 * Sorgente remota via RemoteSourceFactory su chiave build-time
 * (BuildConfig.SUPABASE_API_KEY): senza chiave resta NotConnected,
 * con chiave (setup di Nicola) parte il trasporto PostgREST reale.
 */
class MainActivity : ComponentActivity() {
    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Passo 406 (lotto 752, E30-a: estratto in CrashHandlerWiring,
        // comportamento invariato): registro dell'ultimo crash.
        CrashHandlerWiring.install(this)
        // Lotto 558: ensurer di sessione del repository, assegnato
        // piu' sotto quando il client Auth esiste; i provider della
        // sorgente remota lo leggono A OGNI LETTURA (mai alla
        // costruzione). Senza ensurer (lettura partita prima
        // dell'assegnazione) vale la config dalla sessione salvata,
        // come prima del lotto.
        // Lotto 753 (E30-a): costruzione estratta in RepositoryWiring
        // (createEvoRepository + RepositorySessionHolder), semantica
        // del lotto 558 invariata.
        val repoHolder = RepositorySessionHolder()
        val db = EvoDatabaseFactory.create(this)
        val repository = createEvoRepository(this, db, repoHolder)
        // Sync periodica WorkManager (politica SyncSchedule, KEEP: nessun duplicato ai riavvii).
        it.evoluzione.evo4.data.sync.EvoSyncScheduler.schedule(this)
        val settingsPrefsEarly = getSharedPreferences("evo4_settings", MODE_PRIVATE)
        val viewModel = HomeViewModel(repository) {
            it.evoluzione.evo4.ui.impostazioni.parseSettings(settingsPrefsEarly.getString("settings", null))
        }
        viewModel.load()
        // Passo 250: stessa chiave build-time del remoto anche per il lettore grezzi
        // (null senza chiave; con chiave il giro dichiara l'esito reale, RLS inclusa).
        val ghRawConfig = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring
            .configFromBuildKey(BuildConfig.SUPABASE_API_KEY)
        val ghRawReader = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring.createReader(ghRawConfig)
        // Passo 353 (obiettivo serale: accesso -> dati in Home): ponte
        // dalla sessione Auth salvata in Account (prefs «evo4_auth»,
        // stessa chiave dello store di AccountViewModel piu' sotto) al
        // lettore grezzi. I provider leggono la sessione A OGNI giro:
        // dopo il login in Account, i giri in Evoluzione viaggiano col
        // JWT dell'utente (header Authorization via trasporto, mai in
        // URL) e la policy RLS applicata il 2026-12-23 puo' concedere
        // la lettura; senza sessione valida resta la sola chiave e
        // l'esito reale dichiarato.
        val authPrefsEarly = it.evoluzione.evo4.data.security.SecurePrefs.encrypted(this, "evo4_auth")
        // Passo 414: rinnovo per il lettore grezzi assegnato piu'
        // sotto, quando il client Auth esiste (il provider del
        // lettore lo legge a ogni giro, mai alla costruzione).
        // Lotto 755 (E30-a): holder del rinnovo grezzi estratto in
        // GhRawSessionWiring (GhRawSessionHolder), semantica del
        // passo 414 invariata.
        val ghRawHolder = GhRawSessionHolder()
        // Lotto 514 (rilievo A verifica remota 826): ensurer unico
        // «sessione valida o rinnovata» per i percorsi autenticati
        // Neon (segnalino, workout, stato): assegnato piu' sotto
        // quando il client Auth esiste; i provider lo leggono a
        // ogni giro, mai alla costruzione. Senza ensurer (giro
        // partito prima dell'assegnazione) vale la config dalla
        // sessione salvata, come prima del lotto.
        // Lotto 754 (E30-a): holder + config assicurata estratti in
        // NeonSessionWiring (NeonSessionHolder), semantica dei
        // lotti 514/558 invariata.
        val neonHolder = NeonSessionHolder { authPrefsEarly.getString("session", null) }
        // Lotto 755 (E30-a): corpo della config di sessione grezzi
        // estratto in GhRawSessionWiring (ghRawSessionConfigProvider),
        // comportamento invariato; il nome locale resta per i provider.
        val ghRawSessionConfig = ghRawSessionConfigProvider { authPrefsEarly.getString("session", null) }
        // Passo 384: riferimenti ai ViewModel Aggiornamenti/Allegati
        // (costruiti piu' sotto) per le derivazioni checklist INC-01/
        // INC-10 in Evoluzione: i provider li leggono a ogni refresh,
        // mai al momento della costruzione (stato non ancora pronto
        // = derivazione assente, evidenza mai presunta).
        var aggiornamentiVmRef: AggiornamentiViewModel? = null
        var allegatiVmRef: AllegatiViewModel? = null
        // Passo 385: riferimenti ai ViewModel Backup/Storici (costruiti
        // piu' sotto) per le derivazioni checklist INC-03/INC-04.
        var backupVmRef: BackupViewModel? = null
        var storiciVmRef: StoriciViewModel? = null
        // Lotto 757 (E30-a): persistenza grezzi estratta in
        // GhRawPersistenceWiring (GhRawPersistence), chiavi e
        // semantica dei passi 399/419/423 invariate.
        val ghRawPersistence = GhRawPersistence { getSharedPreferences("evo4_ghraw", MODE_PRIVATE) }
        val evoluzioneViewModel = EvoluzioneViewModel(
            repository, it.evoluzione.evo4.data.health.HealthConnectReader(this),
            googleHealthRawReader = ghRawReader,
            googleHealthRawConfig = ghRawConfig,
            googleHealthRawReaderProvider = {
                it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring.createReader(
                    ghRawSessionConfig(),
                    sessionProvider = {
                        it.evoluzione.evo4.data.remote.deserializeAuthSession(
                            authPrefsEarly.getString("session", null))
                    },
                    sessionRefresher = { session -> ghRawHolder.refresher?.invoke(session) },
                )
            },
            googleHealthRawResumeReaderProvider = {
                // Passo 418: lettore con ripresa (stessa sessione e
                // stesso rinnovo del lettore ordinario): il giro
                // successivo a un parziale parte dalla pagina del
                // fallimento, senza rileggere le pagine conservate.
                it.evoluzione.evo4.data.googlehealth.GoogleHealthRawWiring.createResumeReader(
                    ghRawSessionConfig(),
                    sessionProvider = {
                        it.evoluzione.evo4.data.remote.deserializeAuthSession(
                            authPrefsEarly.getString("session", null))
                    },
                    sessionRefresher = { session -> ghRawHolder.refresher?.invoke(session) },
                )
            },
            googleHealthRawConfigProvider = ghRawSessionConfig,
            // Lotto 700 (E45 residuo c): profilo per il presunto del
            // motore nel dettaglio analisi del mattino in Evoluzione,
            // stessa fonte di Home/Diario/Andamento (lotti 693/696).
            morningProfileProvider = {
                it.evoluzione.evo4.ui.impostazioni.parseSettings(
                    settingsPrefsEarly.getString("settings", null))
            },
            // Lotto 497: segnalino «Aggiorna» on-demand su Neon
            // (refresh_requests): config letta a ogni chiamata dalla
            // sessione salvata in Account (JWT corrente o NO_SESSION).
            refreshSignalSender = {
                it.evoluzione.evo4.data.remote.RefreshRequestHttpClient({
                    neonHolder.configEnsured()
                }).send(it.evoluzione.evo4.data.remote.RefreshRequestFamily.BOTH)
            },
            // Lotto 837: Aggiorna DIRETTO sul Worker evo-canale
            // (POST /aggiorna-ora, JWT corrente a ogni chiamata):
            // sostituisce in manualRefresh il giro segnalino+poller.
            directRefreshCaller = {
                it.evoluzione.evo4.data.remote.DirectRefreshHttpClient({
                    neonHolder.configEnsured()
                }).poll()
            },
            // Lotto 839 (E79): delega «Collega chat pasti» — JWT
            // corrente (config assicurata) + token di sessione
            // salvato in Account, letti a ogni tocco.
            mealDelegateCaller = {
                it.evoluzione.evo4.data.remote.MealDelegateHttpClient({
                    val jwt = neonHolder.configEnsured().bearerToken
                    val sessionToken = it.evoluzione.evo4.data.remote.deserializeAuthSession(
                        authPrefsEarly.getString("session", null))?.refreshToken
                    if (jwt.isBlank() || sessionToken.isNullOrBlank()) null
                    else it.evoluzione.evo4.data.remote.MealDelegateCredentials(jwt, sessionToken)
                }).delegate()
            },
            // Lotti 499/500: invio schede/sedute locali verso Neon a
            // ogni «Aggiorna» manuale, con la sessione corrente.
            workoutSyncPusher = {
                val client = it.evoluzione.evo4.data.sync.WorkoutSyncHttpClient({
                    neonHolder.configEnsured()
                })
                client.send(repository.allPlans(), repository.allSessions())
            },
            // Lotto 503: ripristino schede/sedute da Neon nello stesso
            // «Aggiorna» (dopo l'invio, se completo): scarica le 6
            // tabelle e importa in locale SOLO gli id assenti, cosi'
            // un telefono nuovo ritrova lo storico dopo l'accesso.
            workoutPuller = {
                val client = it.evoluzione.evo4.data.sync.WorkoutPullHttpClient({
                    neonHolder.configEnsured()
                })
                val fetched = client.fetch()
                if (fetched.outcome != it.evoluzione.evo4.data.sync.WorkoutPullOutcome.FETCHED) {
                    fetched
                } else {
                    val plansToApply = it.evoluzione.evo4.data.sync.WorkoutPullLogic.plansToApply(
                        repository.allPlans().map { p -> p.id }.toSet(), fetched.plans)
                    val sessionsToApply = it.evoluzione.evo4.data.sync.WorkoutPullLogic.sessionsToApply(
                        repository.allSessions().map { s -> s.id }.toSet(), fetched.sessions)
                    for (plan in plansToApply) repository.savePlan(plan)
                    for (session in sessionsToApply) repository.saveSession(session)
                    fetched.copy(
                        plansApplied = plansToApply.size,
                        sessionsApplied = sessionsToApply.size,
                    )
                }
            },
            // Lotto 505: propagazione cancellazioni schede/sedute
            // verso Neon nello stesso «Aggiorna» (dopo l'invio
            // completo, prima del ripristino): il client rilegge
            // l'istantanea server e cancella solo le righe assenti
            // in locale; locale vuoto = blocco protezione storico.
            workoutDeleter = {
                val client = it.evoluzione.evo4.data.sync.WorkoutDeleteHttpClient({
                    neonHolder.configEnsured()
                })
                client.delete(repository.allPlans(), repository.allSessions())
            },
            // Lotto 918 (E102): propagazione cancellazioni pasti verso
            // Neon nello stesso «Aggiorna», con verifica dei conteggi.
            mealDeleter = {
                val client = it.evoluzione.evo4.data.sync.MealDeleteHttpClient({
                    neonHolder.configEnsured()
                })
                repository.propagateMealDeletions(client)
            },
            refreshSignalStatusReader = { requestId ->
                it.evoluzione.evo4.data.remote.RefreshRequestHttpClient({
                    neonHolder.configEnsured()
                }).status(requestId)
            },
            // Lotto 510: a giro «Aggiorna» finito (storico daily
            // scaricato) la Home si ricarica da sola dai dati locali.
            onManualRefreshCompleted = { viewModel.load() },
            // Lotto 927 (A8/T6-42): marca dell'ultimo giro completato,
            // persistita nelle prefs Diagnostica e letta da lei come
            // «ultimo aggiornamento» (mai piu' la data del watermark).
            onSyncApplied = { millis ->
                getSharedPreferences("evo4_diagnostica", MODE_PRIVATE).edit()
                    .putString("last_sync_applied_at",
                        it.evoluzione.evo4.ui.diagnostica.serializeLastSyncAppliedAt(millis))
                    .apply()
            },
            otaChecklistProvider = {
                val s = aggiornamentiVmRef?.state?.value
                if (s == null) null else deriveOtaChecklistEvidence(
                    s.ota.channelConnected, s.ota.available?.version?.versionCode, s.ota.installedCode,
                )
            },
            attachmentChecklistProvider = {
                val s = allegatiVmRef?.state?.value
                if (s == null) null else deriveAttachmentChecklistEvidence(
                    s.uploadsEnabled,
                    s.queue.count { it.state == UploadState.UPLOADED },
                    s.queue.count { it.state == UploadState.LOCAL_ONLY },
                    s.queue.count { it.state == UploadState.QUEUED },
                )
            },
            backupChecklistProvider = {
                val s = backupVmRef?.state?.value
                if (s == null) null else deriveBackupChecklistEvidence(
                    exportBuilt = s.exportJson.isNotEmpty(),
                    countsEmpty = s.counts.isEmpty,
                    checksumOk = s.exportJson.isNotEmpty() &&
                        verifyExport(s.exportJson).ok,
                )
            },
            storiciChecklistProvider = {
                val s = storiciVmRef?.state?.value
                if (s == null) null else deriveStoriciChecklistEvidence(
                    built = true,
                    weightRows = s.sections.getOrNull(0)?.rows?.size ?: 0,
                    mealRows = s.sections.getOrNull(1)?.rows?.size ?: 0,
                    workoutRows = s.sections.getOrNull(2)?.rows?.size ?: 0,
                )
            },
            // Passo 399: persistenza dello storico fallimenti grezzi su
            // SharedPreferences dedicate; il ViewModel carica una sola
            // volta e salva a ogni giro (loader/saver semplici, nessun
            // fully-qualified dentro lambda, regola del passo 385).
            rawFailureHistoryLoader = ghRawPersistence::loadFailureHistory,
            rawFailureHistorySaver = ghRawPersistence::saveFailureHistory,
            // Passo 419: persistenza della ripresa grezzi nelle stesse
            // SharedPreferences: un parziale sopravvive alla chiusura
            // dell'app e il giro successivo riprende dalla pagina del
            // fallimento anche dopo un riavvio; record null = chiave
            // rimossa (nessuna ripresa stantia).
            rawResumeLoader = ghRawPersistence::loadResume,
            rawResumeSaver = ghRawPersistence::saveResume,
            // Passo 423: persistenza dell'esito della ripresa grezzi
            // nelle stesse SharedPreferences (chiave per slot).
            rawResumeOutcomeLoader = ghRawPersistence::loadResumeOutcome,
            rawResumeOutcomeSaver = ghRawPersistence::saveResumeOutcome,
        )
        // Lotto 598: aggiornamento all'apertura — rilettura HC + Neon
        // sul posto e, solo se l'ultimo dato server e' fermo oltre la
        // soglia dichiarata in RefreshWaitLogic, richiesta on-demand.
        evoluzioneViewModel.refreshOnOpen()
        val detailViewModel = DetailViewModel(repository,
            // Lotto 696 (E45): profilo per il presunto motore in
            // Andamento, stessa fonte di Home e Diario (lotto 693).
            settingsProvider = {
                it.evoluzione.evo4.ui.impostazioni.parseSettings(
                    settingsPrefsEarly.getString("settings", null))
            })
        val allenamentoViewModel = AllenamentoViewModel(repository)
        val manualSessionViewModel = createManualSessionViewModel(this)
        manualSessionViewModel.load()
        // Passi 358/359/360 (fronte 7): monitoraggio in Allenamento.
        // Stato vero, tick persistiti in «evo4_monitor», risultato del
        // motore inoltrato al ManualSessionViewModel (vista
        // Rilevamenti + combacio allo stop manuale). Dal passo 360
        // l'host e' il servizio foreground SessionMonitorService
        // (tipo «health» come la sonda provata): ospita lui il
        // controller 357/359 (contapassi + client BLE HR dedicato,
        // ponte freschezza/watchdog) e persiste i tick; qui restano
        // gli hook di avvio/stop, SOLO espliciti dalla schermata.
        val monitorPrefs = getSharedPreferences("evo4_monitor", MODE_PRIVATE)
        val sessionMonitorViewModel = createSessionMonitorViewModel(monitorPrefs)
        sessionMonitorViewModel.serviceStartHook = { it.evoluzione.evo4.ui.sessioni.SessionMonitorService.start(this) }
        sessionMonitorViewModel.serviceStopHook = { it.evoluzione.evo4.ui.sessioni.SessionMonitorService.stop(this) }
        // Lotto 532: ritentativo della ripartenza fallita da evento di
        // sistema (segnale persistito dal ricevitore, decisione pura
        // in SessionServiceLogic): qui il contesto e' foreground,
        // l'avvio e' consentito; esito riuscito = segnale ripulito,
        // esito fallito = segnale conservato per la prossima apertura.
        if (it.evoluzione.evo4.ui.sessioni.SessionServiceLogic.shouldRetryPendingRestart(
                monitorPrefs.getBoolean("running", false),
                monitorPrefs.getBoolean(it.evoluzione.evo4.ui.sessioni.SessionServiceLogic.KEY_RESTART_PENDING, false),
            )
        ) {
            val retried = it.evoluzione.evo4.ui.sessioni.SessionMonitorService.start(this)
            if (retried) {
                monitorPrefs.edit()
                    .putBoolean(it.evoluzione.evo4.ui.sessioni.SessionServiceLogic.KEY_RESTART_PENDING, false)
                    .apply()
            }
        }
        sessionMonitorViewModel.onDetection = { result, ticks, running -> manualSessionViewModel.setMonitor(result, ticks, running) }
        sessionMonitorViewModel.load()
        // Passo 411: base FC a riposo REALE per l'analisi sforzo, dai
        // valori giornalieri locali (Room) dei 28 giorni prima di oggi
        // (RestingHrBaseLogic: >=7 giorni plausibili, altrimenti nessuna
        // base dichiarata). Calcolata una volta all'avvio e inoltrata a
        // entrambi i ViewModel sessioni; un fallimento di lettura lascia
        // la base assente (n.d.), mai un valore inventato.
        // Lotto 858 (E78 residuo): la stessa base FC a riposo serve
        // anche al provider profilo della chiusura seduta (TRIMP,
        // lotto 857) — conservata qui e letta a ogni chiusura; finché
        // il blocco sotto non la valorizza resta null (nessun TRIMP,
        // mai un valore inventato).
        var restingBaseForSeduta: Double? = null
        lifecycleScope.launch {
            runCatching {
                val todayBase = java.time.LocalDate.now()
                val snapsBase = repository.snapshotsBetween(
                    todayBase.minusDays(28).toString(), todayBase.minusDays(1).toString())
                val baseBpm = it.evoluzione.evo4.ui.sessioni.RestingHrBaseLogic.baseFromDailyValues(
                    snapsBase.mapNotNull { s -> s.value("resting_hr_bpm")?.let { v -> s.recordDate to v } },
                    todayBase.toString())
                restingBaseForSeduta = baseBpm?.toDouble()
                sessionMonitorViewModel.setRestingBase(baseBpm)
                manualSessionViewModel.setRestingBase(baseBpm)
            }
        }
        val sedutaViewModel = SedutaViewModel(repository)
        // Lotto 856 (E78 residuo — chiamante Android della chiusura
        // Cardio): tick del monitoraggio letti FRESCI dalla prefs
        // «evo4_monitor»/«ticks» a ogni chiusura e profilo dal Profilo
        // in app; anno di nascita o sesso assenti = provider nullo,
        // mai valori inventati (la via Cardio resta onestamente spenta).
        sedutaViewModel.monitorTicksProvider = {
            it.evoluzione.evo4.ui.sessioni.SessionMonitorLogic.parseTicks(
                monitorPrefs.getString("ticks", null) ?: "").first
        }
        sedutaViewModel.cardioProfileProvider = {
            val st = it.evoluzione.evo4.ui.impostazioni.parseSettings(
                settingsPrefsEarly.getString("settings", null))
            val age = it.evoluzione.evo4.ui.home.ageYearsAt(
                st.birthYear, java.time.LocalDate.now().toString())
            val male = when (st.sex) { "M" -> true; "F" -> false; else -> null }
            if (age != null && male != null) {
                it.evoluzione.evo4.ui.seduta.CardioProfileInput(age, male, st.heightCm, restingBaseForSeduta)
            } else null
        }
        val planEditViewModel = PlanEditViewModel(repository)
        // Passo 477: catalogo locale e fetcher Open Food Facts CONDIVISI
        // tra chat alimenti e ricerca nel modulo Diario (stessa ricerca,
        // nessuna duplicazione divergente).
        val sharedLocalCatalogProvider: () -> List<it.evoluzione.evo4.data.model.FoodItemRecord> = {
            parseBarcodeCatalog(getSharedPreferences("evo4_barcode", MODE_PRIVATE).getString("catalog", null)).map { f ->
                it.evoluzione.evo4.data.model.FoodItemRecord(
                    foodName = f.name, quantity = 100.0, quantityUnit = "g",
                    caloriesKcal = f.nutrients.kcalPer100, proteinG = f.nutrients.proteinG,
                    carbohydrateG = f.nutrients.carbsG, fatG = f.nutrients.fatG,
                    fiberG = f.nutrients.fiberG, brand = null)
            }
        }
        val sharedOffFetcher = it.evoluzione.evo4.ui.foodchat.OpenFoodFactsFetcher { query ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                // Lotto 776 (fratello E49, stessa classe del guasto
                // CI 1008 in FoodChatWiring): conn dichiarata fuori
                // dal blocco e disconnect in finally — prima non veniva mai
                // disconnessa. Stessi URL/timeout/esito.
                var conn: java.net.HttpURLConnection? = null
                try {
                    runCatching {
                        conn = java.net.URL(
                            it.evoluzione.evo4.ui.foodchat.openFoodFactsSearchUrl(query)
                        ).openConnection() as java.net.HttpURLConnection
                        conn?.connectTimeout = 10_000
                        conn?.readTimeout = 15_000
                        conn?.setRequestProperty("User-Agent", "EVO4/361 Android")
                        conn?.inputStream?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                } finally {
                    conn?.disconnect()
                }
            }
        }
        val diarioViewModel = DiarioViewModel(repository,
            localCatalogProvider = sharedLocalCatalogProvider,
            webFetcher = sharedOffFetcher,
            // Lotto 693 (E44): profilo per l'obiettivo-motore del Diario,
            // stessa fonte della Home (prefs impostazioni).
            settingsProvider = {
                it.evoluzione.evo4.ui.impostazioni.parseSettings(
                    settingsPrefsEarly.getString("settings", null))
            })
        lateinit var foodChatViewModel: FoodChatViewModel
        foodChatViewModel = createFoodChatViewModel(this, repository, sharedLocalCatalogProvider, sharedOffFetcher) { diarioViewModel.load() }
        val misuraViewModel = MisuraViewModel(repository)
        val altroViewModel = AltroViewModel(repository)
        val storiciViewModel = StoriciViewModel(repository)
        storiciVmRef = storiciViewModel
        val backupViewModel = BackupViewModel(repository)
        backupVmRef = backupViewModel
        val excelExportViewModel = createExcelExportViewModel(this)
        val jsonSchemaViewModel = createJsonSchemaViewModel(this)
        val importPreflightViewModel = createImportPreflightViewModel(this, repository)
        val aggiornamentiViewModel = createAggiornamentiViewModel(this)
        aggiornamentiVmRef = aggiornamentiViewModel
        // Lotto 916 (E98): checker del canale «APK Yoghi» — JWT
        // corrente letto a ogni controllo dalla sessione salvata
        // (pattern Aggiorna diretto, lotto 837).
        aggiornamentiViewModel.channelChecker = {
            it.evoluzione.evo4.data.remote.UpdateChannelHttpClient({
                neonHolder.configEnsured().bearerToken
            }).fetchLatest()
        }
        val allegatiViewModel = AllegatiViewModel()
        allegatiVmRef = allegatiViewModel
        val notificheViewModel = createNotificheViewModel(this)
        val sicurezzaViewModel = createSicurezzaViewModel(this)
        val cancellazioneViewModel = createCancellazioneViewModel(this, repository)
        val diagnosticaPrefs = getSharedPreferences("evo4_diagnostica", MODE_PRIVATE)
        val diagnosticaViewModel = DiagnosticaViewModel(object : DiagnosticaStore {
            override fun readRaw(): String? = diagnosticaPrefs.getString("prefs", null)
            override fun writeRaw(raw: String) {
                diagnosticaPrefs.edit().putString("prefs", raw).apply()
            }
        }, factsProvider = {
            // Fatti SOLO tecnici: versione/build installati, Android/API e
            // conteggi locali reali (Room). Nessun valore di salute passa
            // alla diagnostica (P0-47).
            // Lotto 801 (E66, T6-13): sync/fonti ORA cablate sui dati
            // reali — prima non veniva passato nulla e l'anteprima
            // dichiarava il falso («mai eseguita», «nessuna fonte») con
            // dati vivi. Sync = watermark change_log applicato; fonti =
            // fonti distinte presenti negli snapshot locali (solo nomi,
            // nessun valore).
            val today = java.time.LocalDate.now()
            val allSnapshots = repository.snapshotsBetween("2000-01-01", today.toString())
            val diagWatermark = repository.watermark()
            DiagnosticFacts(
                appVersionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                androidRelease = android.os.Build.VERSION.RELEASE ?: "",
                sdkInt = android.os.Build.VERSION.SDK_INT,
                localDays = allSnapshots.size,
                localPlans = repository.allPlans().size,
                syncStatusText = it.evoluzione.evo4.ui.diagnostica.diagnosticSyncStatusText(
                    it.evoluzione.evo4.ui.diagnostica.parseLastSyncAppliedAt(
                        diagnosticaPrefs.getString("last_sync_applied_at", null)),
                    diagWatermark.lastId, diagWatermark.lastChangedAt),
                sourceStatusTexts = it.evoluzione.evo4.ui.diagnostica.diagnosticSourceStatusTexts(
                    allSnapshots.flatMap { snap -> snap.values.values.map { rec -> rec.source } }),
                // Passo 406: ultimo crash conservato dal gestore in
                // onCreate (prefs Diagnostica, chiave «last_crash»):
                // entra in anteprima come «Ultimo errore» (redatto da
                // Diagnostica); nessun crash registrato = null.
                // Lotto 701 (E42): accanto al crash (con data/ora) la
                // Diagnostica dichiara anche l'ultimo RINVIO di avvio
                // del monitoraggio («last_deferral»), che non e' un
                // crash e non va confuso con esso.
                lastErrorText = listOfNotNull(
                    it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.crashRecordText(
                        it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.parseCrashRecord(
                            diagnosticaPrefs.getString("last_crash", null))),
                    diagnosticaPrefs.getString("last_deferral", null),
                ).joinToString(" · ").ifEmpty { null },
            )
        }, ocrRecordProvider = {
            // Lotto 620 (E4-ter): lettura del record OCR scritto dal
            // lotto 617 (stessa prefs, chiave «last_ocr»): la sezione
            // Diagnostica ora MOSTRA righe grezze + classificazione,
            // leggibili a vista e da remoto.
            diagnosticaPrefs.getString("last_ocr", null)
        }, geminiRecordProvider = {
            // Lotto 767 (E49-b): ultimo esito Gemini (solo metadati).
            diagnosticaPrefs.getString("last_gemini", null)
        })
        val registroViewModel = createRegistroViewModel(this)
        val misurePersViewModel = createMisurePersViewModel(this)
        val pianificazioneViewModel = createPianificazioneViewModel(this, repository)
        val sostituzioniViewModel = createSostituzioniViewModel(this)
        val cardioViewModel = createCardioViewModel(this)
        val ocrViewModel = createOcrViewModel(this)
        val ocrLabelViewModel = createOcrLabelViewModel(this)
        val barcodeViewModel = createBarcodeViewModel(this)
        val foodSearchViewModel = createFoodSearchViewModel(this)
        val weightLossViewModel = createWeightLossViewModel(this)
        val chartsViewModel = createChartsViewModel(this)
        val hcGranularityViewModel = createHcGranularityViewModel(this)
        val hcHistorySyncViewModel = createHcHistorySyncViewModel(this)
        val freshnessViewModel = createFreshnessViewModel(this)
        val accessibilityViewModel = createAccessibilityViewModel(this)
        val personalizationViewModel = createPersonalizationViewModel(this)
        val perceivedLoadViewModel = createPerceivedLoadViewModel(this)
        val formulasViewModel = createFormulasViewModel(this)
        val syncStatusViewModel = createSyncStatusViewModel(this)
        val chatGuideViewModel = createChatGuideViewModel(this)
        val screenshotQaViewModel = createScreenshotQaViewModel(this)
        val masterFlowsViewModel = createMasterFlowsViewModel(this)
        val acceptanceGatesViewModel = createAcceptanceGatesViewModel(this)
        val widgetShortcutsViewModel = createWidgetShortcutsViewModel(this)
        val checklistEvidenceViewModel = createChecklistEvidenceViewModel(this)
        val deviceTestReadinessViewModel = createDeviceTestReadinessViewModel(this)
        val remoteNoveltiesViewModel = createRemoteNoveltiesViewModel(this)
        val mealCopyViewModel = createMealCopyViewModel(this)
        val accountViewModel = createAccountViewModel(this, ghRawHolder, repoHolder, neonHolder)
        val impostazioniViewModel = createImpostazioniViewModel(this)
        val settingsGroupsViewModel = createSettingsGroupsViewModel(this)
        val pkgInfo = try {
            packageManager.getPackageInfo(packageName, 0)
        } catch (e: Exception) {
            null
        }
        val installedVersionName: String? = pkgInfo?.versionName
        val installedVersionCode: Long = pkgInfo?.longVersionCode ?: 0L
        setContent {
            // Launcher permessi Health Connect (passo 29): contratto ufficiale
            // connect-client 1.1.0; l'esito (permessi realmente concessi) va al
            // ViewModel, che dichiara lo stato senza leggere/scrivere dati.
            val hcPermissionLauncher = rememberLauncherForActivityResult(
                PermissionController.createRequestPermissionResultContract()
            ) { granted -> evoluzioneViewModel.onHealthConnectPermissionsResult(granted) }
            // BLE battito live (passo 238): client creato una volta; scan/
            // connessione attivi solo con la schermata Seduta visibile.
            val bleClient = remember { it.evoluzione.evo4.data.ble.AndroidBleHeartRateClient(this) }
            val blePhase by bleClient.phase.collectAsState()
            val bleStats by bleClient.stats.collectAsState()
            val bleEverConnected by bleClient.everConnected.collectAsState()
            val blePermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestMultiplePermissions()
            ) { bleClient.start() }
            EvoTheme {
                var showEvoluzione by remember { mutableStateOf(false) }
                var showAllenamento by remember { mutableStateOf(false) }
                // Lotto 528: «Cambia programma» dalla Home apre
                // Allenamento con la scelta giornata gia' visibile.
                var allenamentoDayPicker by remember { mutableStateOf(false) }
                // Lotto 871 (K3/K4): tipo preselezionato in Allenamento
                // dalle rotte distinte Dashboard (lotto 869).
                var allenamentoTipo by remember { mutableStateOf(it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI) }
                var showSeduta by remember { mutableStateOf(false) }
                var showSchede by remember { mutableStateOf(false) }
                var showDiario by remember { mutableStateOf(false) }
                var showAltro by remember { mutableStateOf(false) }
                var showStorici by remember { mutableStateOf(false) }
                var showBackup by remember { mutableStateOf(false) }
                var showAggiornamenti by remember { mutableStateOf(false) }
                var showAccount by remember { mutableStateOf(false) }
                var showAllegati by remember { mutableStateOf(false) }
                var showNotifiche by remember { mutableStateOf(false) }
                var showSicurezza by remember { mutableStateOf(false) }
                var showCancellazione by remember { mutableStateOf(false) }
                var showDiagnostica by remember { mutableStateOf(false) }
                var showRegistro by remember { mutableStateOf(false) }
                var showMisurePers by remember { mutableStateOf(false) }
                var showPianificazione by remember { mutableStateOf(false) }
                var showSostituzioni by remember { mutableStateOf(false) }
                var showCardio by remember { mutableStateOf(false) }
                var showOcr by remember { mutableStateOf(false) }
                var showOcrLabel by remember { mutableStateOf(false) }
                var showBarcode by remember { mutableStateOf(false) }
                var showMealCopy by remember { mutableStateOf(false) }
                var showFoodSearch by remember { mutableStateOf(false) }
                var showDimagrimento by remember { mutableStateOf(false) }
                var showGrafici by remember { mutableStateOf(false) }
                var showHcGranularita by remember { mutableStateOf(false) }
                var showHcSync by remember { mutableStateOf(false) }
                var showFreschezza by remember { mutableStateOf(false) }
                var showAccessibilita by remember { mutableStateOf(false) }
                var showPersonalizzazione by remember { mutableStateOf(false) }
                var showCarico by remember { mutableStateOf(false) }
                var showFormule by remember { mutableStateOf(false) }
                var showStatoSync by remember { mutableStateOf(false) }
                var showGuidaChat by remember { mutableStateOf(false) }
                var showScreenshotQa by remember { mutableStateOf(false) }
                var showFlussiMaestro by remember { mutableStateOf(false) }
                var showAccettazione by remember { mutableStateOf(false) }
                var showWidget by remember { mutableStateOf(false) }
                var showProve by remember { mutableStateOf(false) }
                var showPianoCollaudo by remember { mutableStateOf(false) }
                var showChecklistRemota by remember { mutableStateOf(false) }
                var showImpostazioni by remember { mutableStateOf(false) }
                var showMisura by remember { mutableStateOf(false) }
                var misuraFocusWater by remember { mutableStateOf(false) }
                var detailKind by remember { mutableStateOf<DetailKind?>(null) }
                val currentDetail = detailKind
                var showQuickAddGlobal by remember { mutableStateOf(false) }
                // Lotto 910 (E94, scheda n. 16): avvio SEMPRE sulla
                // Dashboard (EvoStartDestination) — il flag nasce
                // attivo; Oggi resta a un tap sulla barra.
                var showDashboard by remember { mutableStateOf(true) }
                // Barra FISSA mockup 27 (scelta di Nicola 2026-12-27
                // 17:18): sempre visibile, nessun stato di visibilita'.
                // Passo 473: barra fluttuante a livello di contenitore app.
                val closeAllScreens: () -> Unit = { showDashboard = false; showEvoluzione = false; showAllenamento = false; showSeduta = false; showSchede = false; showDiario = false; showAltro = false; showStorici = false; showBackup = false; showAggiornamenti = false; showAccount = false; showAllegati = false; showNotifiche = false; showSicurezza = false; showCancellazione = false; showDiagnostica = false; showRegistro = false; showMisurePers = false; showPianificazione = false; showSostituzioni = false; showCardio = false; showOcr = false; showOcrLabel = false; showBarcode = false; showMealCopy = false; showFoodSearch = false; showDimagrimento = false; showGrafici = false; showHcGranularita = false; showHcSync = false; showFreschezza = false; showAccessibilita = false; showPersonalizzazione = false; showCarico = false; showFormule = false; showStatoSync = false; showGuidaChat = false; showScreenshotQa = false; showFlussiMaestro = false; showAccettazione = false; showWidget = false; showProve = false; showPianoCollaudo = false; showChecklistRemota = false; showImpostazioni = false; showMisura = false; detailKind = null }
                val barSelectedRoute = when {
                    showAllenamento || showSeduta || showSchede -> "allenamento"
                    showDashboard -> "dashboard"
                    showDiario -> "diario"
                    showAltro || showEvoluzione || showStorici || showBackup || showAggiornamenti ||
                        showAccount || showImpostazioni || showMisura || currentDetail != null -> "altro"
                    else -> "oggi"
                }
                val barNavigate: (String) -> Unit = { route ->
                    closeAllScreens()
                    when (route) {
                        "dashboard" -> { viewModel.load(); showDashboard = true }
                        "allenamento" -> { allenamentoDayPicker = false; allenamentoViewModel.load(); showAllenamento = true }
                        // Lotto 869 (K7): rotte distinte Cardio/Pesi dai
                        // Minuti attivi Dashboard — aprono Allenamento
                        // (preselezione del tipo col selettore K3/K4).
                        "allenamento-cardio", "allenamento-pesi" -> { allenamentoDayPicker = false; allenamentoTipo = if (route == "allenamento-cardio") it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO else it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI; allenamentoViewModel.load(); showAllenamento = true }
                        "diario" -> { diarioViewModel.load(); foodChatViewModel.load(); showDiario = true }
                        "altro" -> { altroViewModel.load(); showAltro = true }
                        "misura", "acqua" -> { misuraFocusWater = route == "acqua"; misuraViewModel.load(); showMisura = true }
                        "evoluzione" -> { evoluzioneViewModel.load(); showEvoluzione = true }
                        else -> viewModel.load()
                    }
                }
                // Lotto 769 (E51, T6-04): Indietro di sistema sulle
                // superfici figlie di Altro con rilievo (Evoluzione
                // provata, Storici figlia, Impostazioni da riverificare
                // sulla 971) = stesso esito dell'Indietro in-app (hub
                // Altro), mai uscita dall'app.
                androidx.activity.compose.BackHandler(enabled = showEvoluzione) {
                    showEvoluzione = false; altroViewModel.load(); showAltro = true
                }
                androidx.activity.compose.BackHandler(enabled = showStorici) {
                    showStorici = false; altroViewModel.load(); showAltro = true
                }
                androidx.activity.compose.BackHandler(enabled = showImpostazioni) {
                    showImpostazioni = false; altroViewModel.load(); showAltro = true
                }
                // Lotto 800 (E65, T6-12): stessa classe su TUTTE le figlie
                // di Altro renderizzate qui — l'Indietro di sistema replica
                // l'Indietro in-app (hub Altro), mai l'uscita dall'app.
                // Censimento metodo K nel manifesto 800-801: una sola di
                // queste superfici e' aperta per volta (catena else-if).
                androidx.activity.compose.BackHandler(enabled = showAllegati || showNotifiche ||
                    showSicurezza || showCancellazione || showDiagnostica || showRegistro ||
                    showMisurePers || showPianificazione || showSostituzioni || showCardio ||
                    showOcr || showOcrLabel || showBarcode || showMealCopy || showFoodSearch ||
                    showDimagrimento || showGrafici || showAggiornamenti || showBackup) {
                    showAllegati = false; showNotifiche = false; showSicurezza = false
                    showCancellazione = false; showDiagnostica = false; showRegistro = false
                    showMisurePers = false; showPianificazione = false; showSostituzioni = false
                    showCardio = false; showOcr = false; showOcrLabel = false; showBarcode = false
                    showMealCopy = false; showFoodSearch = false; showDimagrimento = false
                    showGrafici = false; showAggiornamenti = false; showBackup = false
                    altroViewModel.load(); showAltro = true
                }
                // Lotto 800 (E65): Misura — l'Indietro in-app torna a Oggi.
                androidx.activity.compose.BackHandler(enabled = showMisura) {
                    showMisura = false; viewModel.load()
                }
                // Lotto 800 (E65): Schede/Seduta — l'Indietro in-app torna
                // alla superficie Allenamento (che resta aperta sotto).
                androidx.activity.compose.BackHandler(enabled = showSchede || showSeduta) {
                    showSchede = false; showSeduta = false; allenamentoViewModel.load()
                }
                // Lotti 522-525: la catena delle schermate secondarie vive
                // nella funzione membro SecondaryScreensSection (Evo4Root
                // aveva superato il limite JVM di 64 KB per metodo, CI 830);
                // qui resta solo la scelta di quale schermata e' aperta.
                val secondaryId: String? = when {
                    showHcGranularita -> "hcGranularita"
                    showHcSync -> "hcSync"
                    showFreschezza -> "freschezza"
                    showAccessibilita -> "accessibilita"
                    showPersonalizzazione -> "personalizzazione"
                    showCarico -> "carico"
                    showFormule -> "formule"
                    showStatoSync -> "statoSync"
                    showFlussiMaestro -> "flussiMaestro"
                    showAccettazione -> "accettazione"
                    showWidget -> "widget"
                    showProve -> "prove"
                    showPianoCollaudo -> "pianoCollaudo"
                    showChecklistRemota -> "checklistRemota"
                    showScreenshotQa -> "screenshotQa"
                    showGuidaChat -> "guidaChat"
                    showAccount -> "account"
                    else -> null
                }
                // Lotto 800 (E65, T6-12): Indietro di sistema sulle
                // superfici secondarie tecniche (Account inclusa) =
                // stesso esito dell'Indietro in-app (onBackToAltro: chiude
                // la superficie e apre l'hub Altro), mai uscita dall'app.
                androidx.activity.compose.BackHandler(enabled = secondaryId != null) {
                    when (secondaryId) {
                        "hcGranularita" -> showHcGranularita = false
                        "hcSync" -> showHcSync = false
                        "freschezza" -> showFreschezza = false
                        "accessibilita" -> showAccessibilita = false
                        "personalizzazione" -> showPersonalizzazione = false
                        "carico" -> showCarico = false
                        "formule" -> showFormule = false
                        "statoSync" -> showStatoSync = false
                        "flussiMaestro" -> showFlussiMaestro = false
                        "accettazione" -> showAccettazione = false
                        "widget" -> showWidget = false
                        "prove" -> showProve = false
                        "pianoCollaudo" -> showPianoCollaudo = false
                        "checklistRemota" -> showChecklistRemota = false
                        "screenshotQa" -> showScreenshotQa = false
                        "guidaChat" -> showGuidaChat = false
                        "account" -> showAccount = false
                    }
                    altroViewModel.load(); showAltro = true
                }
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize()) {
                // Barra fissa 27: distanza inferiore piena sempre
                // (barContentClearanceDp), cosi' l'ultima riga di ogni
                // schermata resta sopra la barra sempre visibile.
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().padding(
                        bottom = it.evoluzione.evo4.ui.home.barContentClearanceDp(true, false).dp)) {
                if (showDashboard) {
                    val dashHomeState by viewModel.state.collectAsState()
                    val currentDash = dashHomeState
                    if (currentDash == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val dashEvoState by evoluzioneViewModel.state.collectAsState()
                        it.evoluzione.evo4.ui.home.DashboardScreen(
                            currentDash.copy(refreshLastUpdateText = dashEvoState?.lastSourceUpdateText),
                            refreshStatusText = it.evoluzione.evo4.ui.home.HomeRefreshBarLogic.rowStatusText(
                                dashEvoState?.manualRefreshRunning ?: false, dashEvoState?.manualRefreshText),
                            onRefresh = { evoluzioneViewModel.manualRefresh() },
                            onNavigate = { route ->
                                // Lotto 804 (E68/V4-01): le rotte di
                                // dettaglio della Dashboard (Peso e
                                // Salute·Sonno -> «andamento») si aprono
                                // col percorso dettaglio della Home;
                                // barNavigate non le gestisce e cadeva su
                                // Oggi. Le altre rotte restano a barNavigate.
                                val kind = it.evoluzione.evo4.ui.detail.DetailKind.fromRoute(route)
                                if (kind != null) {
                                    closeAllScreens()
                                    detailViewModel.load()
                                    detailKind = kind
                                } else barNavigate(route)
                            })
                    }
                } else if (showMisura) {
                    val misuraState by misuraViewModel.state.collectAsState()
                    val currentMisura = misuraState
                    if (currentMisura == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        MisuraScreen(currentMisura,
                            focusWater = misuraFocusWater,
                            onBack = { showMisura = false; viewModel.load() },
                            onSaveWeight = { misuraViewModel.saveWeight(it) },
                            onAddWater = { misuraViewModel.addWater(it) })
                    }
                } else if (showImpostazioni) {
                    val impostazioniState by impostazioniViewModel.state.collectAsState()
                    val currentImpostazioni = impostazioniState
                    if (currentImpostazioni == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val groupsState by settingsGroupsViewModel.state.collectAsState()
                        // Lotto 689: in questo ramo `this` e' il BoxScope del
                        // contenitore, non un Context: il Context per le prefs
                        // cifrate viene da LocalContext (fix compilazione CI 941).
                        val geminiPrefsContext = androidx.compose.ui.platform.LocalContext.current
                        // Lotto 657: chiave Gemini di Nicola (prefs
                        // dedicate sul telefono; qui solo presenza e
                        // salvataggio/cancellazione, mai il valore in UI).
                        var geminiKeyPresent by androidx.compose.runtime.remember {
                            androidx.compose.runtime.mutableStateOf(
                                it.evoluzione.evo4.ui.foodchat.normalizeGeminiKey(
                                    it.evoluzione.evo4.data.security.SecurePrefs.encrypted(geminiPrefsContext, "evo4_gemini").getString("api_key", null)) != null)
                        }
                        ImpostazioniScreen(currentImpostazioni,
                            geminiKeyPresent = geminiKeyPresent,
                            onSaveGeminiKey = { raw ->
                                val key = it.evoluzione.evo4.ui.foodchat.normalizeGeminiKey(raw)
                                if (key != null) {
                                    it.evoluzione.evo4.data.security.SecurePrefs.encrypted(geminiPrefsContext, "evo4_gemini").edit()
                                        .putString("api_key", key).apply()
                                    geminiKeyPresent = true
                                    true
                                } else false
                            },
                            onClearGeminiKey = {
                                it.evoluzione.evo4.data.security.SecurePrefs.encrypted(geminiPrefsContext, "evo4_gemini").edit()
                                    .remove("api_key").apply()
                                geminiKeyPresent = false
                            },
                            onBack = { showImpostazioni = false; altroViewModel.load(); showAltro = true },
                            onSave = { s, w, kg -> impostazioniViewModel.save(s, w, kg) },
                            onSaveProfile = { h, y, s, w -> impostazioniViewModel.saveProfile(h, y, s, w) },
                            onSaveMacroGoals = { p, c, f -> impostazioniViewModel.saveMacroGoals(p, c, f) },
                            groupsState = groupsState,
                            onSetGroupsQuery = { settingsGroupsViewModel.setQuery(it) },
                            onClearGroupsQuery = { settingsGroupsViewModel.clearQuery() },
                            onSetEntryState = { k, st -> settingsGroupsViewModel.setEntryState(k, st) },
                            onRemoveEntryState = { settingsGroupsViewModel.removeEntryState(it) },
                            onSetMeasuredMaxHr = { impostazioniViewModel.setMeasuredMaxHr(it) },
                            onSetEstimatedMaxHr = { impostazioniViewModel.setEstimatedMaxHr(it) },
                            onClearMaxHr = { impostazioniViewModel.clearMaxHr() })
                    }
                } else if (showAllegati) {
                    val allegatiState by allegatiViewModel.state.collectAsState()
                    val currentAllegati = allegatiState
                    if (currentAllegati == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        AllegatiScreen(currentAllegati,
                            onBack = { showAllegati = false; altroViewModel.load(); showAltro = true })
                    }
                } else if (showNotifiche) {
                    val notificheState by notificheViewModel.state.collectAsState()
                    val currentNotifiche = notificheState
                    if (currentNotifiche == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        NotificheScreen(currentNotifiche,
                            onBack = { showNotifiche = false; altroViewModel.load(); showAltro = true },
                            onToggleCategory = { cat, enabled -> notificheViewModel.toggleCategory(cat, enabled) },
                            onSetQuietEnabled = { notificheViewModel.setQuietEnabled(it) },
                            onSetShowPreview = { notificheViewModel.setShowPreview(it) },
                            onSaveQuietWindow = { s, e -> notificheViewModel.saveQuietWindow(s, e) })
                    }
                } else if (showSicurezza) {
                    val sicurezzaState by sicurezzaViewModel.state.collectAsState()
                    val currentSicurezza = sicurezzaState
                    if (currentSicurezza == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        SicurezzaScreen(currentSicurezza,
                            onBack = { showSicurezza = false; altroViewModel.load(); showAltro = true },
                            onSetupPin = { pin, confirm -> sicurezzaViewModel.setupPin(pin, confirm) },
                            onDisableLock = { sicurezzaViewModel.disableLock(it) },
                            onSelectBiometria = { sicurezzaViewModel.selectBiometria() },
                            onSetAutoLock = { sicurezzaViewModel.setAutoLock(it) })
                    }
                } else if (showCancellazione) {
                    val cancellazioneState by cancellazioneViewModel.state.collectAsState()
                    val currentCancellazione = cancellazioneState
                    if (currentCancellazione == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        CancellazioneScreen(currentCancellazione,
                            onBack = { showCancellazione = false; altroViewModel.load(); showAltro = true },
                            onConfirmDeletion = { cancellazioneViewModel.confirmDeletion(it) },
                            onUndoDeletion = { cancellazioneViewModel.undoDeletion() })
                    }
                } else if (showDiagnostica) {
                    val diagnosticaState by diagnosticaViewModel.state.collectAsState()
                    val currentDiagnostica = diagnosticaState
                    if (currentDiagnostica == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        DiagnosticaScreen(currentDiagnostica,
                            onBack = { showDiagnostica = false; altroViewModel.load(); showAltro = true },
                            onSetCrashEnabled = { diagnosticaViewModel.setCrashEnabled(it) },
                            onClearEvents = { diagnosticaViewModel.clearEvents() },
                            onCopyPreview = { diagnosticaViewModel.copyPreview() },
                            onCopyOcrExport = { diagnosticaViewModel.copyOcrExport() })
                    }
                } else if (showRegistro) {
                    val registroState by registroViewModel.state.collectAsState()
                    val currentRegistro = registroState
                    if (currentRegistro == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        RegistroScreen(currentRegistro,
                            onBack = { showRegistro = false; altroViewModel.load(); showAltro = true },
                            onSetFilterEntity = { registroViewModel.setFilterEntity(it) },
                            onSetFilterQuery = { registroViewModel.setFilterQuery(it) })
                    }
                } else if (showMisurePers) {
                    val misurePersState by misurePersViewModel.state.collectAsState()
                    val currentMisurePers = misurePersState
                    if (currentMisurePers == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        MisurePersScreen(currentMisurePers,
                            onBack = { showMisurePers = false; altroViewModel.load(); showAltro = true },
                            onSetFilterCategory = { misurePersViewModel.setFilterCategory(it) },
                            onSetFilterQuery = { misurePersViewModel.setFilterQuery(it) },
                            onSetActiveOnly = { misurePersViewModel.setActiveOnly(it) },
                            onAddDefinition = { misurePersViewModel.addDefinition(it) },
                            onSetActive = { code, active -> misurePersViewModel.setActive(code, active) },
                            onSelectValueCode = { misurePersViewModel.setSelectedValueCode(it) },
                            onAddValue = { code, input, day -> misurePersViewModel.addValue(code, input, day) })
                    }
                } else if (showPianificazione) {
                    val pianificazioneState by pianificazioneViewModel.state.collectAsState()
                    val currentPianificazione = pianificazioneState
                    if (currentPianificazione == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        PianificazioneScreen(currentPianificazione,
                            onBack = { showPianificazione = false; altroViewModel.load(); showAltro = true },
                            onSetWeekIndex = { pianificazioneViewModel.setWeekIndex(it) },
                            onSetCycleWeeks = { pianificazioneViewModel.setCycleWeeks(it) },
                            onAddLoad = { pianificazioneViewModel.addLoad(it) },
                            onRemoveLoad = { pianificazioneViewModel.removeLoad(it) })
                    }
                } else if (showSostituzioni) {
                    val sostituzioniState by sostituzioniViewModel.state.collectAsState()
                    val currentSostituzioni = sostituzioniState
                    if (currentSostituzioni == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        SostituzioniScreen(currentSostituzioni,
                            onBack = { showSostituzioni = false; altroViewModel.load(); showAltro = true },
                            onSelectExercise = { sostituzioniViewModel.selectExercise(it) },
                            onAddEntry = { sostituzioniViewModel.addEntry(it) },
                            onRemoveEntry = { sostituzioniViewModel.removeEntry(it) })
                    }
                } else if (showCardio) {
                    val cardioState by cardioViewModel.state.collectAsState()
                    val currentCardio = cardioState
                    if (currentCardio == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        CardioScreen(currentCardio,
                            onBack = { showCardio = false; altroViewModel.load(); showAltro = true },
                            onAddSession = { cardioViewModel.addSession(it) },
                            onRemoveSession = { cardioViewModel.removeSession(it) })
                    }
                } else if (showOcr) {
                    val ocrState by ocrViewModel.state.collectAsState()
                    val currentOcr = ocrState
                    if (currentOcr == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        OcrScreen(currentOcr,
                            onBack = { showOcr = false; altroViewModel.load(); showAltro = true },
                            onInterpret = { ocrViewModel.interpret(it) },
                            onConfirm = { ocrViewModel.confirm(it) },
                            onCorrect = { pos, name, sets, reps, weight -> ocrViewModel.correct(pos, name, sets, reps, weight) },
                            onDiscard = { ocrViewModel.discard(it) },
                            onEngineResult = { blocks, error -> ocrViewModel.interpretFromEngine(blocks, error) },
                            onImportPlan = { name, day ->
                                lifecycleScope.launch {
                                    val existingPlans = repository.allPlans()
                                    ocrViewModel.importPlan(name, day, existingPlans) { plan ->
                                        lifecycleScope.launch { repository.savePlan(plan) }
                                    }
                                }
                            })
                    }
                } else if (showOcrLabel) {
                    val ocrLabelState by ocrLabelViewModel.state.collectAsState()
                    val currentOcrLabel = ocrLabelState
                    if (currentOcrLabel == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        OcrLabelScreen(currentOcrLabel,
                            onBack = { showOcrLabel = false; altroViewModel.load(); showAltro = true },
                            onInterpret = { ocrLabelViewModel.interpret(it) },
                            onConfirm = { ocrLabelViewModel.confirm() },
                            onCorrect = { name, nutrients -> ocrLabelViewModel.correct(name, nutrients) },
                            onDiscard = { ocrLabelViewModel.discard() },
                            onImportMeal = { date, type, grams ->
                                lifecycleScope.launch {
                                    val existingMeals = repository.allLocalMeals()
                                    ocrLabelViewModel.importMeal(date, type, grams,
                                        existingMeals = existingMeals,
                                        onCatalogEntry = { entry ->
                                        val prefs = getSharedPreferences("evo4_foodchat", MODE_PRIVATE)
                                        val merged = it.evoluzione.evo4.ui.foodchat.mergeChatFoods(
                                            it.evoluzione.evo4.ui.foodchat.parseChatFoods(prefs.getString("foods", null)),
                                            listOf(entry))
                                        prefs.edit().putString("foods",
                                            it.evoluzione.evo4.ui.foodchat.serializeChatFoods(merged)).apply()
                                    }) { meal ->
                                        lifecycleScope.launch { repository.saveMeal(meal) }
                                    }
                                }
                            })
                    }
                } else if (showBarcode) {
                    val barcodeState by barcodeViewModel.state.collectAsState()
                    val currentBarcode = barcodeState
                    if (currentBarcode == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        BarcodeScreen(currentBarcode,
                            onBack = { showBarcode = false; altroViewModel.load(); showAltro = true },
                            onLookup = { barcodeViewModel.lookup(it) },
                            onAssociate = { code, name, nutrients -> barcodeViewModel.associate(code, name, nutrients) },
                            onRemove = { barcodeViewModel.remove(it) })
                    }
                } else if (showMealCopy) {
                    val mealCopyState by mealCopyViewModel.state.collectAsState()
                    val currentMealCopy = mealCopyState
                    if (currentMealCopy == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        MealCopyScreen(currentMealCopy,
                            onBack = { showMealCopy = false; altroViewModel.load(); showAltro = true },
                            onAddItem = { name, qty, unit, kcal, protein, carbs, fat, fiber, brand ->
                                mealCopyViewModel.addSourceItem(name, qty, unit, kcal, protein, carbs, fat, fiber, brand) },
                            onRemoveItem = { mealCopyViewModel.removeSourceItem(it) },
                            onSetMealType = { mealCopyViewModel.setSourceMealType(it) },
                            onCopySource = { mealCopyViewModel.copySource(it) },
                            onSaveTemplate = { mealCopyViewModel.saveTemplateFromSource(it) },
                            onApplyTemplate = { name, date, useType -> mealCopyViewModel.applyTemplate(name, date, useType) },
                            onRemoveTemplate = { mealCopyViewModel.removeTemplate(it) })
                    }
                } else if (showFoodSearch) {
                    val foodSearchState by foodSearchViewModel.state.collectAsState()
                    val currentFoodSearch = foodSearchState
                    if (currentFoodSearch == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        FoodSearchScreen(currentFoodSearch,
                            onBack = { showFoodSearch = false; altroViewModel.load(); showAltro = true },
                            onSearch = { foodSearchViewModel.search(it) },
                            onUseFood = { foodSearchViewModel.useFood(it) },
                            onToggleFavorite = { foodSearchViewModel.toggleFavorite(it) })
                    }
                } else if (showDimagrimento) {
                    val weightLossState by weightLossViewModel.state.collectAsState()
                    val currentWeightLoss = weightLossState
                    if (currentWeightLoss == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        WeightLossScreen(currentWeightLoss,
                            onBack = { showDimagrimento = false; altroViewModel.load(); showAltro = true },
                            onAddWeight = { date, kg, source -> weightLossViewModel.addWeight(date, kg, source) },
                            onRemoveWeight = { weightLossViewModel.removeWeight(it) },
                            onSetTarget = { weightLossViewModel.setTarget(it) },
                            onClearTarget = { weightLossViewModel.clearTarget() },
                            onAddPhoto = { date, ref, note -> weightLossViewModel.addPhoto(date, ref, note) },
                            onRemovePhoto = { weightLossViewModel.removePhoto(it) })
                    }
                } else if (showGrafici) {
                    val chartsState by chartsViewModel.state.collectAsState()
                    val currentCharts = chartsState
                    if (currentCharts == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        ChartsScreen(currentCharts,
                            onBack = { showGrafici = false; altroViewModel.load(); showAltro = true },
                            onAddPoint = { date, value -> chartsViewModel.addPoint(date, value) },
                            onRemovePoint = { chartsViewModel.removePoint(it) },
                            onSetPeriod = { chartsViewModel.setPeriod(it) },
                            onSetEndDate = { chartsViewModel.setEndDate(it) })
                    }
                } else if (secondaryId != null) {
                    SecondaryScreensSection(secondaryId,
                        hcGranularityViewModel, hcHistorySyncViewModel, freshnessViewModel, accessibilityViewModel, personalizationViewModel, perceivedLoadViewModel, formulasViewModel, syncStatusViewModel, masterFlowsViewModel, acceptanceGatesViewModel, widgetShortcutsViewModel, checklistEvidenceViewModel, deviceTestReadinessViewModel, remoteNoveltiesViewModel, screenshotQaViewModel, chatGuideViewModel, accountViewModel,
                        onBackToAltro = { id ->
                            when (id) {
                                "hcGranularita" -> showHcGranularita = false
                                "hcSync" -> showHcSync = false
                                "freschezza" -> showFreschezza = false
                                "accessibilita" -> showAccessibilita = false
                                "personalizzazione" -> showPersonalizzazione = false
                                "carico" -> showCarico = false
                                "formule" -> showFormule = false
                                "statoSync" -> showStatoSync = false
                                "flussiMaestro" -> showFlussiMaestro = false
                                "accettazione" -> showAccettazione = false
                                "widget" -> showWidget = false
                                "prove" -> showProve = false
                                "pianoCollaudo" -> showPianoCollaudo = false
                                "checklistRemota" -> showChecklistRemota = false
                                "screenshotQa" -> showScreenshotQa = false
                                "guidaChat" -> showGuidaChat = false
                                "account" -> showAccount = false
                            }
                            altroViewModel.load(); showAltro = true
                        })
                } else if (showAggiornamenti) {
                    val aggiornamentiState by aggiornamentiViewModel.state.collectAsState()
                    val currentAggiornamenti = aggiornamentiState
                    if (currentAggiornamenti == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        AggiornamentiScreen(currentAggiornamenti,
                            onBack = { showAggiornamenti = false; altroViewModel.load(); showAltro = true },
                            onSetReference = { aggiornamentiViewModel.setReference(it) },
                            onSetAvailable = { name, code, notes, published -> aggiornamentiViewModel.setAvailable(name, code, notes, published) },
                            onClearAvailable = { aggiornamentiViewModel.clearAvailable() },
                            onSetPrevious = { name, code -> aggiornamentiViewModel.setPrevious(name, code) },
                            onDefer = { aggiornamentiViewModel.defer(it) },
                            onClearDeferral = { aggiornamentiViewModel.clearDeferral() },
                            onCheckChannel = { aggiornamentiViewModel.checkChannel() },
                            onOpenDownload = { url ->
                                // Lotto 916 (E98): apre il file della
                                // nuova build nella cartella Drive
                                // «APK Yoghi» (URL dichiarato dal canale,
                                // mai costruito in app); nessuna app in
                                // grado di aprirlo = avviso onesto.
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_VIEW,
                                    android.net.Uri.parse(url))
                                try {
                                    startActivity(intent)
                                } catch (e: android.content.ActivityNotFoundException) {
                                    android.util.Log.w("EVO4-Aggiornamenti",
                                        "Nessuna app/browser per il file aggiornamento", e)
                                    android.widget.Toast.makeText(this@MainActivity,
                                        "Nessuna app in grado di aprire il file di aggiornamento",
                                        android.widget.Toast.LENGTH_LONG).show()
                                }
                            })
                    }
                } else if (showBackup) {
                    val backupState by backupViewModel.state.collectAsState()
                    val currentBackup = backupState
                    if (currentBackup == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val excelExportState by excelExportViewModel.state.collectAsState()
                        val jsonSchemaState by jsonSchemaViewModel.state.collectAsState()
                        val importPreflightState by importPreflightViewModel.state.collectAsState()
                        BackupScreen(currentBackup,
                            onBack = { showBackup = false; altroViewModel.load(); showAltro = true },
                            onVerify = { backupViewModel.verify(it) },
                            onApplyImport = { text, cb -> backupViewModel.applyImport(text, cb) },
                            excelState = excelExportState,
                            onAddExcelSheet = { name, headers, rows -> excelExportViewModel.addSheet(name, headers, rows) },
                            onRemoveExcelSheet = { excelExportViewModel.removeSheet(it) },
                            jsonSchemaState = jsonSchemaState,
                            onSetJsonSchemaDocument = { jsonSchemaViewModel.setDocument(it) },
                            onClearJsonSchemaDocument = { jsonSchemaViewModel.clearDocument() },
                            importPreflightState = importPreflightState,
                            onSetImportDocument = { importPreflightViewModel.setDocument(it) },
                            onClearImportDocument = { importPreflightViewModel.clearDocument() },
                            onSetImportResolution = { key, resolution -> importPreflightViewModel.setResolution(key, resolution) },
                            onRemoveImportResolution = { importPreflightViewModel.removeResolution(it) },
                            onSetImportConfirmed = { importPreflightViewModel.setConfirmed(it) })
                    }
                } else if (showStorici) {
                    val storiciState by storiciViewModel.state.collectAsState()
                    val currentStorici = storiciState
                    if (currentStorici == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        StoriciScreen(currentStorici, onBack = { showStorici = false; altroViewModel.load(); showAltro = true },
                            onDeleteSession = { storiciViewModel.deleteSession(it) },
                            onOpenSession = { sedutaViewModel.open(it); showStorici = false; showSeduta = true })
                    }
                } else if (showAltro) {
                    val altroState by altroViewModel.state.collectAsState()
                    val currentAltro = altroState
                    if (currentAltro == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        AltroScreen(currentAltro,
                            onBack = { showAltro = false },
                            onOpen = { route ->
                                if (route == "evoluzione") {
                                    showAltro = false
                                    evoluzioneViewModel.load()
                                    showEvoluzione = true
                                } else if (route == "storici") {
                                    showAltro = false
                                    storiciViewModel.load()
                                    showStorici = true
                                } else if (route == "backup") {
                                    showAltro = false
                                    backupViewModel.load()
                                    excelExportViewModel.load()
                                    jsonSchemaViewModel.load()
                                    importPreflightViewModel.load()
                                    showBackup = true
                                } else if (route == "impostazioni") {
                                    showAltro = false
                                    impostazioniViewModel.load()
                                    settingsGroupsViewModel.load()
                                    showImpostazioni = true
                                } else if (route == "aggiornamenti") {
                                    showAltro = false
                                    aggiornamentiViewModel.load(installedVersionName, installedVersionCode, BuildConfig.RELEASE_LABEL)
                                    showAggiornamenti = true
                                } else if (route == "account") {
                                    showAltro = false
                                    accountViewModel.load()
                                    showAccount = true
                                } else if (route == "allegati") {
                                    showAltro = false
                                    allegatiViewModel.load()
                                    showAllegati = true
                                } else if (route == "notifiche") {
                                    showAltro = false
                                    notificheViewModel.load()
                                    showNotifiche = true
                                } else if (route == "sicurezza") {
                                    showAltro = false
                                    sicurezzaViewModel.load()
                                    showSicurezza = true
                                } else if (route == "cancellazione") {
                                    showAltro = false
                                    cancellazioneViewModel.load()
                                    showCancellazione = true
                                } else if (route == "diagnostica") {
                                    showAltro = false
                                    diagnosticaViewModel.load()
                                    showDiagnostica = true
                                } else if (route == "registro") {
                                    showAltro = false
                                    registroViewModel.load()
                                    showRegistro = true
                                } else if (route == "misurepers") {
                                    showAltro = false
                                    misurePersViewModel.load()
                                    showMisurePers = true
                                } else if (route == "pianificazione") {
                                    showAltro = false
                                    pianificazioneViewModel.load()
                                    showPianificazione = true
                                } else if (route == "sostituzioni") {
                                    showAltro = false
                                    sostituzioniViewModel.load()
                                    showSostituzioni = true
                                } else if (route == "cardio") {
                                    showAltro = false
                                    cardioViewModel.load()
                                    showCardio = true
                                } else if (route == "ocr") {
                                    showAltro = false
                                    ocrViewModel.load()
                                    showOcr = true
                                } else if (route == "ocrlabel") {
                                    showAltro = false
                                    ocrLabelViewModel.load()
                                    showOcrLabel = true
                                } else if (route == "barcode") {
                                    showAltro = false
                                    barcodeViewModel.load()
                                    showBarcode = true
                                } else if (route == "copiapasti") {
                                    showAltro = false
                                    mealCopyViewModel.load()
                                    showMealCopy = true
                                } else if (route == "foodsearch") {
                                    showAltro = false
                                    foodSearchViewModel.load()
                                    showFoodSearch = true
                                } else if (route == "dimagrimento") {
                                    showAltro = false
                                    weightLossViewModel.load()
                                    showDimagrimento = true
                                } else if (route == "grafici") {
                                    showAltro = false
                                    chartsViewModel.load()
                                    showGrafici = true
                                } else if (route == "hcgranularita") {
                                    showAltro = false
                                    hcGranularityViewModel.load()
                                    showHcGranularita = true
                                } else if (route == "hcsync") {
                                    showAltro = false
                                    hcHistorySyncViewModel.load()
                                    showHcSync = true
                                } else if (route == "freschezza") {
                                    showAltro = false
                                    freshnessViewModel.load()
                                    // Passo 380: alimentazione REALE del ponte
                                    // freschezza dai giri HC/GH di questa sessione;
                                    // zero letture reali = restano le misure
                                    // dichiarate e lo stato lo dichiara.
                                    val autoReadings = evoluzioneViewModel.freshnessAutoReadings()
                                    if (autoReadings.isNotEmpty()) {
                                        freshnessViewModel.showRealFeed(autoReadings)
                                    }
                                    showFreschezza = true
                                } else if (route == "accessibilita") {
                                    showAltro = false
                                    accessibilityViewModel.load()
                                    showAccessibilita = true
                                } else if (route == "personalizzazione") {
                                    showAltro = false
                                    personalizationViewModel.load()
                                    showPersonalizzazione = true
                                } else if (route == "carico") {
                                    showAltro = false
                                    perceivedLoadViewModel.load()
                                    showCarico = true
                                } else if (route == "formule") {
                                    showAltro = false
                                    formulasViewModel.load()
                                    showFormule = true
                                } else if (route == "statosync") {
                                    showAltro = false
                                    syncStatusViewModel.load()
                                    showStatoSync = true
                                } else if (route == "guidachat") {
                                    showAltro = false
                                    chatGuideViewModel.load()
                                    showGuidaChat = true
                                } else if (route == "screenshotqa") {
                                    showAltro = false
                                    screenshotQaViewModel.load()
                                    showScreenshotQa = true
                                } else if (route == "flussimaestro") {
                                    showAltro = false
                                    masterFlowsViewModel.load()
                                    showFlussiMaestro = true
                                } else if (route == "accettazione") {
                                    showAltro = false
                                    acceptanceGatesViewModel.load()
                                    showAccettazione = true
                                } else if (route == "widget") {
                                    showAltro = false
                                    widgetShortcutsViewModel.load()
                                    showWidget = true
                                } else if (route == "prove") {
                                    showAltro = false
                                    checklistEvidenceViewModel.load()
                                    showProve = true
                                } else if (route == "pianocollaudo") {
                                    showAltro = false
                                    deviceTestReadinessViewModel.load()
                                    showPianoCollaudo = true
                                } else if (route == "checklistremota") {
                                    showAltro = false
                                    remoteNoveltiesViewModel.load()
                                    showChecklistRemota = true
                                }
                            })
                    }
                } else if (showDiario) {
                    val diarioState by diarioViewModel.state.collectAsState()
                    val diarioItemSearch by diarioViewModel.itemSearch.collectAsState()
                    val foodChatState by foodChatViewModel.state.collectAsState()
                    val currentDiario = diarioState
                    // Lotto 534 (recidiva 518 dal collaudo in palestra
                    // 2026-12-25): anche il Diario torna a OGGI alla
                    // ripresa se il giorno e' cambiato con l'app in
                    // memoria — il reset 518 copriva solo la Home.
                    val diarioLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    androidx.compose.runtime.DisposableEffect(diarioLifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) diarioViewModel.onResume()
                        }
                        diarioLifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { diarioLifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    if (currentDiario == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        // Lotto 873 (K8): contesto per l'intent ChatGPT.
                        val diarioContext = androidx.compose.ui.platform.LocalContext.current
                        DiarioScreen(currentDiario,
                            selectedMealId = diarioViewModel.selectedMeal()?.backendId,
                            // Lotto 679 (E23): il pannello chat parte
                            // aperto. Lotto 732: NON si passa piu'
                            // l'ultimo pasto usato — all'apertura
                            // decide la fascia oraria (DiarioLogic).
                            initialPanelMealType = null,
                            foodChatState = foodChatState,
                            onFoodChatAnalyze = { foodChatViewModel.analyze(it) },
                            onFoodChatAnalyzeFixed = { t, fixed -> foodChatViewModel.analyze(t, fixed) },
                            onFoodChatAnalyzePhoto = { foodChatViewModel.analyzePhoto(it) },
                            onFoodChatAnalyzePhotoFixed = { b, fixed -> foodChatViewModel.analyzePhoto(b, fixed) },
                            onFoodChatAnalyzePhotoBarcode = { b, ean -> foodChatViewModel.analyzePhoto(b, null, ean) },
                            onFoodChatAnalyzePhotoBarcodeFixed = { b, fixed, ean -> foodChatViewModel.analyzePhoto(b, fixed, ean) },
                            onFoodChatAnalyzePhotoFull = { b, ean, b64, mime -> foodChatViewModel.analyzePhoto(b, null, ean, b64, mime) },
                            onFoodChatAnalyzePhotoFullFixed = { b, fixed, ean, b64, mime -> foodChatViewModel.analyzePhoto(b, fixed, ean, b64, mime) },
                            onFoodChatQuantity = { idx, q -> foodChatViewModel.setQuantity(idx, q) },
                            onFoodChatManual = { idx, k, pr, c, f -> foodChatViewModel.setManualValues(idx, k, pr, c, f) },
                            onFoodChatRemove = { foodChatViewModel.removeLine(it) },
                            onFoodChatRemovePhoto = { foodChatViewModel.removePhoto(it) },
                            onFoodChatRemovePersonalFood = { foodChatViewModel.removePersonalFood(it) },
                            onFoodChatUpdatePersonalFood = { name, k, p, c, f -> foodChatViewModel.updatePersonalFood(name, k, p, c, f) },
                            onFoodChatConfirm = { foodChatViewModel.confirm(it) },
                            onFoodChatSearchWeb = { foodChatViewModel.searchWeb(it) },
                            onFoodChatToggleSaveToDb = { foodChatViewModel.toggleSaveToDb(it) },
                            onFoodChatToggleGeminiConfirm = { foodChatViewModel.toggleGeminiConfirm(it) },
                            onFoodChatInsertLine = { idx, meal -> foodChatViewModel.confirmLine(idx, meal) },
                            onFoodChatRetryGemini = { foodChatViewModel.retryLastGeminiText() },
                            onFoodChatConfirmWeb = { foodChatViewModel.confirmWeb(it) },
                            onFoodChatRejectWeb = { foodChatViewModel.rejectWeb(it) },
                            onFoodChatSelectWeb = { li, pi -> foodChatViewModel.selectWebProposal(li, pi) },
                            itemSearchState = diarioItemSearch,
                            onItemSearch = { diarioViewModel.searchItemFood(it) },
                            onItemSelectResult = { idx, web, qty -> diarioViewModel.selectItemResult(idx, web, qty) },
                            onBack = { showDiario = false; viewModel.load() },
                            onAddMeal = { diarioViewModel.addMeal(it) },
                            onSelectMeal = { diarioViewModel.selectMeal(it) },
                            onAddItem = { name, qty, unit, kcal, p, c, f ->
                                diarioViewModel.addItem(name, qty, unit, kcal, p, c, f)
                            },
                            onRemoveItem = { mealId, idx -> diarioViewModel.removeItem(mealId, idx) },
                            onRemoveMeal = { diarioViewModel.removeMeal(it) },
                            // Lotti 873+881 (pacchetto K, K8 forma
                            // primaria): l'URL esatto della chat NON sta
                            // nell'app — al tocco lo si chiede al Worker
                            // evo-canale (POST /diario/chat-url, JWT della
                            // sessione) in un thread dedicato e si apre
                            // l'URL restituito; ogni esito senza URL
                            // dichiara il suo caso, mai un'apertura
                            // presunta.
                            onOpenFoodChat = {
                                kotlin.concurrent.thread {
                                    val call = it.evoluzione.evo4.data.remote.FoodChatUrlHttpClient({
                                        neonHolder.configEnsured().bearerToken
                                    }).fetchUrl()
                                    val mainHandler = android.os.Handler(
                                        android.os.Looper.getMainLooper())
                                    mainHandler.post {
                                        val url = call.url
                                        if (call.outcome == it.evoluzione.evo4.data.remote.FoodChatUrlOutcome.OK && url != null) {
                                            val intent = android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse(url))
                                            try {
                                                diarioContext.startActivity(intent)
                                            } catch (e: android.content.ActivityNotFoundException) {
                                                // Lotto 875: eccezione registrata, non
                                                // inghiottita (detekt SwallowedException).
                                                android.util.Log.w("EVO4-Diario",
                                                    "Nessuna app/browser per la chat alimenti", e)
                                                android.widget.Toast.makeText(diarioContext,
                                                    "ChatGPT non disponibile su questo telefono",
                                                    android.widget.Toast.LENGTH_LONG).show()
                                            }
                                        } else {
                                            val text = when (call.outcome) {
                                                it.evoluzione.evo4.data.remote.FoodChatUrlOutcome.NO_SESSION ->
                                                    it.evoluzione.evo4.data.remote.FoodChatUrlLogic.NO_SESSION_TEXT
                                                it.evoluzione.evo4.data.remote.FoodChatUrlOutcome.NETWORK_ERROR ->
                                                    it.evoluzione.evo4.data.remote.FoodChatUrlLogic.NETWORK_ERROR_TEXT
                                                else ->
                                                    it.evoluzione.evo4.data.remote.FoodChatUrlLogic.NO_URL_TEXT
                                            }
                                            android.widget.Toast.makeText(diarioContext,
                                                text, android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    }
                                }
                            },
                            onOpenBarcode = { showDiario = false; showBarcode = true })
                    }
                } else if (showSchede) {
                    val schedeState by planEditViewModel.state.collectAsState()
                    val currentSchede = schedeState
                    if (currentSchede == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        PlanEditScreen(currentSchede,
                            onBack = { showSchede = false; allenamentoViewModel.load() },
                            onCreate = { planEditViewModel.create(it) },
                            onSelect = { planEditViewModel.select(it) },
                            onAddDay = { planEditViewModel.addDay(it) },
                            onRemoveDay = { planEditViewModel.removeDay(it) },
                            onAddExercise = { dayPos, name, sets, reps, weight, rest ->
                                planEditViewModel.addExercise(dayPos, name, sets, reps, weight, rest)
                            },
                            onRemoveExercise = { dayPos, exPos -> planEditViewModel.removeExercise(dayPos, exPos) },
                            onSetActive = { planEditViewModel.setActive() },
                            onImportPdf = { bytes, name -> planEditViewModel.importPdf(bytes, name) },
                            onDeletePlan = { planEditViewModel.deleteSelected() },
                            onDeletePlanById = { planId -> planEditViewModel.deletePlanById(planId) },
                            onRenamePlan = { planId, name -> planEditViewModel.renamePlanById(planId, name) })
                    }
                } else if (showSeduta) {
                    val sedutaState by sedutaViewModel.state.collectAsState()
                    val sedutaNotFound by sedutaViewModel.notFound.collectAsState()
                    val sedutaRestEndsAt by sedutaViewModel.restEndsAtMs.collectAsState()
                    // BLE: avvio/stop legati alla visibilita' della Seduta;
                    // permessi chiesti una volta se mancano, poi start diretto.
                    // Lotto 921 (A3/T6-36): a seduta CONCLUSa (dettaglio
                    // dallo Storico, sola lettura) il BLE NON si arma.
                    val sedutaLiveHrAllowed = sedutaState?.let { state ->
                        it.evoluzione.evo4.ui.seduta.liveHrAllowed(state.session) } ?: false
                    LaunchedEffect(showSeduta, sedutaLiveHrAllowed) {
                        if (sedutaLiveHrAllowed) {
                            if (bleClient.hasPermissions()) bleClient.start()
                            else blePermissionLauncher.launch(
                                it.evoluzione.evo4.data.ble.BleTransportLogic.RUNTIME_PERMISSIONS.toTypedArray())
                        }
                    }
                    androidx.compose.runtime.DisposableEffect(showSeduta) {
                        onDispose { bleClient.stop() }
                    }
                    val currentSeduta = sedutaState
                    if (currentSeduta == null && sedutaNotFound) {
                        // Lotto 597 (S3b): seduta inesistente dichiarata,
                        // con Indietro sempre visibile — mai caricamento
                        // infinito senza via d'uscita.
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
                            Text("‹ Indietro", color = EvoTokens.Primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                modifier = Modifier.clickable { showSeduta = false; allenamentoViewModel.load() })
                            Spacer(Modifier.height(24.dp))
                            Text("Seduta non trovata", color = EvoTokens.Silver, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Text("Questa seduta non esiste piu' su questo telefono (forse e' stata eliminata).", color = EvoTokens.Silver)
                        }
                    } else if (currentSeduta == null) {
                        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().padding(16.dp)) {
                            Text("‹ Indietro", color = EvoTokens.Primary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                modifier = Modifier.clickable { showSeduta = false; allenamentoViewModel.load() })
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Text("Caricamento dati locali…", color = EvoTokens.Silver)
                            }
                        }
                    } else {
                        SedutaScreen(currentSeduta,
                            onBack = { showSeduta = false; allenamentoViewModel.load() },
                            onToggleSet = { exPos, setPos -> sedutaViewModel.toggle(exPos, setPos) },
                            onQuickWeight = { exPos, setPos, steps -> sedutaViewModel.quickWeight(exPos, setPos, steps) },
                            onSetWeight = { exPos, setPos, kg -> sedutaViewModel.setWeight(exPos, setPos, kg) },
                            onQuickReps = { exPos, setPos, steps -> sedutaViewModel.quickReps(exPos, setPos, steps) },
                            onSetReps = { exPos, setPos, reps -> sedutaViewModel.setReps(exPos, setPos, reps) },
                            onRemoveExercise = { exPos -> sedutaViewModel.removeExercise(exPos) },
                            restEndsAtMs = sedutaRestEndsAt,
                            onRestAdd30 = { sedutaViewModel.addRest30() },
                            onRestSkip = { sedutaViewModel.skipRest() },
                            // Lotto 597 (S3a): navigazione e ricarica SOLO
                            // a cancellazione completata (onDone del VM).
                            onDeleteSession = { sedutaViewModel.deleteCurrent { showSeduta = false; allenamentoViewModel.load() } },
                            onClose = { sedutaViewModel.close() },
                            hrLiveText = when {
                                currentSeduta.isClosed -> "Seduta conclusa · sola lettura"
                                blePhase == it.evoluzione.evo4.data.ble.BlePhase.SCANNING ||
                                    blePhase == it.evoluzione.evo4.data.ble.BlePhase.CONNECTING ||
                                    blePhase == it.evoluzione.evo4.data.ble.BlePhase.DISCOVERING ->
                                    it.evoluzione.evo4.data.ble.BleTransportLogic.phaseText(blePhase)
                                else -> it.evoluzione.evo4.data.ble.BleHeartRateSession.statusText(
                                    permissionGranted = bleClient.hasPermissions(),
                                    bluetoothOn = bleClient.isBluetoothOn(),
                                    shareHeartRateEnabled = blePhase ==
                                        it.evoluzione.evo4.data.ble.BlePhase.NOTIFYING ||
                                        bleStats.accepted > 0,
                                    deviceConnected = it.evoluzione.evo4.data.ble.BleTransportLogic
                                        .isDeviceConnected(blePhase),
                                    stats = bleStats, nowMs = System.currentTimeMillis(),
                                    everConnected = bleEverConnected)
                            })
                    }
                } else if (showAllenamento) {
                    val allenamentoState by allenamentoViewModel.state.collectAsState()
                    val currentAllenamento = allenamentoState
                    if (currentAllenamento == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val manualControl by manualSessionViewModel.control.collectAsState()
                        // Lotto 896 (scheda n. 12, E86): battito live BLE
                        // anche per la sessione manuale Cardio — avvio/stop
                        // del client legati alla sessione Cardio attiva
                        // (stesso pattern permessi della Seduta).
                        val cardioHrState by cardioViewModel.state.collectAsState()
                        val cardioSessionActive = manualControl?.isActive == true &&
                            manualControl?.activeType == it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO
                        androidx.compose.runtime.LaunchedEffect(cardioSessionActive) {
                            if (cardioSessionActive) {
                                if (bleClient.hasPermissions()) bleClient.start()
                                else blePermissionLauncher.launch(
                                    it.evoluzione.evo4.data.ble.BleTransportLogic.RUNTIME_PERMISSIONS.toTypedArray())
                            }
                        }
                        androidx.compose.runtime.DisposableEffect(cardioSessionActive) {
                            onDispose { if (cardioSessionActive) bleClient.stop() }
                        }
                        val cardioLiveLine = if (cardioSessionActive) {
                            it.evoluzione.evo4.ui.cardio.CardioLiveLogic.liveLine(
                                bleStats, cardioHrState?.maxHr, System.currentTimeMillis()) ?: when {
                                blePhase == it.evoluzione.evo4.data.ble.BlePhase.SCANNING ||
                                    blePhase == it.evoluzione.evo4.data.ble.BlePhase.CONNECTING ||
                                    blePhase == it.evoluzione.evo4.data.ble.BlePhase.DISCOVERING ->
                                    it.evoluzione.evo4.data.ble.BleTransportLogic.phaseText(blePhase)
                                else -> it.evoluzione.evo4.data.ble.BleHeartRateSession.statusText(
                                    permissionGranted = bleClient.hasPermissions(),
                                    bluetoothOn = bleClient.isBluetoothOn(),
                                    shareHeartRateEnabled = blePhase ==
                                        it.evoluzione.evo4.data.ble.BlePhase.NOTIFYING ||
                                        bleStats.accepted > 0,
                                    deviceConnected = it.evoluzione.evo4.data.ble.BleTransportLogic
                                        .isDeviceConnected(blePhase),
                                    stats = bleStats, nowMs = System.currentTimeMillis(),
                                    everConnected = bleEverConnected)
                            }
                        } else null
                        val sessionsView by manualSessionViewModel.view.collectAsState()
                        val manualMessage by manualSessionViewModel.message.collectAsState()
                        val manualSummary by manualSessionViewModel.summary.collectAsState()
                        val monitorState by sessionMonitorViewModel.state.collectAsState()
                        AllenamentoScreen(currentAllenamento.copy(cardioLiveLine = cardioLiveLine,
                            // Lotto 908 (E93): «Ultime sedute» riceve anche le
                            // sedute Cardio/Camminata del registro sessioni.
                            recentActivity = it.evoluzione.evo4.ui.allenamento.recentActivityRows(manualControl?.closed ?: emptyList()),
                            onOpenActivity = { manualSessionViewModel.showSummary(it) }),
                            startWithDayPicker = allenamentoDayPicker,
                            initialTipo = allenamentoTipo,
                            manualControl = manualControl,
                            sessionsView = sessionsView,
                            manualMessage = manualMessage,
                            onManualStart = { t -> manualSessionViewModel.start(t, System.currentTimeMillis() / 1000) },
                            onCardioStart = { choice -> manualSessionViewModel.startCardio(choice, System.currentTimeMillis() / 1000) },
                            onManualStop = { manualSessionViewModel.stop(System.currentTimeMillis() / 1000) },
                            manualSummary = manualSummary,
                            onDismissSummary = { manualSessionViewModel.dismissSummary() },
                            monitorStatus = it.evoluzione.evo4.ui.sessioni.SessionMonitorLogic.statusText(monitorState),
                            monitorRunning = monitorState.running,
                            onMonitorStart = { sessionMonitorViewModel.startMonitor(System.currentTimeMillis() / 1000) },
                            onMonitorStop = { sessionMonitorViewModel.stopMonitor() },
                            onBack = { showAllenamento = false },
                            onStartDay = { planId, dayPos ->
                                allenamentoViewModel.startDay(planId, dayPos) { sessionId ->
                                    sedutaViewModel.open(sessionId); showSeduta = true
                                }
                            },
                            onResume = { sessionId -> sedutaViewModel.open(sessionId); showSeduta = true },
                            onOpenSession = { sedutaViewModel.open(it); showSeduta = true },
                            onDeleteSession = { allenamentoViewModel.deleteSession(it) },
                            onEditPlans = { planEditViewModel.load(); showSchede = true })
                    }
                } else if (currentDetail != null) {
                    val detailStates by detailViewModel.states.collectAsState()
                    val detailState = detailStates[currentDetail]
                    if (detailState == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        DetailScreen(detailState) { detailKind = null }
                    }
                } else if (showEvoluzione) {
                    val evoState by evoluzioneViewModel.state.collectAsState()
                    val currentEvo = evoState
                    if (currentEvo == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        EvoluzioneScreen(currentEvo,
                            onBack = { showEvoluzione = false; altroViewModel.load(); showAltro = true },
                            onSyncNow = { evoluzioneViewModel.syncNow() },
                            onManualRefresh = { evoluzioneViewModel.manualRefresh() },
                            onCollegaChatPasti = { evoluzioneViewModel.collegaChatPasti() },
                            onImportHealthConnect = { evoluzioneViewModel.importHealthConnect() },
                            onImportGoogleHealth = { evoluzioneViewModel.importGoogleHealth() },
                            onImportGoogleHealthRaw = { evoluzioneViewModel.importGoogleHealthRaw() },
                            onImportGoogleHealthRawHistory = { evoluzioneViewModel.importGoogleHealthRawHistory() },
                            onRequestHealthConnectPermissions = {
                                hcPermissionLauncher.launch(
                                    it.evoluzione.evo4.data.health.HealthConnectPermissionRequest.permissionsToRequest()
                                )
                            })
                    }
                } else {
                    val homeState by viewModel.state.collectAsState()
                    val current = homeState
                    // Lotto 518: quando la Home torna in primo piano, se il
                    // giorno selezionato non e' oggi (o il giorno e'
                    // cambiato con l'app in memoria) si ricarica su OGGI.
                    val homeLifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
                    androidx.compose.runtime.DisposableEffect(homeLifecycleOwner) {
                        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
                            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.onResume()
                        }
                        homeLifecycleOwner.lifecycle.addObserver(observer)
                        onDispose { homeLifecycleOwner.lifecycle.removeObserver(observer) }
                    }
                    // Passo 377: ogni stato Home reale alimenta il widget (dati veri + istante
                    // di freschezza) e chiede l'aggiornamento al provider Android reale.
                    LaunchedEffect(current) {
                        if (current != null) {
                            widgetShortcutsViewModel.feedFromHome(current, System.currentTimeMillis())
                            val mgr = android.appwidget.AppWidgetManager.getInstance(this@MainActivity)
                            val ids = mgr.getAppWidgetIds(android.content.ComponentName(
                                this@MainActivity, it.evoluzione.evo4.widget.EvoWidgetProvider::class.java))
                            if (ids.isNotEmpty()) {
                                val upd = android.content.Intent(android.appwidget.AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                                    .putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                                sendBroadcast(upd)
                            }
                        }
                    }
                    if (current == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val homeEvoState by evoluzioneViewModel.state.collectAsState()
                        HomeScreen(current.copy(refreshLastUpdateText = homeEvoState?.lastSourceUpdateText),
                            refreshStatusText = it.evoluzione.evo4.ui.home.HomeRefreshBarLogic.rowStatusText(
                            homeEvoState?.manualRefreshRunning ?: false, homeEvoState?.manualRefreshText), onRefresh = {
                            // Riga «Aggiorna» in Home (passo 480): stesso
                            // comando manuale per entrambi i canali del
                            // tasto in Evoluzione (passo 479).
                            evoluzioneViewModel.manualRefresh()
                        }, onDateChange = { iso ->
                            // Navigazione per data (passo 468): ricarica
                            // la Home col giorno scelto (mai oltre oggi).
                            runCatching { java.time.LocalDate.parse(iso) }.getOrNull()?.let { day ->
                                viewModel.load(selected = day)
                            }
                        }, onCardClick = { route ->
                            val kind = DetailKind.fromRoute(route)
                            if (route in setOf("allenamento", "allenamento-cambia", "allenamento-cardio", "allenamento-pesi")) {
                                // Lotto 869 (K7): rotte distinte Cardio/Pesi
                                // dalla Dashboard; la preselezione del tipo
                                // arriva col selettore K3/K4 — intanto
                                // entrambe aprono Allenamento (mai un tocco morto).
                                allenamentoDayPicker = route == "allenamento-cambia"
                                if (route == "allenamento-cardio") allenamentoTipo = it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO
                                if (route == "allenamento-pesi") allenamentoTipo = it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI
                                allenamentoViewModel.load()
                                showAllenamento = true
                            } else if (route == "diario") {
                                diarioViewModel.load()
                                foodChatViewModel.load()
                                showDiario = true
                            } else if (route == "misura" || route == "acqua") {
                                misuraFocusWater = route == "acqua"
                                misuraViewModel.load()
                                showMisura = true
                            } else if (route == "evoluzione") {
                                evoluzioneViewModel.load()
                                showEvoluzione = true
                            } else if (route == "altro") {
                                altroViewModel.load()
                                showAltro = true
                            } else if (kind != null) {
                                detailViewModel.load()
                                detailKind = kind
                            }
                        })
                    }
                }
                } // fine contenitore schermate con distanza inferiore (passo 474)
                // Barra dei menu FISSA (mockup 27): resa direttamente,
                // sempre visibile, a tutta larghezza.
                it.evoluzione.evo4.ui.home.FloatingBottomBar(
                    selectedRoute = barSelectedRoute,
                    onQuickAdd = { showQuickAddGlobal = true },
                    onNavigate = { route -> barNavigate(route) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                }
                if (showQuickAddGlobal) {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = { showQuickAddGlobal = false },
                        containerColor = EvoTokens.Surface,
                    ) {
                        androidx.compose.foundation.layout.Column(
                            Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(it.evoluzione.evo4.ui.home.QUICK_ADD_TITLE,
                                color = EvoTokens.Silver,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                            it.evoluzione.evo4.ui.home.QUICK_ADD_ENTRIES.forEach { entry ->
                                Text(entry.action.label,
                                    color = if (entry.available) EvoTokens.Silver else EvoTokens.SilverDim,
                                    modifier = Modifier.padding(vertical = 10.dp).then(
                                        if (entry.available) Modifier.clickable {
                                            showQuickAddGlobal = false
                                            entry.route?.let { barNavigate(it) }
                                        } else Modifier))
                                if (!entry.available) {
                                    Text(entry.statusText, color = EvoTokens.Gold)
                                }
                            }
                            androidx.compose.foundation.layout.Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}
