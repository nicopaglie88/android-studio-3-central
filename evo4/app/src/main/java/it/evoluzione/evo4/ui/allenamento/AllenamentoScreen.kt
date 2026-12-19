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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione Allenamento: seduta in corso, bozze da riprendere, schede con le
 * giornate avviabili al tocco, ultime sedute completate. Solo rendering:
 * testi/stati da AllenamentoLogic (verificata su host), token SPEC-HOME.
 * L'avvio giornata passa da [onStartDay] (ViewModel -> Room, seduta ACTIVE).
 */
@Composable
fun AllenamentoScreen(
    state: AllenamentoState,
    onBack: () -> Unit = {},
    onStartDay: (planId: String, dayPosition: Int) -> Unit = { _, _ -> },
    onResume: (sessionId: String) -> Unit = {},
    onEditPlans: () -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text("Allenamento", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text("Gestisci schede ›", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onEditPlans() })
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.SurfaceAlt).padding(18.dp),
            ) {
                Text(state.header, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
            }
            state.emptyText?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            state.active?.let { row ->
                SessionCard(row, "IN CORSO — tocca per riprendere", EvoTokens.Primary) { onResume(row.session.id) }
            }
            state.resumableDrafts.forEach { row ->
                SessionCard(row, "BOZZA — tocca per riprendere", EvoTokens.Silver) { onResume(row.session.id) }
            }
            state.plans.forEach { planRow ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Text(planRow.plan.name + if (planRow.plan.isActive) " · attiva" else "",
                        style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    planRow.days.forEach { day ->
                        Spacer(Modifier.height(10.dp))
                        Column(Modifier.fillMaxWidth().clickable { onStartDay(day.planId, day.day.position) }) {
                            Text("${day.day.label} — avvia", style = MaterialTheme.typography.bodyMedium,
                                color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                            Text(day.summary, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                    }
                    if (planRow.days.isEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Text("Nessuna giornata definita", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
            }
            if (state.recentCompleted.isNotEmpty()) {
                Text("Ultime sedute", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                state.recentCompleted.forEach { row -> SessionCard(row, row.session.sessionDate, EvoTokens.Silver) {} }
            }
        }
    }
}

@Composable
private fun SessionCard(row: SessionRow, label: String, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface)
            .clickable { onClick() }.padding(18.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = accent, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(row.title, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            Text(row.progressText, style = MaterialTheme.typography.bodyMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
        row.volumeText?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
    }
}
