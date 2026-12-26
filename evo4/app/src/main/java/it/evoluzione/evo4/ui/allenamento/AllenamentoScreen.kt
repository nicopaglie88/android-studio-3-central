package it.evoluzione.evo4.ui.allenamento

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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

/**
 * Pagina Allenamento «Palestra» (lotto 607, disegno approvato da Nicola
 * il 2026-12-26, mockup 14): intestazione minima (+ striscia seduta in
 * corso se attiva), TRE QUADRATI grandi subito in cima, card PROPOSTA
 * unica a rotazione (G7: mai «Oggi» con un altro nome-giorno), lista
 * compatta «Le altre giornate», riga monitoraggio compatta (LED + una
 * parola), in fondo «Gestione: Schede e esercizi». La gestione schede
 * e i rilevamenti tecnici stanno fuori dal percorso palestra.
 * G3: AVVIA e «Cambia giornata» alla pari, stessa altezza dichiarata
 * in GymHomeLogic. G6: etichette dei quadrati con margine interno.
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
            if (manualControl != null) {
                // TRE QUADRATI GRANDI SUBITO (mockup 14): PESI · CARDIO ·
                // CAMMINATA senza card contenitore ne' titolo sopra.
                var pendingSquare by remember { mutableStateOf<it.evoluzione.evo4.ui.sessioni.ManualSessionType?>(null) }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                    it.evoluzione.evo4.ui.sessioni.manualSquares().forEach { square ->
                        val isActiveSquare = manualControl.isActive && manualControl.activeType == square.type
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                                .background(if (isActiveSquare) EvoTokens.Primary else EvoTokens.SurfaceAlt)
                                .then(if (square.type == it.evoluzione.evo4.ui.sessioni.ManualSessionType.PESI && !isActiveSquare)
                                    Modifier.border(1.dp, EvoTokens.Primary, RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)) else Modifier)
                                .clickable { pendingSquare = square.type }
                                .padding(vertical = 16.dp),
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
                            // G6: margine interno dichiarato — l'etichetta
                            // (CAMMINATA) non tocca mai i bordi del quadrato.
                            Text(square.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                color = if (isActiveSquare) EvoTokens.OnPrimary else EvoTokens.Silver,
                                fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                                modifier = Modifier.padding(horizontal = GymHomeLogic.SQUARE_LABEL_H_PADDING_DP.dp))
                        }
                    }
                }
                val liveLines = it.evoluzione.evo4.ui.sessioni.liveSessionLines(
                    manualControl, System.currentTimeMillis() / 1000)
                liveLines.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary)
                }
                manualMessage?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                }
                pendingSquare?.let { tapped ->
                    val action = it.evoluzione.evo4.ui.sessioni.squareTapAction(manualControl, tapped)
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
            state.theoretical?.let { theo ->
                // Card PROPOSTA unica (mockup 14): giornata a rotazione
                // della scheda attiva, AVVIA grande e «Cambia giornata»
                // alla pari (G3: stessa altezza, testo su una riga).
                var chosenPosition by remember(theo.planId, theo.proposed.position) { mutableStateOf<Int?>(null) }
                var showDayPicker by remember(theo.planId) { mutableStateOf(startWithDayPicker) }
                var confirmStart by remember(theo.planId) { mutableStateOf(false) }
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
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                        Button(onClick = { confirmStart = true },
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
                // LE ALTRE GIORNATE: righe compatte, tocco = scelta +
                // conferma di avvio di quella giornata.
                val others = GymHomeLogic.otherDays(state)
                if (others.isNotEmpty()) {
                    var confirmOther by remember(theo.planId) { mutableStateOf<it.evoluzione.evo4.data.model.PlanDayRecord?>(null) }
                    Text("LE ALTRE GIORNATE", style = MaterialTheme.typography.labelMedium, color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface),
                    ) {
                        others.forEachIndexed { idx, day ->
                            if (idx > 0) Divider(color = EvoTokens.Divider)
                            Row(
                                Modifier.fillMaxWidth().clickable { confirmOther = day }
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
                    confirmOther?.let { day ->
                        AlertDialog(
                            onDismissRequest = { confirmOther = null },
                            title = { Text("Iniziare la giornata?") },
                            text = { Text("${day.label} — ${theo.planName}. La seduta viene registrata su questa giornata.") },
                            confirmButton = {
                                TextButton(onClick = {
                                    confirmOther = null
                                    onStartDay(theo.planId, day.position)
                                }) { Text("Conferma") }
                            },
                            dismissButton = { TextButton(onClick = { confirmOther = null }) { Text("Annulla") } },
                        )
                    }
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
            state.emptyText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
            state.resumableDrafts.forEach { row ->
                SessionCard(row, "BOZZA — tocca per riprendere", EvoTokens.Silver) { onResume(row.session.id) }
            }
            // Senza scheda attiva con giornate (nessuna proposta): le
            // schede restano avviabili da qui, nulla va perso.
            if (state.theoretical == null) {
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
            if (state.recentCompleted.isNotEmpty()) {
                Text("Ultime sedute", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                state.recentCompleted.forEach { row -> SessionCard(row, row.session.sessionDate, EvoTokens.Silver) {} }
            }
            // In fondo, piccola: la gestione esce dal percorso palestra.
            Text("Gestione: Schede e esercizi ›",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth().clickable { onEditPlans() }.padding(vertical = 10.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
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
