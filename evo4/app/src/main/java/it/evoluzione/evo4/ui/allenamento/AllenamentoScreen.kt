package it.evoluzione.evo4.ui.allenamento

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.pageEntryMotion
import it.evoluzione.evo4.ui.home.InfoPanelButton
import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoPanelView

/**
 * Pagina Allenamento «Palestra» (lotto 607, disegno approvato da Nicola
 * il 2026-12-26, mockup 14): intestazione minima (+ striscia seduta in
 * corso se attiva), TRE QUADRATI grandi subito in cima, card PROPOSTA
 * unica a rotazione (G7: mai «Oggi» con un altro nome-giorno), riga
 * monitoraggio compatta (LED + una parola). Lotto 729 (E40-b,
 * direttiva essenzialità di Nicola 2026-12-27): «Le altre giornate»,
 * «Ultime sedute» e «Gestione: Schede e esercizi» stanno dietro la
 * voce «Altro ›» in fondo (spostati, non rimossi) e il dialogo di
 * conferma giornata è unico e condiviso. La gestione schede e i
 * rilevamenti tecnici stanno fuori dal percorso palestra.
 * G3: AVVIA e «Cambia giornata» alla pari, stessa altezza dichiarata
 * in GymHomeLogic. G6: etichette dei quadrati con margine interno.
 */
