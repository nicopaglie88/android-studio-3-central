package it.evoluzione.evo4

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import it.evoluzione.evo4.ui.accessibilita.AccessibilityScreen
import it.evoluzione.evo4.ui.accessibilita.AccessibilityViewModel
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesScreen
import it.evoluzione.evo4.ui.accettazione.AcceptanceGatesViewModel
import it.evoluzione.evo4.ui.account.AccountScreen
import it.evoluzione.evo4.ui.account.AccountViewModel
import it.evoluzione.evo4.ui.carico.PerceivedLoadScreen
import it.evoluzione.evo4.ui.carico.PerceivedLoadViewModel
import it.evoluzione.evo4.ui.evoluzione.FreshnessScreen
import it.evoluzione.evo4.ui.evoluzione.FreshnessViewModel
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsScreen
import it.evoluzione.evo4.ui.flussimaestro.MasterFlowsViewModel
import it.evoluzione.evo4.ui.formule.FormulasScreen
import it.evoluzione.evo4.ui.formule.FormulasViewModel
import it.evoluzione.evo4.ui.guidachat.ChatGuideScreen
import it.evoluzione.evo4.ui.guidachat.ChatGuideViewModel
import it.evoluzione.evo4.ui.healthconnect.HcGranularityScreen
import it.evoluzione.evo4.ui.healthconnect.HcGranularityViewModel
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncScreen
import it.evoluzione.evo4.ui.healthconnect.HcHistorySyncViewModel
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationScreen
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationViewModel
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceScreen
import it.evoluzione.evo4.ui.prove.ChecklistEvidenceViewModel
import it.evoluzione.evo4.ui.prove.DeviceTestPlanScreen
import it.evoluzione.evo4.ui.prove.DeviceTestReadinessViewModel
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesScreen
import it.evoluzione.evo4.ui.prove.RemoteNoveltiesViewModel
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaScreen
import it.evoluzione.evo4.ui.screenshotqa.ScreenshotQaViewModel
import it.evoluzione.evo4.ui.statosync.SyncStatusScreen
import it.evoluzione.evo4.ui.statosync.SyncStatusViewModel
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.widget.WidgetShortcutsScreen
import it.evoluzione.evo4.ui.widget.WidgetShortcutsViewModel

/**
 * Lotto 756 (E30-b): sezione delle 17 schermate secondarie,
 * estratta da MainActivity a comportamento invariato (corpo
 * byte-identico alla funzione membro dei lotti 522-526; ora
 * top-level nello stesso package, stessa firma e stessa catena).
 */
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
fun SecondaryScreensSection(id: String, hcGranularityViewModel: HcGranularityViewModel, hcHistorySyncViewModel: HcHistorySyncViewModel, freshnessViewModel: FreshnessViewModel, accessibilityViewModel: AccessibilityViewModel, personalizationViewModel: PersonalizationViewModel, perceivedLoadViewModel: PerceivedLoadViewModel, formulasViewModel: FormulasViewModel, syncStatusViewModel: SyncStatusViewModel, masterFlowsViewModel: MasterFlowsViewModel, acceptanceGatesViewModel: AcceptanceGatesViewModel, widgetShortcutsViewModel: WidgetShortcutsViewModel, checklistEvidenceViewModel: ChecklistEvidenceViewModel, deviceTestReadinessViewModel: DeviceTestReadinessViewModel, remoteNoveltiesViewModel: RemoteNoveltiesViewModel, screenshotQaViewModel: ScreenshotQaViewModel, chatGuideViewModel: ChatGuideViewModel, accountViewModel: AccountViewModel, onBackToAltro: (String) -> Unit) {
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
