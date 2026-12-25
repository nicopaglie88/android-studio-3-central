package it.evoluzione.evo4.ui.allenamento

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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

/**
 * Sezione Allenamento: seduta in corso, bozze da riprendere, schede con le
 * giornate avviabili al tocco, ultime sedute completate. Solo rendering:
 * testi/stati da AllenamentoLogic (verificata su host), token SPEC-HOME.
 * L'avvio giornata passa da [onStartDay] (ViewModel -> Room, seduta ACTIVE).
 * Densita' (passo 223): spaziature e testi da AppDensity, stessa griglia
 * di Home (194), Altro (198), Account (202), Dettaglio (205), Sicurezza
 * (208), Storici (211), Allegati (214), Seduta (217), Misura (220) e
 * Diagnostica (222).
 */
@Composable
fun AllenamentoScreen(
    state: AllenamentoState,
    onBack: () -> Unit = {},
    onStartDay: (planId: String, dayPosition: Int) -> Unit = { _, _ -> },
    onResume: (sessionId: String) -> Unit = {},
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
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text("Allenamento", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text("Gestisci schede ›", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onEditPlans() })
            // Lotto 597 (S1): con una seduta in corso, intestazione e
            // «Prossima azione» sono TOCCABILI e la riprendono (prima
            // erano testo morto; l'unica ripresa era la card in fondo).
            val resumeId = resumeTargetId(state)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt)
                    .then(if (resumeId != null) Modifier.clickable { onResume(resumeId) } else Modifier)
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.header, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
                if (resumeId != null) {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Tocca per riprendere", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                }
            }
            // Lotto 583: card «Prossima azione» spostata qui dalla Home.
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .then(if (resumeId != null) Modifier.clickable { onResume(resumeId) } else Modifier)
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("PROSSIMA AZIONE", style = MaterialTheme.typography.labelMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(nextActionText(state), style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            state.theoretical?.let { theo ->
                // Lotto 528 (Nicola 2026-12-24 23:41): SCHEDA TEORICA
                // della giornata proposta — anteprima di sola lettura;
                // «Cambia giornata» mostra le altre giornate della
                // scheda attiva e la scelta vale per questa data;
                // l'avvio parte solo dopo la conferma e registra la
                // seduta sulla giornata SCELTA (ViewModel, nota di
                // scelta nella seduta se diversa dalla proposta).
                var chosenPosition by remember(theo.planId, theo.proposed.position) { mutableStateOf<Int?>(null) }
                var showDayPicker by remember(theo.planId) { mutableStateOf(startWithDayPicker) }
                var confirmStart by remember(theo.planId) { mutableStateOf(false) }
                val effectiveDay = theo.dayChoices.firstOrNull { it.position == chosenPosition } ?: theo.proposed
                val effectiveLines = it.evoluzione.evo4.ui.allenamento.PlanDayChoiceLogic.theoreticalLines(effectiveDay)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("SCHEDA TEORICA — ${effectiveDay.label}", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("${theo.planName} · ${it.evoluzione.evo4.ui.allenamento.PlanDayChoiceLogic.theoreticalSummary(effectiveDay)}",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    if (effectiveDay.position != theo.proposed.position) {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Giornata scelta da te (proposta: ${theo.proposed.label})",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary)
                    }
                    effectiveLines.forEach { line ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    }
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                        Button(onClick = { confirmStart = true }) { Text("Inizia questa giornata", fontWeight = FontWeight.Bold) }
                        OutlinedButton(onClick = { showDayPicker = !showDayPicker }) { Text("Cambia giornata", color = EvoTokens.Silver) }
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
                if (confirmStart) {
                    AlertDialog(
                        onDismissRequest = { confirmStart = false },
                        title = { Text("Iniziare la giornata?") },
                        text = { Text("${effectiveDay.label} — ${theo.planName}. La seduta viene registrata su questa giornata.") },
                        confirmButton = {
                            TextButton(onClick = {
                                confirmStart = false
                                onStartDay(theo.planId, effectiveDay.position)
                            }) { Text("Conferma") }
                        },
                        dismissButton = { TextButton(onClick = { confirmStart = false }) { Text("Annulla") } },
                    )
                }
            }
            if (manualControl != null && sessionsView != null) {
                // Lotto 494 (pacchetto 2026-12-24 17:36, punto B): TRE
                // QUADRATI con icona e scritta, titolo centrato; un tap
                // chiede conferma e avvia, tap sullo stesso quadrato a
                // sessione attiva chiede conferma e termina; sotto, i
                // dati di registrazione in corso; a fine sessione il
                // riquadro di riepilogo che chiude solo Nicola.
                var pendingSquare by remember { mutableStateOf<it.evoluzione.evo4.ui.sessioni.ManualSessionType?>(null) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Sessione manuale", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                        it.evoluzione.evo4.ui.sessioni.manualSquares().forEach { square ->
                            val isActiveSquare = manualControl.isActive && manualControl.activeType == square.type
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                                    .background(if (isActiveSquare) EvoTokens.Primary else EvoTokens.SurfaceAlt)
                                    .clickable { pendingSquare = square.type }
                                    .padding(vertical = 14.dp),
                                horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                            ) {
                                val icon = when (square.iconKey) {
                                    "FitnessCenter" -> Icons.Filled.FitnessCenter
                                    "DirectionsRun" -> Icons.Filled.DirectionsRun
                                    else -> Icons.Filled.DirectionsWalk
                                }
                                Icon(icon, contentDescription = square.label,
                                    tint = if (isActiveSquare) EvoTokens.OnPrimary else EvoTokens.Silver,
                                    modifier = Modifier.size(36.dp))
                                Spacer(Modifier.height(6.dp))
                                Text(square.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                    color = if (isActiveSquare) EvoTokens.OnPrimary else EvoTokens.Silver,
                                    fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                    val liveLines = it.evoluzione.evo4.ui.sessioni.liveSessionLines(
                        manualControl, System.currentTimeMillis() / 1000)
                    liveLines.forEach { line ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary)
                    }
                    manualMessage?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                }
                pendingSquare?.let { tapped ->
                    val action = it.evoluzione.evo4.ui.sessioni.squareTapAction(manualControl, tapped)
                    // Lotto 535 (Nicola, collaudo palestra 837): al tap su
                    // PESI senza sessione attiva, UN UNICO punto di scelta:
                    // sessione libera oppure giornata della scheda attiva.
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
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Rilevamenti", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(sessionsView.monitoringNote, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    monitorStatus?.let { st ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(st, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        if (monitorRunning) {
                            Text("Ferma monitoraggio", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onMonitorStop() })
                        } else {
                            Text("Avvia monitoraggio", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onMonitorStart() })
                        }
                    }
                    sessionsView.emptyText?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Silver)
                    }
                    (sessionsView.manualRows + sessionsView.autoRows + sessionsView.discardedRows).forEach { row ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(row, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Silver)
                    }
                }
            }
            state.emptyText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
            state.active?.let { row ->
                SessionCard(row, "IN CORSO — tocca per riprendere", EvoTokens.Primary) { onResume(row.session.id) }
            }
            state.resumableDrafts.forEach { row ->
                SessionCard(row, "BOZZA — tocca per riprendere", EvoTokens.Silver) { onResume(row.session.id) }
            }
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
            if (state.recentCompleted.isNotEmpty()) {
                Text("Ultime sedute", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                state.recentCompleted.forEach { row -> SessionCard(row, row.session.sessionDate, EvoTokens.Silver) {} }
            }
        }
    }
}

@Composable
private fun SessionCard(row: SessionRow, label: String, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .clickable { onClick() }.padding(AppDensity.CARD_PADDING_DP.dp),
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
