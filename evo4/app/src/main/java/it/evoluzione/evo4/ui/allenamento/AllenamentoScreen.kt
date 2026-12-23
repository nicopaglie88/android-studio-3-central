package it.evoluzione.evo4.ui.allenamento

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
    monitorStatus: String? = null,
    monitorRunning: Boolean = false,
    onMonitorStart: () -> Unit = {},
    onMonitorStop: () -> Unit = {},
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
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.header, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
            }
            if (manualControl != null && sessionsView != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Sessione manuale", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    if (manualControl.isActive) {
                        Text("In corso: ${manualControl.activeType} — tocca STOP per chiudere e confrontare con l'automatica",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("STOP", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                            fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onManualStop() })
                    } else {
                        // Passo 407: azioni impilate, una per riga intera —
                        // in riga «Avvia CAMMINATA» si spezzava su due righe.
                        Column(verticalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                            it.evoluzione.evo4.ui.sessioni.ManualSessionType.values().forEach { t ->
                                Text("Avvia $t", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
                                    modifier = Modifier.clickable { onManualStart(t) })
                            }
                        }
                    }
                    manualMessage?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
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