@Composable
fun AllenamentoScreen(
    state: AllenamentoState,
    onBack: () -> Unit = {},
    onStartDay: (planId: String, dayPosition: Int) -> Unit = { _, _ -> },
    onResume: (sessionId: String) -> Unit = {},
    /** Lotto 823 (E75): TAP su seduta recente = dettaglio/analisi; pressione lunga = cancellazione (spec. Nicola 08:03 + 08:08). */
    onOpenSession: (sessionId: String) -> Unit = {},
    onDeleteSession: (sessionId: String) -> Unit = {},
    onEditPlans: () -> Unit = {},
    manualControl: it.evoluzione.evo4.ui.sessioni.ManualControlState? = null,
    sessionsView: it.evoluzione.evo4.ui.sessioni.SessionsViewState? = null,
    manualMessage: String? = null,
    onManualStart: (it.evoluzione.evo4.ui.sessioni.ManualSessionType) -> Unit = {},
    onManualStop: () -> Unit = {},
    manualSummary: it.evoluzione.evo4.ui.sessioni.MergedSession? = null,
    onDismissSummary: () -> Unit = {},
    monitorStatus: String? = null,
    monitorRunning: Boolean = false,
    onMonitorStart: () -> Unit = {},
    onMonitorStop: () -> Unit = {},
    /** Lotto 528: aperto da «Cambia programma» in Home = scelta giornata subito visibile. */
    startWithDayPicker: Boolean = false,
    /** Lotto 871 (K3/K4): tipo preselezionato dalle rotte distinte Dashboard (allenamento-cardio/pesi). */
    initialTipo: it.evoluzione.evo4.ui.sessioni.ManualSessionType = it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI,
    /** Lotto 914 (E96): avvio Cardio con la modalita' scelta nel dialogo modalita'. */
    onCardioStart: (it.evoluzione.evo4.ui.sessioni.CardioModeChoice) -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).pageEntryMotion().verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            // Lotto 991 (Coppia B · B2, pattern ℹ, superficie
            // InfoSurface.ALLENAMENTO): pannello chiuso di default;
            // lo stato del monitoraggio (monitorStatus, mai reso in
            // facciata) vive solo nel pannello.
            var showInfo by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Allenamento", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                InfoPanelButton(showInfo) { showInfo = !showInfo }
            }
            if (showInfo) {
                InfoPanelView(InfoPanelLogic.trainingPanelLines(monitorStatus, null))
            }
            // Lotto 729 (E40-b): le sezioni secondarie (altre giornate,
            // ultime sedute) stanno dietro «Altro ›» in fondo (la
            // gestione schede e' diretta sotto i quadrati, lotto 973):
            // in facciata restano solo ripresa, quadrati e proposta.
            var showMore by remember { mutableStateOf(false) }
            // Lotto 822 (E75, segnalazione Nicola 08:04): orologio da
            // 1 s SOLO con una sessione manuale attiva — la «durata
            // finora» deve AVANZARE (sul campo restava ferma al valore
            // della prima composizione: cardio 07:03 letto «0h26»
            // alle 08:30). manualActive nasconde la proposta PESI:
            // durante QUALSIASI seduta in corso un'altra giornata non
            // sta in facciata e AVVIA non risulta attivo.
            val manualActive = manualControl?.isActive == true
            var liveNowSec by remember { mutableStateOf(System.currentTimeMillis() / 1000) }
            androidx.compose.runtime.LaunchedEffect(manualActive) {
                if (manualActive) {
                    while (true) {
                        liveNowSec = System.currentTimeMillis() / 1000
                        kotlinx.coroutines.delay(1000)
                    }
                }
            }
            // Lotto 976 (scheda n. 30, E113): dialogo di conferma
            // cancellazione di una seduta ATTIVITA' registrata
            // (pressione lunga sulle righe recentActivity, stesso
            // schema del lotto 823 per le sedute Pesi).
            var pendingDeleteActivity by remember { mutableStateOf<RecentActivityRow?>(null) }
            pendingDeleteActivity?.let { row ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteActivity = null },
                    title = { Text("Cancellare questa seduta?") },
                    text = { Text("${row.title} · ${row.detailText} del ${row.dateText}. La cancellazione è definitiva.") },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingDeleteActivity = null
                            state.onDeleteActivity?.invoke(row.merged)
                        }) { Text("Cancella") }
                    },
                    dismissButton = { TextButton(onClick = { pendingDeleteActivity = null }) { Text("Annulla") } },
                )
            }
            // Lotto 823: dialogo di conferma cancellazione seduta
            // (pressione lunga sulle card recenti/bozze, come Storici).
            var pendingDeleteRow by remember { mutableStateOf<SessionRow?>(null) }
            pendingDeleteRow?.let { row ->
                AlertDialog(
                    onDismissRequest = { pendingDeleteRow = null },
                    title = { Text("Cancellare questa seduta?") },
                    text = { Text("${row.title} · ${row.progressText}. La cancellazione è definitiva.") },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingDeleteRow = null
                            onDeleteSession(row.session.id)
                        }) { Text("Cancella") }
                    },
                    dismissButton = { TextButton(onClick = { pendingDeleteRow = null }) { Text("Annulla") } },
                )
            }
            // Striscia «allenamento attivo»: solo con una seduta in
            // corso, toccabile per riprenderla (lotto 597 S1).
            val resumeId = resumeTargetId(state)
            if (resumeId != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt)
                        .clickable { onResume(resumeId) }
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text(state.header, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Tocca per riprendere", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                }
            }
            var selectedTipo by remember(initialTipo) { mutableStateOf(initialTipo) }
            // Lotto 871 (pacchetto K, K3/K4 — mockup 31-34): SELETTORE
            // A SEGMENTI Pesi/Cardio/Camminata in testa (TipoSelector, sostituisce i
            // tre quadrati grandi, R19 dichiarato in manifesto) e sotto
            // UNA scheda del tipo scelto. Il dialogo di conferma e la
            // scelta PESI libera/giornata restano gli stessi di prima.
            var pendingSquare by remember { mutableStateOf<it.evoluzione.evo4.ui.sessioni.ManualSessionType?>(null) }
            // Lotto 914 (E96): stato del dialogo modalita' Cardio.
            var cardioSelMode by remember { mutableStateOf(it.evoluzione.evo4.ui.sessioni.CardioStartMode.LIBERO) }
            var cardioTargetText by remember { mutableStateOf("") }
            var cardioModeError by remember { mutableStateOf<String?>(null) }
            val todayIso = remember { java.time.LocalDate.now().toString() }
            val donePesi = todayCompletedPesi(state, todayIso)
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                it.evoluzione.evo4.ui.sessioni.ManualSessionType.values().forEach { tipo ->
                    val selected = selectedTipo == tipo
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                            .background(if (selected) EvoTokens.Primary else EvoTokens.SurfaceAlt)
                            .clickable { selectedTipo = tipo }
                            .padding(vertical = GymHomeLogic.SQUARE_V_PADDING_DP.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    ) {
                        val icon = when (tipo) {
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI -> Icons.Filled.FitnessCenter
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO -> Icons.Filled.DirectionsRun
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.CAMMINATA -> Icons.Filled.DirectionsWalk
                        }
                        Icon(icon, contentDescription = tipo.name,
                            tint = if (selected) EvoTokens.OnPrimary else EvoTokens.Silver,
                            modifier = Modifier.size(GymHomeLogic.SQUARE_ICON_DP.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(when (tipo) {
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI -> "Pesi"
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO -> "Cardio"
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.CAMMINATA -> "Camminata"
                        }, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                            color = if (selected) EvoTokens.OnPrimary else EvoTokens.Silver,
                            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(horizontal = GymHomeLogic.SQUARE_LABEL_H_PADDING_DP.dp))
                    }
                }
            }
            // Lotto 973 (scheda n. 34): accesso DIRETTO alla gestione
            // schede — piccolo, subito sotto i tre quadrati, sempre
            // visibile (richiesta originaria di Nicola 2026-12-29
            // 11:39). Prima stava SOLO dentro «Tutti gli allenamenti»
            // espanso, in fondo alla pagina (lotto 729): SPOSTATO
            // qui, non duplicato (dichiarato nel manifesto, R19).
            Text("Gestione schede esercizi ›",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().clickable { onEditPlans() }.padding(vertical = 6.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            if (manualControl != null) {
                val liveLines = it.evoluzione.evo4.ui.sessioni.liveSessionLines(
                    manualControl, liveNowSec)
                if (manualControl.isActive) {
                    liveLines.forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary)
                    }
                }
                manualMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                }
                // Scheda del tipo scelto (mockup 31-33).
                when (selectedTipo) {
                    it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI -> {
                        if (donePesi != null && state.active == null) {
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                                    .clickable { onOpenSession(donePesi.session.id) }
                                    .padding(AppDensity.CARD_PADDING_DP.dp),
                            ) {
                                Text("Pesi · fatto oggi ✓", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                                pesiDoneRows(donePesi).forEach { line ->
                                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                                }
                                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                Text("Dettaglio ›", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                            }
                            // Avvio SECONDARIO a contorno (mockup 31):
                            // stesso flusso di scelta libera/giornata.
                            OutlinedButton(onClick = { pendingSquare = it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI },
                                modifier = Modifier.fillMaxWidth().height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                                Text("Avvia una nuova sessione Pesi", color = EvoTokens.Silver, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    else -> {
                        val isCardio = selectedTipo == it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO
                        val tipoNome = if (isCardio) "Cardio" else "Camminata"
                        val activeThis = manualControl.isActive && manualControl.activeType == selectedTipo
                        // Lotto 883 (K4): giornata dai dati Health di
                        // oggi — Cardio fatto se cardio_training_min>0;
                        // Camminata coi passi di oggi (nessun contatore
                        // minuti distinto alla fonte, I-DAT-04).
                        // Lotto 954 (C1, scheda n. 25): seduta Cardio di
                        // oggi dal registro sessioni — la scheda ha un tap
                        // PROPRIO (staccato da Avvia) che apre la sua
                        // analisi (stessa sede del lotto 908: onOpenActivity).
                        val todayCardioRow = if (isCardio) todayCardioActivity(state, todayIso) else null
                        val healthRows = if (isCardio) cardioDayLines(state.todayCardioMin, todayCardioRow) else camminataDayRows(state.todaySteps)
                        val doneHealth = isCardio && (cardioDoneToday(state.todayCardioMin) || todayCardioRow != null)
                        val lastRow = lastManualRowFor(
                            (sessionsView?.manualRows ?: emptyList()) + (sessionsView?.autoRows ?: emptyList()), selectedTipo)
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                                .then(if (todayCardioRow != null && !activeThis) Modifier.clickable {
                                    todayCardioRow?.let { r -> state.onOpenActivity?.invoke(r.merged) }
                                } else Modifier)
                                .padding(AppDensity.CARD_PADDING_DP.dp),
                        ) {
                            Text(when {
                                activeThis -> "$tipoNome · in corso"
                                doneHealth -> "$tipoNome · fatto oggi ✓"
                                healthRows.isNotEmpty() -> tipoNome
                                else -> "$tipoNome · non ancora oggi"
                            },
                                style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                                color = if (doneHealth) EvoTokens.Primary else EvoTokens.Silver, fontWeight = FontWeight.Bold)
                            if (!activeThis) {
                                healthRows.forEach { row ->
                                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                    Text(row, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                                }
                                if (!doneHealth) {
                                    lastRow?.let {
                                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                        Text("Ultima: $it", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                                    }
                                }
                            }
                            // Lotto 896 (scheda n. 12, E86): in sessione
                            // Cardio, battito live + zona dal BLE e la
                            // dichiarazione onesta su passi/velocita'
                            // (alla fonte solo a fine sessione).
                            if (activeThis && isCardio && state.cardioLiveLine != null) {
                                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                Text(state.cardioLiveLine!!, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                Text(it.evoluzione.evo4.ui.cardio.CardioLiveLogic.END_OF_SESSION_TEXT, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                            }
                            // Lotto 914 (E96): riga obiettivo della modalita'
                            // scelta all'avvio (per i km: fonte a fine sessione).
                            if (activeThis && isCardio) {
                                it.evoluzione.evo4.ui.sessioni.cardioModeActiveLine(manualControl.activeCardio)?.let { modeLine ->
                                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                                    Text(modeLine, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                                }
                            }
                            Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                            if (activeThis) {
                                Button(onClick = { onManualStop() },
                                    modifier = Modifier.fillMaxWidth().height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                                    Text("Ferma", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            } else if (doneHealth) {
                                // Fatto oggi dai dati Health: avvio
                                // SECONDARIO a contorno (pattern Pesi).
                                OutlinedButton(onClick = { pendingSquare = selectedTipo },
                                    modifier = Modifier.fillMaxWidth().height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                                    Text("Avvia una nuova sessione $tipoNome", color = EvoTokens.Silver, maxLines = 1, softWrap = false)
                                }
                            } else {
                                // Avvio PRIMARIO pieno (mockup 33): apre
                                // il dialogo di conferma esistente; con
                                // un'altra sessione attiva il dialogo
                                // dichiara il blocco (stesso esito).
                                Button(onClick = { pendingSquare = selectedTipo },
                                    modifier = Modifier.fillMaxWidth().height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                                    Text("Avvia ${tipoNome.lowercase()}", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                    }
                }
                pendingSquare?.let { tapped ->
                    val action = it.evoluzione.evo4.ui.sessioni.squareTapAction(manualControl, tapped)
                    // Lotto 914 (E96, scheda n. 18): l'avvio CARDIO libero da
                    // blocchi chiede la MODALITA' (Minuti / Chilometri /
                    // Intensita' predisposta / Libero) invece della conferma
                    // generica; gli altri tipi e i blocchi restano come prima.
                    if (tapped == it.evoluzione.evo4.ui.sessioni.ManualSessionType.CARDIO &&
                        action == it.evoluzione.evo4.ui.sessioni.SquareTapAction.CONFIRM_START) {
                        AlertDialog(
                            onDismissRequest = { pendingSquare = null },
                            title = { Text("Avvia CARDIO — scegli la modalità") },
                            text = {
                                Column {
                                    it.evoluzione.evo4.ui.sessioni.cardioModeOptions().forEach { opt ->
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .clickable(enabled = opt.startable) {
                                                    cardioSelMode = opt.mode; cardioModeError = null
                                                }
                                                .padding(vertical = 8.dp),
                                        ) {
                                            Text(
                                                (if (cardioSelMode == opt.mode && opt.startable) "● " else "○ ") + opt.label,
                                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                                color = if (opt.startable) EvoTokens.Primary else EvoTokens.SilverDim,
                                                fontWeight = FontWeight.Bold)
                                            Text(opt.detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                                color = EvoTokens.SilverDim)
                                        }
                                    }
                                    if (cardioSelMode == it.evoluzione.evo4.ui.sessioni.CardioStartMode.MINUTI ||
                                        cardioSelMode == it.evoluzione.evo4.ui.sessioni.CardioStartMode.CHILOMETRI) {
                                        OutlinedTextField(
                                            value = cardioTargetText,
                                            onValueChange = { cardioTargetText = it; cardioModeError = null },
                                            label = { Text(if (cardioSelMode == it.evoluzione.evo4.ui.sessioni.CardioStartMode.MINUTI) "Minuti obiettivo" else "Chilometri obiettivo") },
                                            singleLine = true, modifier = Modifier.fillMaxWidth())
                                    }
                                    cardioModeError?.let {
                                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val (choice, reason) = it.evoluzione.evo4.ui.sessioni.validateCardioChoice(cardioSelMode, cardioTargetText)
                                    if (choice != null) {
                                        pendingSquare = null; cardioTargetText = ""; cardioModeError = null
                                        onCardioStart(choice)
                                    } else {
                                        cardioModeError = reason
                                    }
                                }) { Text("Avvia cardio") }
                            },
                            dismissButton = { TextButton(onClick = { pendingSquare = null }) { Text("Annulla") } },
                        )
                        return@let
                    }
                    // Lotto 535: al tap su PESI senza sessione attiva, UN
                    // UNICO punto di scelta: libera o giornata di scheda.
                    if (tapped == it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI &&
                        action == it.evoluzione.evo4.ui.sessioni.SquareTapAction.CONFIRM_START &&
                        it.evoluzione.evo4.ui.allenamento.PesiStartChoiceLogic.hasPlanChoice(state.pesiStartOptions)) {
                        AlertDialog(
                            onDismissRequest = { pendingSquare = null },
                            title = { Text("Avvia PESI — scegli") },
                            text = {
                                Column {
                                    state.pesiStartOptions.forEach { opt ->
                                        Column(
                                            Modifier.fillMaxWidth().clickable {
                                                pendingSquare = null
                                                when (opt.kind) {
                                                    it.evoluzione.evo4.ui.allenamento.PesiStartKind.MANUAL ->
                                                        onManualStart(it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI)
                                                    it.evoluzione.evo4.ui.allenamento.PesiStartKind.PLAN_DAY ->
                                                        onStartDay(opt.planId!!, opt.dayPosition!!)
                                                }
                                            }.padding(vertical = 8.dp),
                                        ) {
                                            Text(opt.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                                color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                                            Text(opt.detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                                color = EvoTokens.SilverDim)
                                        }
                                    }
                                }
                            },
                            confirmButton = {},
                            dismissButton = { TextButton(onClick = { pendingSquare = null }) { Text("Annulla") } },
                        )
                        return@let
                    }
                    AlertDialog(
                        onDismissRequest = { pendingSquare = null },
                        title = { Text("Sessione manuale") },
                        text = { Text(it.evoluzione.evo4.ui.sessioni.squareConfirmText(action, tapped, manualControl)) },
                        confirmButton = {
                            TextButton(onClick = {
                                pendingSquare = null
                                when (action) {
                                    it.evoluzione.evo4.ui.sessioni.SquareTapAction.CONFIRM_START -> onManualStart(tapped)
                                    it.evoluzione.evo4.ui.sessioni.SquareTapAction.CONFIRM_STOP -> onManualStop()
                                    it.evoluzione.evo4.ui.sessioni.SquareTapAction.BLOCKED_OTHER_ACTIVE -> Unit
                                }
                            }) { Text(if (action == it.evoluzione.evo4.ui.sessioni.SquareTapAction.BLOCKED_OTHER_ACTIVE) "OK" else "Conferma") }
                        },
                        dismissButton = {
                            if (action != it.evoluzione.evo4.ui.sessioni.SquareTapAction.BLOCKED_OTHER_ACTIVE) {
                                TextButton(onClick = { pendingSquare = null }) { Text("Annulla") }
                            }
                        },
                    )
                }
                manualSummary?.let { merged ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt).padding(AppDensity.CARD_PADDING_DP.dp),
                    ) {
                        Text("Riepilogo sessione", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        it.evoluzione.evo4.ui.sessioni.summaryLines(merged).forEach { line ->
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                        }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Chiudi riepilogo", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                            fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onDismissSummary() })
                    }
                }
            }
            // Lotto 822 (E75): con una sessione MANUALE attiva la card
            // proposta non viene resa (spec. Nicola 08:04); con seduta
            // palestra attiva resta il blocco E54 (AVVIA disabilitato).
            (if (manualActive || selectedTipo != it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI ||
                todayCompletedPesi(state, java.time.LocalDate.now().toString()) != null) null else state.theoretical)?.let { theo ->
                // Card PROPOSTA unica (mockup 14): giornata a rotazione
                // della scheda attiva, AVVIA grande e «Cambia giornata»
                // alla pari (G3: stessa altezza, testo su una riga).
                var chosenPosition by remember(theo.planId, theo.proposed.position) { mutableStateOf<Int?>(null) }
                var showDayPicker by remember(theo.planId) { mutableStateOf(startWithDayPicker) }
                // Lotto 729 (E40-b): UN solo stato di conferma giornata,
                // condiviso da proposta e altre giornate (prima erano
                // due dialoghi identici: confirmStart + confirmOther).
                var confirmDay by remember(theo.planId) { mutableStateOf<it.evoluzione.evo4.data.model.PlanDayRecord?>(null) }
                val effectiveDay = theo.dayChoices.firstOrNull { it.position == chosenPosition } ?: theo.proposed
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(EvoTokens.HeroBg)
                        .border(1.dp, EvoTokens.Primary, RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text(GymHomeLogic.proposalLabel(theo.planName),
                        style = MaterialTheme.typography.labelMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(effectiveDay.label, style = MaterialTheme.typography.titleLarge.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(GymHomeLogic.proposalDetail(effectiveDay),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    if (effectiveDay.position != theo.proposed.position) {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Giornata scelta da te (proposta: ${theo.proposed.label})",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary)
                    }
                    // Lotto 782 (E54, C.3): con seduta in corso la
                    // primaria e' «Riprendi» — AVVIA resta visibile ma
                    // disabilitato, con la nota di blocco.
                    val proposalBlocked = GymHomeLogic.proposalBlockedByActive(state)
                    if (proposalBlocked) {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(GymHomeLogic.proposalBlockedText(state),
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary)
                    }
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                        Button(onClick = { confirmDay = effectiveDay }, enabled = !proposalBlocked,
                            modifier = Modifier.weight(1f).height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                            Text("▶ AVVIA", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(onClick = { showDayPicker = !showDayPicker },
                            modifier = Modifier.weight(1f).height(GymHomeLogic.PROPOSAL_BUTTON_HEIGHT_DP.dp)) {
                            Text("Cambia giornata", color = EvoTokens.Silver, maxLines = 1, softWrap = false)
                        }
                    }
                    if (showDayPicker) {
                        theo.dayChoices.forEach { choice ->
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Text(
                                (if (choice.position == effectiveDay.position) "● " else "○ ") + choice.label,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                color = if (choice.position == effectiveDay.position) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.fillMaxWidth().clickable {
                                    chosenPosition = choice.position
                                    showDayPicker = false
                                }.padding(vertical = 6.dp),
                            )
                        }
                    }
                }
                // Lotto 729 (E40-b): LE ALTRE GIORNATE dietro «Altro ›»
                // (showMore, in fondo alla pagina): righe compatte,
                // tocco = conferma di avvio di quella giornata.
                val others = GymHomeLogic.otherDays(state)
                if (showMore && others.isNotEmpty()) {
                    Text("LE ALTRE GIORNATE", style = MaterialTheme.typography.labelMedium, color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface),
                    ) {
                        others.forEachIndexed { idx, day ->
                            if (idx > 0) Divider(color = EvoTokens.Divider)
                            Row(
                                Modifier.fillMaxWidth().then(
                                    if (GymHomeLogic.proposalBlockedByActive(state)) Modifier else Modifier.clickable { confirmDay = day })
                                    .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column {
                                    Text(day.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                                    Text(GymHomeLogic.otherDayDetail(day), style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                        color = EvoTokens.SilverDim)
                                }
                                Text("›", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                // Lotto 729 (E40-b): UNICO dialogo di conferma giornata,
                // per la proposta (AVVIA) e per le altre giornate.
                confirmDay?.let { day ->
                    AlertDialog(
                        onDismissRequest = { confirmDay = null },
                        title = { Text("Iniziare la giornata?") },
                        text = { Text("${day.label} — ${theo.planName}. La seduta viene registrata su questa giornata.") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmDay = null
                                onStartDay(theo.planId, day.position)
                            }) { Text("Conferma") }
                        },
                        dismissButton = { TextButton(onClick = { confirmDay = null }) { Text("Annulla") } },
                    )
                }
            }
            // Riga monitoraggio COMPATTA (mockup 14): LED + stato in una
            // parola + azione; i dettagli tecnici vivono in Evoluzione.
            if (sessionsView != null) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(GymHomeLogic.MONITOR_LED_DP.dp).clip(CircleShape)
                        .background(if (monitorRunning) EvoTokens.Primary else EvoTokens.Danger))
                    Text(GymHomeLogic.monitorRowText(monitorRunning),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    Spacer(Modifier.weight(1f))
                    Text(if (monitorRunning) "Ferma" else "Avvia",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { if (monitorRunning) onMonitorStop() else onMonitorStart() })
                }
            }
            // Lotto 985 (E123): verdetto della riconciliazione server
            // SEMPRE raggiungibile — blocco proprio in facciata, reso
            // quando esistono righe server per le sessioni del registro,
            // senza condizioni su tipo selezionato o «fatto oggi» (la
            // riga «Ultima:» della card tipo resta, ma e' gated).
            sessionsView?.verdictRows?.takeIf { it.isNotEmpty() }?.let { verdictRows ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Verdetto riconciliazione", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    verdictRows.forEach { row ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(row, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                }
            }
            // Lotto 988 (Serie 2 Coppia A A1, R11): vista «Sessioni
            // riconciliate» — TUTTE le righe session_matches, anche le
            // autonome Fitbit che il blocco 985 esclude; blocco reso
            // SEMPRE: senza righe server mostra lo stato vuoto
            // dichiarato (reconciledEmptyText), mai valori di ripiego.
            sessionsView?.let { sv ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Sessioni riconciliate", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    if (sv.reconciledRows.isNotEmpty()) {
                        sv.reconciledRows.forEach { row ->
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Text(row, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                        }
                    } else {
                        sv.reconciledEmptyText?.let { emptyText ->
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Text(emptyText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                        }
                    }
                }
            }
            state.emptyText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
            state.resumableDrafts.forEach { row ->
                SessionCard(row, "BOZZA — tocca per riprendere", EvoTokens.Silver,
                    onClick = { onResume(row.session.id) },
                    onLongClick = { pendingDeleteRow = row })
            }
            // Senza scheda attiva con giornate (nessuna proposta): le
            // schede restano avviabili da qui, nulla va perso. Lotto
            // 822: NON rese con una seduta (palestra o manuale) in
            // corso — un avvio concorrente non sta in facciata.
            if (state.theoretical == null && state.active == null && !manualActive) {
                state.plans.forEach { planRow ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    ) {
                        Text(planRow.plan.name + if (planRow.plan.isActive) " · attiva" else "",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        planRow.days.forEach { day ->
                            Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                            Column(Modifier.fillMaxWidth().clickable { onStartDay(day.planId, day.day.position) }) {
                                Text("${day.day.label} — avvia", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                                Text(day.summary, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                            }
                        }
                        if (planRow.days.isEmpty()) {
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Text("Nessuna giornata definita", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                        }
                    }
                }
            }
            // Lotto 729 (E40-b): «Ultime sedute» dietro «Altro ›».
            // Lotto 908 (E93): la sezione compare anche con sole sedute
            // Cardio/Camminata del canale sessioni; le loro righe sono
            // distinte e il tap apre la LORO analisi (riepilogo esistente).
            // Lotto 974 (scheda n. 33): il riepilogo «Ultime sedute»
            // segue il tipo selezionato — in Pesi solo le sedute
            // Pesi, in Cardio solo le Cardio, in Camminata solo le
            // Camminata. Lotto 986 (E111/T6-46): la separazione per
            // tipo e' ora un FILTRO sulla derivazione UNICA
            // recentUnifiedRows (ordine per istante di fine reale,
            // un solo tetto complessivo): non piu' due liste rese
            // in blocco (funzioni pure in AllenamentoLogic).
            val recentUnifiedTipo = recentUnifiedForTipo(
                recentUnifiedRows(state.recentCompleted, state.recentActivity), selectedTipo)
            if (showMore && recentUnifiedTipo.isNotEmpty()) {
                Text("Ultime sedute", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                recentUnifiedTipo.forEach { row ->
                    val pesiRow = row.pesi
                    val activityRow = row.activity
                    if (pesiRow != null) {
                        SessionCard(pesiRow, pesiRow.session.sessionDate, EvoTokens.Silver,
                            onClick = { onOpenSession(pesiRow.session.id) },
                            onLongClick = { pendingDeleteRow = pesiRow })
                    } else if (activityRow != null) {
                        RecentActivityCard(activityRow,
                            onClick = { state.onOpenActivity?.invoke(activityRow.merged) },
                            onLongClick = { pendingDeleteActivity = activityRow })
                    }
                }
            }
            // Lotto 729 (E40-b): UNA voce «Altro ›» in fondo apre le
            // sezioni secondarie (altre giornate, ultime sedute,
            // gestione schede, che dal lotto 973 sta in accesso
            // diretto sotto i quadrati); «Nascondi ‹» le richiude.
            Text(if (showMore) "Nascondi ‹" else "Tutti gli allenamenti ›",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().clickable { showMore = !showMore }.padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            // Lotto 973 (scheda n. 34): la voce «Gestione schede»
            // NON sta piu' qui dentro l'espanso — e' SPOSTATA in
            // accesso diretto sotto i tre quadrati (v. sopra).
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun SessionCard(row: SessionRow, label: String, accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    // Lotto 823 (E75/T6-26): tap = apri, pressione lunga = chiedi
    // cancellazione, con indication di feedback durante la pressione.
    val interaction = remember(row.session.id) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .then(
                if (onLongClick != null) Modifier.combinedClickable(
                    interactionSource = interaction,
                    indication = androidx.compose.foundation.LocalIndication.current,
                    onClick = onClick, onLongClick = onLongClick)
                else Modifier.clickable { onClick() })
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(row.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            Text(row.progressText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
        row.volumeText?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
        }
    }
}

/**
 * Lotto 976 (scheda n. 30, E113): riga di una seduta ATTIVITA'
 * registrata in «Ultime sedute» — composable privato dedicato
 * (schema lotto 824: la schermata non cresce). Tap = analisi della
 * seduta (invariato); pressione lunga con feedback (indication) =
 * chiedi cancellazione, come le card Pesi del lotto 823.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun RecentActivityCard(row: RecentActivityRow, onClick: () -> Unit, onLongClick: () -> Unit) {
    val interaction = remember(row.merged.startSec, row.merged.endSec) {
        androidx.compose.foundation.interaction.MutableInteractionSource() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .combinedClickable(
                interactionSource = interaction,
                indication = androidx.compose.foundation.LocalIndication.current,
                onClick = onClick, onLongClick = onLongClick)
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text(row.dateText, style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(row.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            Text(row.detailText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
    }
}
