package it.evoluzione.evo4.ui.prove

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Piano di collaudo» (passo 346, fronte 4): piano fisso
 * dichiarato per le sole 6 voci INC da collaudare su dispositivo
 * (INC-01/03/04/09/10 e parte INC-12) con prerequisiti, passi e
 * criteri, piu' la PRONTEZZA DICHIARATA dai soli prerequisiti
 * dichiarati qui. La prontezza NON e' un collaudo: voci collaudate
 * sempre 0 in questa schermata, e nessuna voce e' eseguibile nei
 * run automatici (Samsung personale solo per collaudi concordati).
 */
@Composable
fun DeviceTestPlanScreen(
    state: DeviceTestReadinessUiState,
    onBack: () -> Unit = {},
    onAddPrerequisite: (String, String) -> Unit = { _, _ -> },
    onRemovePrerequisite: (String, String) -> Unit = { _, _ -> },
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Piano di collaudo", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Il piano e' DICHIARATO in codice e i prerequisiti sono solo DICHIARATI qui e salvati " +
                        "in locale su questo dispositivo. Una voce pronta NON e' collaudata: il collaudo " +
                        "e' l'esecuzione reale dei passi sul dispositivo concordato, mai nei run automatici.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
                state.session?.let { session ->
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(session.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
            }
            state.plan.forEach { plan ->
                val itemReadiness = state.readiness.items.firstOrNull { it.itemId == plan.itemId }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("${plan.itemId} · ${plan.title}", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Area: ${plan.area}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    itemReadiness?.let { r ->
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                    state.session?.items?.firstOrNull { it.itemId == plan.itemId }?.let { itemSession ->
                        Text(itemSession.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                    Text("Passi (in ordine):", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    plan.steps.forEachIndexed { idx, step ->
                        Text("${idx + 1}. $step", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Criteri di superamento:", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    plan.passCriteria.forEach { criterion ->
                        Text("· $criterion", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Tipi prova richiesti: ${plan.requiredEvidenceKindIds.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Text(plan.automaticRunBlockReason, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Prerequisiti:", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    plan.prerequisiteIds.forEach { prereq ->
                        val isDeclared = itemReadiness?.declaredPrerequisites?.contains(prereq) == true
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                            Text(if (isDeclared) "$prereq: DICHIARATO" else "$prereq: non dichiarato",
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                            if (isDeclared) {
                                Button(onClick = { onRemovePrerequisite(plan.itemId, prereq) }) { Text("Rimuovi") }
                            } else {
                                Button(onClick = { onAddPrerequisite(plan.itemId, prereq) }) { Text("Dichiara") }
                            }
                        }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                }
            }
        }
    }
}
