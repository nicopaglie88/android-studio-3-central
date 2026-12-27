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
import it.evoluzione.evo4.data.remote.UrlConnectionHttpGet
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
import it.evoluzione.evo4.ui.account.AccountViewModel
import it.evoluzione.evo4.ui.account.AuthSessionStore
import it.evoluzione.evo4.ui.account.SessionStore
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
import it.evoluzione.evo4.ui.impostazioni.SettingsStore
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsStore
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
        // Passo 406: registro dell'ultimo crash — un gestore di
        // default che CONSERVA (commit sincrono) tipo/messaggio/
        // thread/istante dell'eccezione non catturata nelle prefs
        // Diagnostica e poi delega al gestore precedente: un nuovo
        // crash lascia il dato del guasto leggibile in Diagnostica
        // al riavvio, invece di sparire senza traccia (guasto provato
        // sul campo il 2026-12-23: chiusura istantanea senza errori).
        val crashPrefs = getSharedPreferences("evo4_diagnostica", MODE_PRIVATE)
        val previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val record = it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.crashRecord(
                    throwable, thread.name, System.currentTimeMillis())
                crashPrefs.edit().putString(
                    "last_crash",
                    it.evoluzione.evo4.data.googlehealth.GoogleHealthRawCrashGuard.serializeCrashRecord(record),
                ).commit()
            } catch (_: Exception) {
                // Il registro non deve mai impedire la chiusura gestita.
            }
            if (previousCrashHandler != null) {
                previousCrashHandler.uncaughtException(thread, throwable)
            } else {
                throw throwable
            }
        }
        // Lotto 558: ensurer di sessione del repository, assegnato
        // piu' sotto quando il client Auth esiste; i provider della
        // sorgente remota lo leggono A OGNI LETTURA (mai alla
        // costruzione). Senza ensurer (lettura partita prima
        // dell'assegnazione) vale la config dalla sessione salvata,
        // come prima del lotto.
        var repoSessionEnsurerRef: it.evoluzione.evo4.data.remote.SessionEnsurer? = null
        val db = EvoDatabaseFactory.create(this)
        val repository = EvoRepository(
            dailyDao = db.dailyValueDao(),
            foodDao = db.foodDao(),
            syncStateDao = db.syncStateDao(),
            remote = it.evoluzione.evo4.data.remote.SessionRemoteDataSource(
                // Lotto 558 (guasto CORPO 2026-12-25): la sorgente del
                // repository risolve la config a ogni lettura tramite
                // l'ensurer (rinnovo incluso) — prima il trasporto era
                // costruito una sola volta qui, col JWT valido in
                // questo istante, e restava morto a JWT scaduto.
                configProvider = {
                    repoSessionEnsurerRef?.ensuredConfig(System.currentTimeMillis())
                        ?: AppRemoteConfig.neonConfig(
                            BuildConfig.SUPABASE_API_KEY,
                            it.evoluzione.evo4.data.remote.deserializeAuthSession(
                                it.evoluzione.evo4.data.security.SecurePrefs.encrypted(this, "evo4_auth").getString("session", null)),
                            System.currentTimeMillis(),
                        )
                },
                peekProvider = {
                    repoSessionEnsurerRef?.peekConfig(System.currentTimeMillis())
                        ?: AppRemoteConfig.neonPeekConfig(
                            BuildConfig.SUPABASE_API_KEY,
                            it.evoluzione.evo4.data.remote.deserializeAuthSession(
                                it.evoluzione.evo4.data.security.SecurePrefs.encrypted(this, "evo4_auth").getString("session", null)),
                            System.currentTimeMillis(),
                        )
                },
                httpFactory = { UrlConnectionHttpGet() },
            ),
            workoutDao = db.workoutDao(),
        )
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
        var ghRawSessionRefresherRef: ((it.evoluzione.evo4.data.remote.NeonAuthSession) -> String?)? = null
        // Lotto 514 (rilievo A verifica remota 826): ensurer unico
        // «sessione valida o rinnovata» per i percorsi autenticati
        // Neon (segnalino, workout, stato): assegnato piu' sotto
        // quando il client Auth esiste; i provider lo leggono a
        // ogni giro, mai alla costruzione. Senza ensurer (giro
        // partito prima dell'assegnazione) vale la config dalla
        // sessione salvata, come prima del lotto.
        var neonSessionEnsurerRef: (() -> it.evoluzione.evo4.data.remote.NeonRestConfig)? = null
        fun neonConfigEnsured(): it.evoluzione.evo4.data.remote.NeonRestConfig =
            neonSessionEnsurerRef?.invoke()
                ?: it.evoluzione.evo4.data.remote.AppRemoteConfig.neonConfig(
                    BuildConfig.SUPABASE_API_KEY,
                    it.evoluzione.evo4.data.remote.deserializeAuthSession(authPrefsEarly.getString("session", null)),
                    System.currentTimeMillis(),
                )
        val ghRawSessionConfig: () -> it.evoluzione.evo4.data.googlehealth.GoogleHealthRawReadConfig = {
            it.evoluzione.evo4.data.googlehealth.GoogleHealthRawAuthBridge.configForSession(
                BuildConfig.SUPABASE_API_KEY,
                it.evoluzione.evo4.data.remote.deserializeAuthSession(authPrefsEarly.getString("session", null)),
                System.currentTimeMillis(),
            )
        }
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
                    sessionRefresher = { session -> ghRawSessionRefresherRef?.invoke(session) },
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
                    sessionRefresher = { session -> ghRawSessionRefresherRef?.invoke(session) },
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
                    neonConfigEnsured()
                }).send(it.evoluzione.evo4.data.remote.RefreshRequestFamily.BOTH)
            },
            // Lotti 499/500: invio schede/sedute locali verso Neon a
            // ogni «Aggiorna» manuale, con la sessione corrente.
            workoutSyncPusher = {
                val client = it.evoluzione.evo4.data.sync.WorkoutSyncHttpClient({
                    neonConfigEnsured()
                })
                client.send(repository.allPlans(), repository.allSessions())
            },
            // Lotto 503: ripristino schede/sedute da Neon nello stesso
            // «Aggiorna» (dopo l'invio, se completo): scarica le 6
            // tabelle e importa in locale SOLO gli id assenti, cosi'
            // un telefono nuovo ritrova lo storico dopo l'accesso.
            workoutPuller = {
                val client = it.evoluzione.evo4.data.sync.WorkoutPullHttpClient({
                    neonConfigEnsured()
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
                    neonConfigEnsured()
                })
                client.delete(repository.allPlans(), repository.allSessions())
            },
            refreshSignalStatusReader = { requestId ->
                it.evoluzione.evo4.data.remote.RefreshRequestHttpClient({
                    neonConfigEnsured()
                }).status(requestId)
            },
            // Lotto 510: a giro «Aggiorna» finito (storico daily
            // scaricato) la Home si ricarica da sola dai dati locali.
            onManualRefreshCompleted = { viewModel.load() },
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
            rawFailureHistoryLoader = {
                getSharedPreferences("evo4_ghraw", MODE_PRIVATE).getString("failure_history", null)
            },
            rawFailureHistorySaver = { raw ->
                getSharedPreferences("evo4_ghraw", MODE_PRIVATE).edit().putString("failure_history", raw).apply()
            },
            // Passo 419: persistenza della ripresa grezzi nelle stesse
            // SharedPreferences: un parziale sopravvive alla chiusura
            // dell'app e il giro successivo riprende dalla pagina del
            // fallimento anche dopo un riavvio; record null = chiave
            // rimossa (nessuna ripresa stantia).
            rawResumeLoader = { slot ->
                getSharedPreferences("evo4_ghraw", MODE_PRIVATE).getString("resume_$slot", null)
            },
            rawResumeSaver = { slot, record ->
                val edit = getSharedPreferences("evo4_ghraw", MODE_PRIVATE).edit()
                if (record == null) edit.remove("resume_$slot") else edit.putString("resume_$slot", record)
                edit.apply()
            },
            // Passo 423: persistenza dell'esito della ripresa grezzi
            // nelle stesse SharedPreferences (chiave per slot).
            rawResumeOutcomeLoader = { slot ->
                getSharedPreferences("evo4_ghraw", MODE_PRIVATE).getString("resume_outcome_$slot", null)
            },
            rawResumeOutcomeSaver = { slot, record ->
                val edit = getSharedPreferences("evo4_ghraw", MODE_PRIVATE).edit()
                if (record == null) edit.remove("resume_outcome_$slot") else edit.putString("resume_outcome_$slot", record)
                edit.apply()
            },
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
        val manualSessionPrefs = getSharedPreferences("evo4_sessioni", MODE_PRIVATE)
        val manualSessionViewModel = it.evoluzione.evo4.ui.sessioni.ManualSessionViewModel(
            object : it.evoluzione.evo4.ui.sessioni.ManualSessionStore {
                override fun readRaw(): String? = manualSessionPrefs.getString("registro", null)
                override fun writeRaw(raw: String) { manualSessionPrefs.edit().putString("registro", raw).apply() }
            })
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
        val sessionMonitorViewModel = it.evoluzione.evo4.ui.sessioni.SessionMonitorViewModel(
            object : it.evoluzione.evo4.ui.sessioni.SessionMonitorStore {
                override fun readRaw(): String? = monitorPrefs.getString("ticks", null)
                override fun writeRaw(raw: String) { monitorPrefs.edit().putString("ticks", raw).apply() }
                override fun readRunning(): Boolean = monitorPrefs.getBoolean("running", false)
                override fun writeRunning(running: Boolean) { monitorPrefs.edit().putBoolean("running", running).apply() }
            })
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
        lifecycleScope.launch {
            runCatching {
                val todayBase = java.time.LocalDate.now()
                val snapsBase = repository.snapshotsBetween(
                    todayBase.minusDays(28).toString(), todayBase.minusDays(1).toString())
                val baseBpm = it.evoluzione.evo4.ui.sessioni.RestingHrBaseLogic.baseFromDailyValues(
                    snapsBase.mapNotNull { s -> s.value("resting_hr_bpm")?.let { v -> s.recordDate to v } },
                    todayBase.toString())
                sessionMonitorViewModel.setRestingBase(baseBpm)
                manualSessionViewModel.setRestingBase(baseBpm)
            }
        }
        val sedutaViewModel = SedutaViewModel(repository)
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
                runCatching {
                    val conn = java.net.URL(
                        it.evoluzione.evo4.ui.foodchat.openFoodFactsSearchUrl(query)
                    ).openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.setRequestProperty("User-Agent", "EVO4/361 Android")
                    conn.inputStream.bufferedReader().use { it.readText() }
                }.getOrNull()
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
        val foodChatPrefs = getSharedPreferences("evo4_foodchat", MODE_PRIVATE)
        lateinit var foodChatViewModel: FoodChatViewModel
        foodChatViewModel = FoodChatViewModel(repository, object : FoodChatStore {
            override fun readRaw(): String? = foodChatPrefs.getString("foods", null)
            override fun writeRaw(raw: String) { foodChatPrefs.edit().putString("foods", raw).apply() }
        }, localCatalogProvider = sharedLocalCatalogProvider, onMealSaved = { diarioViewModel.load() },
        webFetcher = sharedOffFetcher,
        // Lotto 655: fetcher OFF per CODICE a barre (API product per
        // EAN, stessa onesta' di rete della ricerca: fallimento =
        // null dichiarato, mai un «non trovato»).
        productFetcher = it.evoluzione.evo4.ui.foodchat.OpenFoodFactsProductFetcher { gtin ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val conn = java.net.URL(
                        it.evoluzione.evo4.ui.foodchat.openFoodFactsProductUrl(gtin)
                    ).openConnection() as java.net.HttpURLConnection
                    conn.connectTimeout = 10_000
                    conn.readTimeout = 15_000
                    conn.setRequestProperty("User-Agent", "EVO4/655 Android")
                    conn.inputStream.bufferedReader().use { it.readText() }
                }.getOrNull()
            }
        },
        // Lotto 657 (LOTTO C): livello Gemini vision — chiave di
        // Nicola dalle Impostazioni (prefs dedicate, mai nel repo),
        // chiave SOLO in header x-goog-api-key, mai nell'URL.
        geminiFetcher = it.evoluzione.evo4.ui.foodchat.GeminiVisionFetcher { apiKey, requestJson ->
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val conn = java.net.URL(
                        it.evoluzione.evo4.ui.foodchat.geminiGenerateContentUrl()
                    ).openConnection() as java.net.HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.connectTimeout = 15_000
                    conn.readTimeout = 30_000
                    conn.doOutput = true
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("x-goog-api-key", apiKey)
                    conn.outputStream.use { it.write(requestJson.toByteArray(Charsets.UTF_8)) }
                    val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
        },
        geminiKeyProvider = {
            it.evoluzione.evo4.data.security.SecurePrefs.encrypted(this, "evo4_gemini").getString("api_key", null)
        },
        // Lotto 617 (E4-bis): canale Diagnostica dell'ultima foto
        // alimenti (righe OCR grezze + classificazione), stessa
        // prefs dei crash, leggibile da remoto.
        photoDiagnosticHook = { record ->
            getSharedPreferences("evo4_diagnostica", MODE_PRIVATE).edit()
                .putString("last_ocr", record).apply()
        })
        val misuraViewModel = MisuraViewModel(repository)
        val altroViewModel = AltroViewModel(repository)
        val storiciViewModel = StoriciViewModel(repository)
        storiciVmRef = storiciViewModel
        val backupViewModel = BackupViewModel(repository)
        backupVmRef = backupViewModel
        val excelExportPrefs = getSharedPreferences("evo4_excel", MODE_PRIVATE)
        val excelExportViewModel = it.evoluzione.evo4.ui.backup.ExcelExportViewModel(object : it.evoluzione.evo4.ui.backup.ExcelExportStore {
            override fun readRaw(): String? = excelExportPrefs.getString("sheets", null)
            override fun writeRaw(raw: String) {
                excelExportPrefs.edit().putString("sheets", raw).apply()
            }
        })
        val jsonSchemaPrefs = getSharedPreferences("evo4_jsonschema", MODE_PRIVATE)
        val jsonSchemaViewModel = it.evoluzione.evo4.ui.backup.JsonSchemaViewModel(object : it.evoluzione.evo4.ui.backup.JsonSchemaStore {
            override fun readRaw(): String? = jsonSchemaPrefs.getString("document", null)
            override fun writeRaw(raw: String) {
                jsonSchemaPrefs.edit().putString("document", raw).apply()
            }
        })
        val importPreflightPrefs = getSharedPreferences("evo4_importpreflight", MODE_PRIVATE)
        val importPreflightViewModel = it.evoluzione.evo4.ui.backup.ImportPreflightViewModel(object : it.evoluzione.evo4.ui.backup.ImportPreflightStore {
            override fun readDocumentRaw(): String? = importPreflightPrefs.getString("document", null)
            override fun writeDocumentRaw(raw: String) {
                importPreflightPrefs.edit().putString("document", raw).apply()
            }
            override fun readResolutionsRaw(): String? = importPreflightPrefs.getString("resolutions", null)
            override fun writeResolutionsRaw(raw: String) {
                importPreflightPrefs.edit().putString("resolutions", raw).apply()
            }
            override fun readConfirmationRaw(): String? = importPreflightPrefs.getString("confirmation", null)
            override fun writeConfirmationRaw(raw: String) {
                importPreflightPrefs.edit().putString("confirmation", raw).apply()
            }
        }, repository)
        val aggiornamentiPrefs = getSharedPreferences("evo4_aggiornamenti", MODE_PRIVATE)
        val aggiornamentiViewModel = AggiornamentiViewModel(object : it.evoluzione.evo4.ui.aggiornamenti.OtaStore {
            override fun readDeclaredRaw(): String? = aggiornamentiPrefs.getString("declared", null)
            override fun writeDeclaredRaw(raw: String) {
                aggiornamentiPrefs.edit().putString("declared", raw).apply()
            }
            override fun readDeferralRaw(): String? = aggiornamentiPrefs.getString("deferral", null)
            override fun writeDeferralRaw(raw: String) {
                aggiornamentiPrefs.edit().putString("deferral", raw).apply()
            }
            override fun readReferenceRaw(): String? = aggiornamentiPrefs.getString("reference", null)
            override fun writeReferenceRaw(raw: String) {
                aggiornamentiPrefs.edit().putString("reference", raw).apply()
            }
        })
        aggiornamentiVmRef = aggiornamentiViewModel
        val allegatiViewModel = AllegatiViewModel()
        allegatiVmRef = allegatiViewModel
        val notifichePrefs = getSharedPreferences("evo4_notifiche", MODE_PRIVATE)
        val notificheViewModel = NotificheViewModel(object : NotificheStore {
            override fun readRaw(): String? = notifichePrefs.getString("prefs", null)
            override fun writeRaw(raw: String) {
                notifichePrefs.edit().putString("prefs", raw).apply()
            }
        }, permissionProvider = {
            android.os.Build.VERSION.SDK_INT < 33 ||
                androidx.core.content.ContextCompat.checkSelfPermission(
                    this, android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        })
        val sicurezzaPrefs = getSharedPreferences("evo4_sicurezza", MODE_PRIVATE)
        val sicurezzaViewModel = SicurezzaViewModel(object : SicurezzaStore {
            override fun readRaw(): String? = sicurezzaPrefs.getString("prefs", null)
            override fun writeRaw(raw: String) {
                sicurezzaPrefs.edit().putString("prefs", raw).apply()
            }
        }, biometricProvider = { false }, saltProvider = {
            // Salt casuale reale per l'hash del PIN: mai generato dalla logica pura.
            val bytes = ByteArray(16)
            java.security.SecureRandom().nextBytes(bytes)
            bytes.joinToString("") { "%02x".format(it) }
        })
        val cancellazionePrefs = getSharedPreferences("evo4_cancellazione", MODE_PRIVATE)
        val cancellazioneViewModel = CancellazioneViewModel(object : CancellazioneStore {
            override fun readRaw(): String? = cancellazionePrefs.getString("record", null)
            override fun writeRaw(raw: String) {
                cancellazionePrefs.edit().putString("record", raw).apply()
            }
        }, inventoryProvider = {
            // Inventario da soli conteggi reali locali (Room): giorni con
            // dati, pasti, sedute, pesate (misure), schede. Allegati: nessun
            // conteggio locale reale disponibile (storico vuoto, passo 44).
            val today = java.time.LocalDate.now()
            DataInventory(
                days = repository.snapshotsBetween("2000-01-01", today.toString()).size,
                meals = repository.mealCount(),
                workouts = repository.allSessions().size,
                measures = repository.weightHistory().size,
                attachments = 0,
                plans = repository.allPlans().size,
            )
        })
        val diagnosticaPrefs = getSharedPreferences("evo4_diagnostica", MODE_PRIVATE)
        val diagnosticaViewModel = DiagnosticaViewModel(object : DiagnosticaStore {
            override fun readRaw(): String? = diagnosticaPrefs.getString("prefs", null)
            override fun writeRaw(raw: String) {
                diagnosticaPrefs.edit().putString("prefs", raw).apply()
            }
        }, factsProvider = {
            // Fatti SOLO tecnici: versione/build installati, Android/API e
            // conteggi locali reali (Room). Nessun valore di salute passa
            // alla diagnostica (P0-47); sync/fonti: nessun testo reale
            // collegato qui, la logica dichiara i vuoti onesti.
            val today = java.time.LocalDate.now()
            DiagnosticFacts(
                appVersionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE.toLong(),
                androidRelease = android.os.Build.VERSION.RELEASE ?: "",
                sdkInt = android.os.Build.VERSION.SDK_INT,
                localDays = repository.snapshotsBetween("2000-01-01", today.toString()).size,
                localPlans = repository.allPlans().size,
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
        })
        val registroPrefs = getSharedPreferences("evo4_registro", MODE_PRIVATE)
        val registroViewModel = RegistroViewModel(object : RegistroStore {
            override fun readRaw(): String? = registroPrefs.getString("entries", null)
            override fun writeRaw(raw: String) {
                registroPrefs.edit().putString("entries", raw).apply()
            }
        })
        val misurePersPrefs = getSharedPreferences("evo4_misurepers", MODE_PRIVATE)
        val misurePersViewModel = MisurePersViewModel(object : MisurePersStore {
            override fun readRaw(): String? = misurePersPrefs.getString("defs", null)
            override fun writeRaw(raw: String) {
                misurePersPrefs.edit().putString("defs", raw).apply()
            }
        }, object : it.evoluzione.evo4.ui.misurepers.MisurePersValuesStore {
            override fun readValuesRaw(): String? = misurePersPrefs.getString("values", null)
            override fun writeValuesRaw(raw: String) {
                misurePersPrefs.edit().putString("values", raw).apply()
            }
        })
        val pianificazionePrefs = getSharedPreferences("evo4_pianificazione", MODE_PRIVATE)
        val pianificazioneViewModel = PianificazioneViewModel(object : PianificazioneStore {
            override fun readRaw(): String? = pianificazionePrefs.getString("loads", null)
            override fun writeRaw(raw: String) {
                pianificazionePrefs.edit().putString("loads", raw).apply()
            }
        }, plannedDaysProvider = { repository.plannedDays() })
        val sostituzioniPrefs = getSharedPreferences("evo4_sostituzioni", MODE_PRIVATE)
        val sostituzioniViewModel = SostituzioniViewModel(object : SostituzioniStore {
            override fun readRaw(): String? = sostituzioniPrefs.getString("entries", null)
            override fun writeRaw(raw: String) {
                sostituzioniPrefs.edit().putString("entries", raw).apply()
            }
        })
        val cardioPrefs = getSharedPreferences("evo4_cardio", MODE_PRIVATE)
        val cardioViewModel = CardioViewModel(object : CardioStore {
            override fun readRaw(): String? = cardioPrefs.getString("sessions", null)
            override fun writeRaw(raw: String) {
                cardioPrefs.edit().putString("sessions", raw).apply()
            }
        }, object : CardioRefStore {
            override fun readRefRaw(): String? = cardioPrefs.getString("maxhr", null)
            override fun writeRefRaw(raw: String) {
                cardioPrefs.edit().putString("maxhr", raw).apply()
            }
        })
        val ocrPrefs = getSharedPreferences("evo4_ocr", MODE_PRIVATE)
        val ocrViewModel = OcrViewModel(object : OcrStore {
            override fun readRaw(): String? = ocrPrefs.getString("candidates", null)
            override fun writeRaw(raw: String) {
                ocrPrefs.edit().putString("candidates", raw).apply()
            }
        }, object : OcrLinesStore {
            override fun readLinesRaw(): String? = ocrPrefs.getString("unrecognized", null)
            override fun writeLinesRaw(raw: String) {
                ocrPrefs.edit().putString("unrecognized", raw).apply()
            }
        })
        val ocrLabelPrefs = getSharedPreferences("evo4_ocrlabel", MODE_PRIVATE)
        val ocrLabelViewModel = OcrLabelViewModel(object : OcrLabelStore {
            override fun readRaw(): String? = ocrLabelPrefs.getString("candidate", null)
            override fun writeRaw(raw: String) {
                ocrLabelPrefs.edit().putString("candidate", raw).apply()
            }
        }, object : OcrLabelLinesStore {
            override fun readLinesRaw(): String? = ocrLabelPrefs.getString("unrecognized", null)
            override fun writeLinesRaw(raw: String) {
                ocrLabelPrefs.edit().putString("unrecognized", raw).apply()
            }
        })
        val barcodePrefs = getSharedPreferences("evo4_barcode", MODE_PRIVATE)
        val barcodeViewModel = BarcodeViewModel(object : BarcodeStore {
            override fun readCatalogRaw(): String? = barcodePrefs.getString("catalog", null)
            override fun writeCatalogRaw(raw: String) {
                barcodePrefs.edit().putString("catalog", raw).apply()
            }
        }, object : BarcodeScansStore {
            override fun readScansRaw(): String? = barcodePrefs.getString("scans", null)
            override fun writeScansRaw(raw: String) {
                barcodePrefs.edit().putString("scans", raw).apply()
            }
        })
        val foodSearchPrefs = getSharedPreferences("evo4_foodsearch", MODE_PRIVATE)
        val foodSearchViewModel = FoodSearchViewModel(object : FoodSearchStore {
            override fun readRaw(): String? = foodSearchPrefs.getString("favorites", null)
            override fun writeRaw(raw: String) {
                foodSearchPrefs.edit().putString("favorites", raw).apply()
            }
        }, object : FoodSearchRecentsStore {
            override fun readRecentsRaw(): String? = foodSearchPrefs.getString("recents", null)
            override fun writeRecentsRaw(raw: String) {
                foodSearchPrefs.edit().putString("recents", raw).apply()
            }
        }, catalogProvider = {
            // Catalogo locale dichiarato: alimenti associati ai codici barcode
            // su questo dispositivo, valori per 100 g come dichiarati in etichetta.
            parseBarcodeCatalog(barcodePrefs.getString("catalog", null)).map { f ->
                it.evoluzione.evo4.data.model.FoodItemRecord(
                    foodName = f.name,
                    quantity = 100.0,
                    quantityUnit = "g",
                    caloriesKcal = f.nutrients.kcalPer100,
                    proteinG = f.nutrients.proteinG,
                    carbohydrateG = f.nutrients.carbsG,
                    fatG = f.nutrients.fatG,
                    fiberG = f.nutrients.fiberG,
                    brand = null)
            }
        })
        val weightLossPrefs = getSharedPreferences("evo4_dimagrimento", MODE_PRIVATE)
        val weightLossViewModel = WeightLossViewModel(object : WeightLossStore {
            override fun readPointsRaw(): String? = weightLossPrefs.getString("points", null)
            override fun writePointsRaw(raw: String) {
                weightLossPrefs.edit().putString("points", raw).apply()
            }
        }, object : WeightLossExtrasStore {
            override fun readTargetRaw(): String? = weightLossPrefs.getString("target", null)
            override fun writeTargetRaw(raw: String) {
                weightLossPrefs.edit().putString("target", raw).apply()
            }
            override fun readPhotosRaw(): String? = weightLossPrefs.getString("photos", null)
            override fun writePhotosRaw(raw: String) {
                weightLossPrefs.edit().putString("photos", raw).apply()
            }
        })
        val chartsPrefs = getSharedPreferences("evo4_grafici", MODE_PRIVATE)
        val chartsViewModel = ChartsViewModel(object : ChartsStore {
            override fun readPointsRaw(): String? = chartsPrefs.getString("points", null)
            override fun writePointsRaw(raw: String) {
                chartsPrefs.edit().putString("points", raw).apply()
            }
            override fun readSettingsRaw(): String? = chartsPrefs.getString("settings", null)
            override fun writeSettingsRaw(raw: String) {
                chartsPrefs.edit().putString("settings", raw).apply()
            }
        })
        val hcGranularityPrefs = getSharedPreferences("evo4_hcgranularita", MODE_PRIVATE)
        val hcGranularityViewModel = HcGranularityViewModel(object : HcGranularityStore {
            override fun readSamplesRaw(): String? = hcGranularityPrefs.getString("samples", null)
            override fun writeSamplesRaw(raw: String) {
                hcGranularityPrefs.edit().putString("samples", raw).apply()
            }
            override fun readPermissionsRaw(): String? = hcGranularityPrefs.getString("permissions", null)
            override fun writePermissionsRaw(raw: String) {
                hcGranularityPrefs.edit().putString("permissions", raw).apply()
            }
        })
        val hcSyncPrefs = getSharedPreferences("evo4_hcsync", MODE_PRIVATE)
        val hcHistorySyncViewModel = HcHistorySyncViewModel(object : HcHistorySyncStore {
            override fun readPermissionsRaw(): String? = hcSyncPrefs.getString("permissions", null)
            override fun writePermissionsRaw(raw: String) {
                hcSyncPrefs.edit().putString("permissions", raw).apply()
            }
            override fun readPendingRaw(): String? = hcSyncPrefs.getString("pending", null)
            override fun writePendingRaw(raw: String) {
                hcSyncPrefs.edit().putString("pending", raw).apply()
            }
            override fun readHistoryRaw(): String? = hcSyncPrefs.getString("history", null)
            override fun writeHistoryRaw(raw: String) {
                hcSyncPrefs.edit().putString("history", raw).apply()
            }
            override fun readLastSyncRaw(): String? = hcSyncPrefs.getString("lastsync", null)
            override fun writeLastSyncRaw(raw: String) {
                hcSyncPrefs.edit().putString("lastsync", raw).apply()
            }
            override fun readEndDateRaw(): String? = hcSyncPrefs.getString("enddate", null)
            override fun writeEndDateRaw(raw: String) {
                hcSyncPrefs.edit().putString("enddate", raw).apply()
            }
        })
        val freshnessPrefs = getSharedPreferences("evo4_freschezza", MODE_PRIVATE)
        val freshnessViewModel = FreshnessViewModel(object : FreshnessStore {
            override fun readRecordsRaw(): String? = freshnessPrefs.getString("records", null)
            override fun writeRecordsRaw(raw: String) {
                freshnessPrefs.edit().putString("records", raw).apply()
            }
            override fun readReferenceRaw(): String? = freshnessPrefs.getString("reference", null)
            override fun writeReferenceRaw(raw: String) {
                freshnessPrefs.edit().putString("reference", raw).apply()
            }
        })
        val a11yPrefs = getSharedPreferences("evo4_accessibilita", MODE_PRIVATE)
        val accessibilityViewModel = AccessibilityViewModel(object : AccessibilityStore {
            override fun readThemeRaw(): String? = a11yPrefs.getString("theme", null)
            override fun writeThemeRaw(raw: String) { a11yPrefs.edit().putString("theme", raw).apply() }
            override fun readIconRaw(): String? = a11yPrefs.getString("icon", null)
            override fun writeIconRaw(raw: String) { a11yPrefs.edit().putString("icon", raw).apply() }
            override fun readPairsRaw(): String? = a11yPrefs.getString("pairs", null)
            override fun writePairsRaw(raw: String) { a11yPrefs.edit().putString("pairs", raw).apply() }
            override fun readTargetsRaw(): String? = a11yPrefs.getString("targets", null)
            override fun writeTargetsRaw(raw: String) { a11yPrefs.edit().putString("targets", raw).apply() }
            override fun readSamplesRaw(): String? = a11yPrefs.getString("samples", null)
            override fun writeSamplesRaw(raw: String) { a11yPrefs.edit().putString("samples", raw).apply() }
            override fun readScaleRaw(): String? = a11yPrefs.getString("scale", null)
            override fun writeScaleRaw(raw: String) { a11yPrefs.edit().putString("scale", raw).apply() }
        })
        val persPrefs = getSharedPreferences("evo4_personalizzazione", MODE_PRIVATE)
        val personalizationViewModel = PersonalizationViewModel(object : PersonalizationStore {
            override fun readThemeRaw(): String? = persPrefs.getString("theme", null)
            override fun writeThemeRaw(raw: String) { persPrefs.edit().putString("theme", raw).apply() }
            override fun readDensityRaw(): String? = persPrefs.getString("density", null)
            override fun writeDensityRaw(raw: String) { persPrefs.edit().putString("density", raw).apply() }
            override fun readHapticsRaw(): String? = persPrefs.getString("haptics", null)
            override fun writeHapticsRaw(raw: String) { persPrefs.edit().putString("haptics", raw).apply() }
            override fun readSamplesRaw(): String? = persPrefs.getString("samples", null)
            override fun writeSamplesRaw(raw: String) { persPrefs.edit().putString("samples", raw).apply() }
            override fun readOrderRaw(): String? = persPrefs.getString("order", null)
            override fun writeOrderRaw(raw: String) { persPrefs.edit().putString("order", raw).apply() }
        })
        val caricoPrefs = getSharedPreferences("evo4_carico", MODE_PRIVATE)
        val perceivedLoadViewModel = PerceivedLoadViewModel(object : PerceivedLoadStore {
            override fun readScreenRaw(): String? = caricoPrefs.getString("screen", null)
            override fun writeScreenRaw(raw: String) { caricoPrefs.edit().putString("screen", raw).apply() }
            override fun readLoadingRaw(): String? = caricoPrefs.getString("loading", null)
            override fun writeLoadingRaw(raw: String) { caricoPrefs.edit().putString("loading", raw).apply() }
            override fun readPlaceholdersRaw(): String? = caricoPrefs.getString("placeholders", null)
            override fun writePlaceholdersRaw(raw: String) { caricoPrefs.edit().putString("placeholders", raw).apply() }
            override fun readAnimationsRaw(): String? = caricoPrefs.getString("animations", null)
            override fun writeAnimationsRaw(raw: String) { caricoPrefs.edit().putString("animations", raw).apply() }
        })
        val formulePrefs = getSharedPreferences("evo4_formule", MODE_PRIVATE)
        val formulasViewModel = FormulasViewModel(object : FormulasStore {
            override fun readBaselineRaw(): String? = formulePrefs.getString("baseline", null)
            override fun writeBaselineRaw(raw: String) { formulePrefs.edit().putString("baseline", raw).apply() }
            override fun readModifiedRaw(): String? = formulePrefs.getString("modified", null)
            override fun writeModifiedRaw(raw: String) { formulePrefs.edit().putString("modified", raw).apply() }
            override fun readInputsRaw(): String? = formulePrefs.getString("inputs", null)
            override fun writeInputsRaw(raw: String) { formulePrefs.edit().putString("inputs", raw).apply() }
        })
        val statoSyncPrefs = getSharedPreferences("evo4_statosync", MODE_PRIVATE)
        val syncStatusViewModel = SyncStatusViewModel(object : SyncStatusStore {
            override fun readEventsRaw(): String? = statoSyncPrefs.getString("events", null)
            override fun writeEventsRaw(raw: String) { statoSyncPrefs.edit().putString("events", raw).apply() }
            override fun readReferenceRaw(): String? = statoSyncPrefs.getString("reference", null)
            override fun writeReferenceRaw(raw: String) { statoSyncPrefs.edit().putString("reference", raw).apply() }
        })
        val guidaChatPrefs = getSharedPreferences("evo4_guidachat", MODE_PRIVATE)
        val chatGuideViewModel = ChatGuideViewModel(object : ChatGuideStore {
            override fun readProposalRaw(): String? = guidaChatPrefs.getString("proposal", null)
            override fun writeProposalRaw(raw: String) { guidaChatPrefs.edit().putString("proposal", raw).apply() }
            override fun readA11yRaw(): String? = guidaChatPrefs.getString("a11y", null)
            override fun writeA11yRaw(raw: String) { guidaChatPrefs.edit().putString("a11y", raw).apply() }
        })
        val screenshotQaPrefs = getSharedPreferences("evo4_screenshotqa", MODE_PRIVATE)
        val screenshotQaViewModel = ScreenshotQaViewModel(object : ScreenshotQaStore {
            override fun readToolRaw(): String? = screenshotQaPrefs.getString("tool", null)
            override fun writeToolRaw(raw: String) { screenshotQaPrefs.edit().putString("tool", raw).apply() }
            override fun readResultsRaw(): String? = screenshotQaPrefs.getString("results", null)
            override fun writeResultsRaw(raw: String) { screenshotQaPrefs.edit().putString("results", raw).apply() }
        })
        val masterFlowsPrefs = getSharedPreferences("evo4_flussimaestro", MODE_PRIVATE)
        val masterFlowsViewModel = MasterFlowsViewModel(object : MasterFlowsStore {
            override fun readResultsRaw(): String? = masterFlowsPrefs.getString("results", null)
            override fun writeResultsRaw(raw: String) { masterFlowsPrefs.edit().putString("results", raw).apply() }
        })
        val acceptanceGatesPrefs = getSharedPreferences("evo4_accettazione", MODE_PRIVATE)
        val acceptanceGatesViewModel = AcceptanceGatesViewModel(object : AcceptanceGatesStore {
            override fun readResultsRaw(): String? = acceptanceGatesPrefs.getString("results", null)
            override fun writeResultsRaw(raw: String) { acceptanceGatesPrefs.edit().putString("results", raw).apply() }
        })
        val widgetPrefs = getSharedPreferences("evo4_widget", MODE_PRIVATE)
        val widgetShortcutsViewModel = WidgetShortcutsViewModel(object : WidgetShortcutsStore {
            override fun readDataRaw(): String? = widgetPrefs.getString("data", null)
            override fun writeDataRaw(raw: String) { widgetPrefs.edit().putString("data", raw).apply() }
            override fun readRoutesRaw(): String? = widgetPrefs.getString("routes", null)
            override fun writeRoutesRaw(raw: String) { widgetPrefs.edit().putString("routes", raw).apply() }
        }, object : it.evoluzione.evo4.ui.widget.WidgetFeedStore {
            override fun writeFedAtRaw(raw: String) { widgetPrefs.edit().putString("fed_at", raw).apply() }
        })
        val provePrefs = getSharedPreferences("evo4_prove", MODE_PRIVATE)
        val checklistEvidenceViewModel = ChecklistEvidenceViewModel(object : ChecklistEvidenceStore {
            override fun readEvidenceRaw(): String? = provePrefs.getString("evidence", null)
            override fun writeEvidenceRaw(raw: String) { provePrefs.edit().putString("evidence", raw).apply() }
        })
        val deviceTestReadinessViewModel = DeviceTestReadinessViewModel(object : DeviceTestReadinessStore {
            override fun readDeclaredRaw(): String? = provePrefs.getString("readiness", null)
            override fun writeDeclaredRaw(raw: String) { provePrefs.edit().putString("readiness", raw).apply() }
        }, object : ChecklistEvidenceStore {
            override fun readEvidenceRaw(): String? = provePrefs.getString("evidence", null)
            override fun writeEvidenceRaw(raw: String) { provePrefs.edit().putString("evidence", raw).apply() }
        })
        val remoteNoveltiesViewModel = RemoteNoveltiesViewModel(object : RemoteNoveltiesStore {
            override fun readVerifiedRaw(): String? = provePrefs.getString("remote_novelties", null)
            override fun writeVerifiedRaw(raw: String) { provePrefs.edit().putString("remote_novelties", raw).apply() }
        })
        val mealCopyPrefs = getSharedPreferences("evo4_copiapasti", MODE_PRIVATE)
        val mealCopyViewModel = MealCopyViewModel(object : MealTemplateStore {
            override fun readRaw(): String? = mealCopyPrefs.getString("templates", null)
            override fun writeRaw(raw: String) {
                mealCopyPrefs.edit().putString("templates", raw).apply()
            }
        })
        val accountPrefs = getSharedPreferences("evo4_account", MODE_PRIVATE)
        val authPrefs = it.evoluzione.evo4.data.security.SecurePrefs.encrypted(this, "evo4_auth")
        // Lotto 490 (Neon): client Neon Auth (Better Auth) — sign-in
        // email, scambio JWT per la Data API, rinnovo dallo scambio
        // col token di sessione salvato. Sostituisce il client GoTrue
        // Supabase; store sessione e logica di rinnovo (passo 412)
        // invariati. Primo accesso di Nicola = un login in app (con
        // registrazione automatica se l'account Neon non esiste).
        val supabaseAuthClient = it.evoluzione.evo4.data.remote.NeonAuthHttpClient()
        // Passo 414: rinnovo per i giri grezzi — stesso client Auth
        // dell'Account; a rinnovo riuscito la sessione aggiornata
        // viene PERSISTITA nello store condiviso e il nuovo access
        // token torna al lettore, che ripete il giro una sola volta.
        ghRawSessionRefresherRef = { session ->
            when (val refreshed = supabaseAuthClient.refreshSession(session, System.currentTimeMillis())) {
                is it.evoluzione.evo4.data.remote.NeonSignInResult.Success -> {
                    authPrefs.edit().putString("session",
                        it.evoluzione.evo4.data.remote.serializeAuthSession(refreshed.session)).apply()
                    refreshed.session.accessToken
                }
                is it.evoluzione.evo4.data.remote.NeonSignInResult.Failure -> null
            }
        }
        // Lotto 514: ensurer dei percorsi autenticati — legge la
        // sessione salvata, la rinnova se scaduta (SessionEnsureLogic)
        // PRIMA di costruire la config, persiste la sessione
        // rinnovata nello store condiviso e svuota lo store solo
        // se il server ha rifiutato il rinnovo (revoca reale).
        // Lotto 558: l'implementazione e' la classe condivisa
        // SessionEnsurer (stessa semantica del 514), usata anche
        // dalla sorgente remota del repository e dal worker.
        val sessionEnsurer = it.evoluzione.evo4.data.remote.SessionEnsurer(
            readRaw = { authPrefs.getString("session", null) },
            writeRaw = { raw -> authPrefs.edit().putString("session", raw).apply() },
            clearRaw = { authPrefs.edit().remove("session").apply() },
            refreshFn = { session, now -> supabaseAuthClient.refreshSession(session, now) },
            apiKey = BuildConfig.SUPABASE_API_KEY,
        )
        repoSessionEnsurerRef = sessionEnsurer
        neonSessionEnsurerRef = {
            sessionEnsurer.ensuredConfig(System.currentTimeMillis())
        }
        val accountViewModel = AccountViewModel(object : SessionStore {
            override fun readRaw(): String? = accountPrefs.getString("session", null)
            override fun writeRaw(raw: String) {
                accountPrefs.edit().putString("session", raw).apply()
            }
        }, authStore = object : AuthSessionStore {
            override fun readRaw(): String? = authPrefs.getString("session", null)
            override fun writeRaw(raw: String) {
                authPrefs.edit().putString("session", raw).apply()
            }
        }, apiKeyPresent = true, // Lotto 490: endpoint Neon Auth pubblico cablato in build, accesso sempre tentabile.
            signInFn = { email, password, now -> supabaseAuthClient.signIn(email, password, now) },
            refreshFn = { session, now -> supabaseAuthClient.refreshSession(session, now) })
        // Passo 412: rinnovo automatico all'avvio — una sessione salvata
        // scaduta col refresh token viene rinnovata qui, senza aspettare
        // l'apertura della pagina Account, cosi' anche i giri grezzi in
        // Evoluzione (che leggono la sessione salvata a ogni giro)
        // trovano il token rinnovato persistito.
        accountViewModel.ensureSessionFresh()
        val settingsPrefs = getSharedPreferences("evo4_settings", MODE_PRIVATE)
        val impostazioniViewModel = ImpostazioniViewModel(object : SettingsStore {
            override fun readRaw(): String? = settingsPrefs.getString("settings", null)
            override fun writeRaw(raw: String) {
                settingsPrefs.edit().putString("settings", raw).apply()
            }
        })
        val settingsGroupsPrefs = getSharedPreferences("evo4_gruppi_impostazioni", MODE_PRIVATE)
        val settingsGroupsViewModel = SettingsGroupsViewModel(object : SettingsGroupsStore {
            override fun readStatesRaw(): String? = settingsGroupsPrefs.getString("states", null)
            override fun writeStatesRaw(raw: String) {
                settingsGroupsPrefs.edit().putString("states", raw).apply()
            }
            override fun readQueryRaw(): String? = settingsGroupsPrefs.getString("query", null)
            override fun writeQueryRaw(raw: String) {
                settingsGroupsPrefs.edit().putString("query", raw).apply()
            }
        })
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
                var showDashboard by remember { mutableStateOf(false) }
                // Lotto 604: barra a SCOMPARSA (scelta A di Nicola) —
                // stato di visibilita' e ultimo tocco nel contenitore;
                // la logica pura e' in FloatingBarLogic (barVisible*).
                var barVisible by remember { mutableStateOf(true) }
                var barLastTouchMs by remember { mutableStateOf(System.currentTimeMillis()) }
                var barFacadePageRef by remember { mutableStateOf(false) }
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
                        "diario" -> { diarioViewModel.load(); foodChatViewModel.load(); showDiario = true }
                        "altro" -> { altroViewModel.load(); showAltro = true }
                        "misura", "acqua" -> { misuraFocusWater = route == "acqua"; misuraViewModel.load(); showMisura = true }
                        "evoluzione" -> { evoluzioneViewModel.load(); showEvoluzione = true }
                        else -> viewModel.load()
                    }
                }
                // Lotto 604: a ogni cambio pagina la barra parte
                // VISIBILE; sulle pagine a facciata unica (Dashboard)
                // scompare da sola dopo ~3 s senza tocchi.
                val barFacadePage = showDashboard
                barFacadePageRef = barFacadePage
                androidx.compose.runtime.LaunchedEffect(barSelectedRoute) {
                    barVisible = true
                    barLastTouchMs = System.currentTimeMillis()
                }
                androidx.compose.runtime.LaunchedEffect(barVisible, barLastTouchMs, barFacadePage) {
                    if (barVisible && barFacadePage) {
                        kotlinx.coroutines.delay(it.evoluzione.evo4.ui.home.BAR_AUTO_HIDE_DELAY_MS)
                        if (System.currentTimeMillis() - barLastTouchMs >=
                            it.evoluzione.evo4.ui.home.BAR_AUTO_HIDE_DELAY_MS) {
                            barVisible = it.evoluzione.evo4.ui.home.barVisibleAfterIdle(
                                facadePage = true, visible = true,
                                idleMs = System.currentTimeMillis() - barLastTouchMs)
                        }
                    }
                }
                // Lotto 604: pagine con scroll — scorrendo in basso la
                // barra si nasconde, scorrendo in alto riappare
                // (NestedScroll sul contenitore: i delta arrivano
                // dalle liste interne; segno convertito dalla logica).
                val barScrollConnection = remember {
                    object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
                        override fun onPreScroll(
                            available: androidx.compose.ui.geometry.Offset,
                            source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
                        ): androidx.compose.ui.geometry.Offset {
                            if (!barFacadePageRef) {
                                val scrollDownDp = when {
                                    available.y < -12f -> 5
                                    available.y > 12f -> -5
                                    else -> 0
                                }
                                if (scrollDownDp != 0) {
                                    barVisible = it.evoluzione.evo4.ui.home.barVisibleAfterScroll(
                                        barVisible, scrollDownDp, atTop = false)
                                    if (barVisible) barLastTouchMs = System.currentTimeMillis()
                                }
                            }
                            return androidx.compose.ui.geometry.Offset.Zero
                        }
                    }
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
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().nestedScroll(barScrollConnection)) {
                // Passo 474 + lotto 604: distanza inferiore del
                // contenitore secondo visibilita' della barra a
                // scomparsa (barContentClearanceDp): facciata unica
                // (Dashboard) = altezza piena, nessun spazio riservato;
                // pagine con scroll = clearance piena a barra visibile,
                // solo zona maniglia a barra nascosta.
                androidx.compose.foundation.layout.Box(
                    Modifier.fillMaxSize().padding(
                        bottom = it.evoluzione.evo4.ui.home.barContentClearanceDp(barVisible, barFacadePage).dp)) {
                if (showDashboard) {
                    val dashHomeState by viewModel.state.collectAsState()
                    val currentDash = dashHomeState
                    if (currentDash == null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("Caricamento dati locali…", color = EvoTokens.Silver)
                        }
                    } else {
                        val dashEvoState by evoluzioneViewModel.state.collectAsState()
                        it.evoluzione.evo4.ui.home.DashboardScreen(currentDash,
                            refreshStatusText = it.evoluzione.evo4.ui.home.HomeRefreshBarLogic.rowStatusText(
                                dashEvoState?.manualRefreshRunning ?: false, dashEvoState?.manualRefreshText),
                            onRefresh = { evoluzioneViewModel.manualRefresh() },
                            onNavigate = { route -> barNavigate(route) })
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
                            onRemoveEntryState = { settingsGroupsViewModel.removeEntryState(it) })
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
                            onRemoveSession = { cardioViewModel.removeSession(it) },
                            onSetMeasuredMaxHr = { cardioViewModel.setMeasuredMaxHr(it) },
                            onSetEstimatedMaxHr = { cardioViewModel.setEstimatedMaxHr(it) },
                            onClearMaxHr = { cardioViewModel.clearMaxHr() })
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
                            onClearDeferral = { aggiornamentiViewModel.clearDeferral() })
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
                        StoriciScreen(currentStorici, onBack = { showStorici = false; altroViewModel.load(); showAltro = true })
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
                            onFoodChatConfirm = { foodChatViewModel.confirm(it) },
                            onFoodChatSearchWeb = { foodChatViewModel.searchWeb(it) },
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
                            onDeletePlanById = { planId -> planEditViewModel.deletePlanById(planId) })
                    }
                } else if (showSeduta) {
                    // BLE: avvio/stop legati alla visibilita' della Seduta;
                    // permessi chiesti una volta se mancano, poi start diretto.
                    LaunchedEffect(showSeduta) {
                        if (bleClient.hasPermissions()) bleClient.start()
                        else blePermissionLauncher.launch(
                            it.evoluzione.evo4.data.ble.BleTransportLogic.RUNTIME_PERMISSIONS.toTypedArray())
                    }
                    androidx.compose.runtime.DisposableEffect(showSeduta) {
                        onDispose { bleClient.stop() }
                    }
                    val sedutaState by sedutaViewModel.state.collectAsState()
                    val sedutaNotFound by sedutaViewModel.notFound.collectAsState()
                    val sedutaRestEndsAt by sedutaViewModel.restEndsAtMs.collectAsState()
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
                            restEndsAtMs = sedutaRestEndsAt,
                            onRestAdd30 = { sedutaViewModel.addRest30() },
                            onRestSkip = { sedutaViewModel.skipRest() },
                            // Lotto 597 (S3a): navigazione e ricarica SOLO
                            // a cancellazione completata (onDone del VM).
                            onDeleteSession = { sedutaViewModel.deleteCurrent { showSeduta = false; allenamentoViewModel.load() } },
                            onClose = { sedutaViewModel.close() },
                            hrLiveText = when {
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
                        val sessionsView by manualSessionViewModel.view.collectAsState()
                        val manualMessage by manualSessionViewModel.message.collectAsState()
                        val manualSummary by manualSessionViewModel.summary.collectAsState()
                        val monitorState by sessionMonitorViewModel.state.collectAsState()
                        AllenamentoScreen(currentAllenamento,
                            startWithDayPicker = allenamentoDayPicker,
                            manualControl = manualControl,
                            sessionsView = sessionsView,
                            manualMessage = manualMessage,
                            onManualStart = { t -> manualSessionViewModel.start(t, System.currentTimeMillis() / 1000) },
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
                            onBack = { showEvoluzione = false; viewModel.load() },
                            onSyncNow = { evoluzioneViewModel.syncNow() },
                            onManualRefresh = { evoluzioneViewModel.manualRefresh() },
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
                        HomeScreen(current, refreshStatusText = it.evoluzione.evo4.ui.home.HomeRefreshBarLogic.rowStatusText(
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
                            if (route == "allenamento" || route == "allenamento-cambia") {
                                allenamentoDayPicker = route == "allenamento-cambia"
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
                // Barra fluttuante globale (passo 473) a SCOMPARSA
                // (lotto 604): scivola in basso quando si nasconde;
                // a barra nascosta resta solo la maniglia di richiamo
                // al bordo inferiore (tocco/swipe in alto = riappare).
                androidx.compose.animation.AnimatedVisibility(
                    visible = barVisible,
                    enter = androidx.compose.animation.slideInVertically { it },
                    exit = androidx.compose.animation.slideOutVertically { it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    it.evoluzione.evo4.ui.home.FloatingBottomBar(
                        selectedRoute = barSelectedRoute,
                        onQuickAdd = { barLastTouchMs = System.currentTimeMillis(); showQuickAddGlobal = true },
                        onNavigate = { route -> barLastTouchMs = System.currentTimeMillis(); barNavigate(route) },
                    )
                }
                if (!barVisible) {
                    it.evoluzione.evo4.ui.home.FloatingBarHandle(
                        onReveal = { barVisible = true; barLastTouchMs = System.currentTimeMillis() },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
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
    // Lotti 522-525: catena delle 17 schermate secondarie estratta da
    // Evo4Root (MethodTooLargeException, CI 830) in questa funzione
    // membro. Causa vera dei fallimenti CI 831-833, letta nel log
    // completo: «Unresolved reference 'Composable'» — in MainActivity
    // mancava l'import androidx.compose.runtime.Composable, quindi
    // l'annotazione non si applicava e ogni chiamata @Composable
    // nella funzione risultava fuori contesto. Lotto 525: import
    // aggiunto; la catena if/else-if resta (forma della catena
    // originale, che compilava). Lotto 526: annotazione @Composable
    // ripristinata sulla funzione (era caduta nella riscrittura del
    // commento del 525) e rimossa l'annotazione orfana rimasta sopra
    // secondaryId dalla funzione locale del 522 (CI 834).
    @Composable
    private fun SecondaryScreensSection(id: String, hcGranularityViewModel: HcGranularityViewModel, hcHistorySyncViewModel: HcHistorySyncViewModel, freshnessViewModel: FreshnessViewModel, accessibilityViewModel: AccessibilityViewModel, personalizationViewModel: PersonalizationViewModel, perceivedLoadViewModel: PerceivedLoadViewModel, formulasViewModel: FormulasViewModel, syncStatusViewModel: SyncStatusViewModel, masterFlowsViewModel: MasterFlowsViewModel, acceptanceGatesViewModel: AcceptanceGatesViewModel, widgetShortcutsViewModel: WidgetShortcutsViewModel, checklistEvidenceViewModel: ChecklistEvidenceViewModel, deviceTestReadinessViewModel: DeviceTestReadinessViewModel, remoteNoveltiesViewModel: RemoteNoveltiesViewModel, screenshotQaViewModel: ScreenshotQaViewModel, chatGuideViewModel: ChatGuideViewModel, accountViewModel: AccountViewModel, onBackToAltro: (String) -> Unit) {
        if (id == "hcGranularita") {
                            val hcGranularityState by hcGranularityViewModel.state.collectAsState()
                            val currentHcGranularity = hcGranularityState
                            if (currentHcGranularity == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                HcGranularityScreen(currentHcGranularity,
                                    onBack = { onBackToAltro("hcGranularita") },
                                    onSetKindGranted = { kind, granted -> hcGranularityViewModel.setKindGranted(kind, granted) },
                                    onAddSample = { kind, date, value -> hcGranularityViewModel.addSample(kind, date, value) },
                                    onRemoveSample = { kind, date -> hcGranularityViewModel.removeSample(kind, date) })
                            }
        } else if (id == "hcSync") {
                            val hcSyncState by hcHistorySyncViewModel.state.collectAsState()
                            val currentHcSync = hcSyncState
                            if (currentHcSync == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                HcHistorySyncScreen(currentHcSync,
                                    onBack = { onBackToAltro("hcSync") },
                                    onSetKindGranted = { kind, granted -> hcHistorySyncViewModel.setKindGranted(kind, granted) },
                                    onSetEndDate = { hcHistorySyncViewModel.setEndDate(it) },
                                    onAddPending = { kind, date, value -> hcHistorySyncViewModel.addPending(kind, date, value) },
                                    onRemovePending = { hcHistorySyncViewModel.removePending(it) },
                                    onRunSync = { hcHistorySyncViewModel.runSync() })
                            }
        } else if (id == "freschezza") {
                            val freshnessState by freshnessViewModel.state.collectAsState()
                            val currentFreshness = freshnessState
                            if (currentFreshness == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                FreshnessScreen(currentFreshness,
                                    onBack = { onBackToAltro("freschezza") },
                                    onSetReference = { freshnessViewModel.setReference(it) },
                                    onAddRecord = { source, instant -> freshnessViewModel.addRecord(source, instant) },
                                    onRemoveRecord = { freshnessViewModel.removeRecord(it) })
                            }
        } else if (id == "accessibilita") {
                            val a11yState by accessibilityViewModel.state.collectAsState()
                            val currentA11y = a11yState
                            if (currentA11y == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                AccessibilityScreen(currentA11y,
                                    onBack = { onBackToAltro("accessibilita") },
                                    onSetTheme = { accessibilityViewModel.setTheme(it) },
                                    onClearTheme = { accessibilityViewModel.clearTheme() },
                                    onSetIcon = { accessibilityViewModel.setIcon(it) },
                                    onClearIcon = { accessibilityViewModel.clearIcon() },
                                    onSetScale = { accessibilityViewModel.setScale(it) },
                                    onAddPair = { n, f, b, l -> accessibilityViewModel.addPair(n, f, b, l) },
                                    onRemovePair = { accessibilityViewModel.removePair(it) },
                                    onAddTarget = { n, w, h -> accessibilityViewModel.addTarget(n, w, h) },
                                    onRemoveTarget = { accessibilityViewModel.removeTarget(it) },
                                    onAddSample = { n, b -> accessibilityViewModel.addSample(n, b) },
                                    onRemoveSample = { accessibilityViewModel.removeSample(it) })
                            }
        } else if (id == "personalizzazione") {
                            val persState by personalizationViewModel.state.collectAsState()
                            val currentPers = persState
                            if (currentPers == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                PersonalizationScreen(currentPers,
                                    onBack = { onBackToAltro("personalizzazione") },
                                    onSetTheme = { personalizationViewModel.setTheme(it) },
                                    onClearTheme = { personalizationViewModel.clearTheme() },
                                    onSetDensity = { personalizationViewModel.setDensity(it) },
                                    onClearDensity = { personalizationViewModel.clearDensity() },
                                    onSetHaptic = { c, e -> personalizationViewModel.setHaptic(c, e) },
                                    onRemoveHaptic = { personalizationViewModel.removeHaptic(it) },
                                    onAddSample = { n, b -> personalizationViewModel.addSample(n, b) },
                                    onRemoveSample = { personalizationViewModel.removeSample(it) },
                                    onDeclareSpecOrder = { personalizationViewModel.declareSpecOrder() },
                                    onMoveSection = { id, up -> personalizationViewModel.moveSection(id, up) },
                                    onClearOrder = { personalizationViewModel.clearOrder() })
                            }
        } else if (id == "carico") {
                            val caricoState by perceivedLoadViewModel.state.collectAsState()
                            val currentCarico = caricoState
                            if (currentCarico == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                PerceivedLoadScreen(currentCarico,
                                    onBack = { onBackToAltro("carico") },
                                    onSetScreen = { perceivedLoadViewModel.setScreen(it) },
                                    onClearScreen = { perceivedLoadViewModel.clearScreen() },
                                    onSetLoading = { perceivedLoadViewModel.setLoading(it) },
                                    onAddPlaceholder = { s, w, h, fw, fh -> perceivedLoadViewModel.addPlaceholder(s, w, h, fw, fh) },
                                    onRemovePlaceholder = { perceivedLoadViewModel.removePlaceholder(it) },
                                    onAddAnimation = { n, k, d -> perceivedLoadViewModel.addAnimation(n, k, d) },
                                    onRemoveAnimation = { perceivedLoadViewModel.removeAnimation(it) })
                            }
        } else if (id == "formule") {
                            val formuleState by formulasViewModel.state.collectAsState()
                            val currentFormule = formuleState
                            if (currentFormule == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                FormulasScreen(currentFormule,
                                    onBack = { onBackToAltro("formule") },
                                    onSetBaseline = { id, v -> formulasViewModel.setBaseline(id, v) },
                                    onSetModified = { id, v -> formulasViewModel.setModified(id, v) },
                                    onRemoveBaseline = { formulasViewModel.removeBaseline(it) },
                                    onRemoveModified = { formulasViewModel.removeModified(it) },
                                    onSetInputs = { i, b, s, c -> formulasViewModel.setInputs(i, b, s, c) },
                                    onClearInputs = { formulasViewModel.clearInputs() })
                            }
        } else if (id == "statoSync") {
                            val statoSyncState by syncStatusViewModel.state.collectAsState()
                            val currentStatoSync = statoSyncState
                            if (currentStatoSync == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                SyncStatusScreen(currentStatoSync,
                                    onBack = { onBackToAltro("statoSync") },
                                    onAddEvent = { src, out, at, code, msg, rec -> syncStatusViewModel.addEvent(src, out, at, code, msg, rec) },
                                    onRemoveEvent = { src, out, at -> syncStatusViewModel.removeEvent(src, out, at) },
                                    onSetReference = { syncStatusViewModel.setReference(it) },
                                    onClearReference = { syncStatusViewModel.clearReference() })
                            }
        } else if (id == "flussiMaestro") {
                            val masterFlowsState by masterFlowsViewModel.state.collectAsState()
                            val currentMasterFlows = masterFlowsState
                            if (currentMasterFlows == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali\u2026", color = EvoTokens.Silver)
                                }
                            } else {
                                MasterFlowsScreen(currentMasterFlows,
                                    onBack = { onBackToAltro("flussiMaestro") },
                                    onAddResult = { f, st, o -> masterFlowsViewModel.addResult(f, st, o) },
                                    onRemoveResult = { f, st -> masterFlowsViewModel.removeResult(f, st) })
                            }
        } else if (id == "accettazione") {
                            val acceptanceGatesState by acceptanceGatesViewModel.state.collectAsState()
                            val currentAccettazione = acceptanceGatesState
                            if (currentAccettazione == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                AcceptanceGatesScreen(currentAccettazione,
                                    onBack = { onBackToAltro("accettazione") },
                                    onAddResult = { g, o -> acceptanceGatesViewModel.addResult(g, o) },
                                    onRemoveResult = { g -> acceptanceGatesViewModel.removeResult(g) })
                            }
        } else if (id == "widget") {
                            val widgetState by widgetShortcutsViewModel.state.collectAsState()
                            val currentWidget = widgetState
                            if (currentWidget == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                WidgetShortcutsScreen(currentWidget,
                                    onBack = { onBackToAltro("widget") },
                                    onSetData = { d, t, c, q, s, h, a, r -> widgetShortcutsViewModel.setData(d, t, c, q, s, h, a, r) },
                                    onClearData = { widgetShortcutsViewModel.clearData() },
                                    onSetRoute = { r, p -> widgetShortcutsViewModel.setRoute(r, p) })
                            }
        } else if (id == "prove") {
                            val proveState by checklistEvidenceViewModel.state.collectAsState()
                            val currentProve = proveState
                            if (currentProve == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                ChecklistEvidenceScreen(currentProve,
                                    onBack = { onBackToAltro("prove") },
                                    onAddEvidence = { i, k, r -> checklistEvidenceViewModel.addEvidence(i, k, r) },
                                    onRemoveEvidence = { i, k, r -> checklistEvidenceViewModel.removeEvidence(i, k, r) })
                            }
        } else if (id == "pianoCollaudo") {
                            val pianoState by deviceTestReadinessViewModel.state.collectAsState()
                            val currentPiano = pianoState
                            if (currentPiano == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                DeviceTestPlanScreen(currentPiano,
                                    onBack = { onBackToAltro("pianoCollaudo") },
                                    onAddPrerequisite = { i, p -> deviceTestReadinessViewModel.addPrerequisite(i, p) },
                                    onRemovePrerequisite = { i, p -> deviceTestReadinessViewModel.removePrerequisite(i, p) })
                            }
        } else if (id == "checklistRemota") {
                            val remoteState by remoteNoveltiesViewModel.state.collectAsState()
                            val currentRemote = remoteState
                            if (currentRemote == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                RemoteNoveltiesScreen(currentRemote,
                                    onBack = { onBackToAltro("checklistRemota") },
                                    onDeclareVerified = { remoteNoveltiesViewModel.declareVerified(it) },
                                    onRemoveVerified = { remoteNoveltiesViewModel.removeVerified(it) })
                            }
        } else if (id == "screenshotQa") {
                            val screenshotQaState by screenshotQaViewModel.state.collectAsState()
                            val currentScreenshotQa = screenshotQaState
                            if (currentScreenshotQa == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali\u2026", color = EvoTokens.Silver)
                                }
                            } else {
                                ScreenshotQaScreen(currentScreenshotQa,
                                    onBack = { onBackToAltro("screenshotQa") },
                                    onSetTool = { screenshotQaViewModel.setTool(it) },
                                    onClearTool = { screenshotQaViewModel.clearTool() },
                                    onAddResult = { c, f, t, o -> screenshotQaViewModel.addResult(c, f, t, o) },
                                    onRemoveResult = { c, f, t -> screenshotQaViewModel.removeResult(c, f, t) })
                            }
        } else if (id == "guidaChat") {
                            val guidaChatState by chatGuideViewModel.state.collectAsState()
                            val currentGuidaChat = guidaChatState
                            if (currentGuidaChat == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                ChatGuideScreen(currentGuidaChat,
                                    onBack = { onBackToAltro("guidaChat") },
                                    onSetProposal = { meal, food, qty, unit, kcal, p, c, f, rev -> chatGuideViewModel.setProposal(meal, food, qty, unit, kcal, p, c, f, rev) },
                                    onClearProposal = { chatGuideViewModel.clearProposal() },
                                    onAddA11y = { chatGuideViewModel.addA11y(it) },
                                    onRemoveA11y = { chatGuideViewModel.removeA11y(it) })
                            }
        } else if (id == "account") {
                            val accountState by accountViewModel.state.collectAsState()
                            val currentAccount = accountState
                            if (currentAccount == null) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("Caricamento dati locali…", color = EvoTokens.Silver)
                                }
                            } else {
                                val accountAuthState by accountViewModel.authState.collectAsState()
                                AccountScreen(currentAccount,
                                    onBack = { onBackToAltro("account") },
                                    authState = accountAuthState,
                                    onSignIn = { email, password -> accountViewModel.signIn(email, password) },
                                    onSignOut = { accountViewModel.signOut() })
                            }
        }
    }
}
