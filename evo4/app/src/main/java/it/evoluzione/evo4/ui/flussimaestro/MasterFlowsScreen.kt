package it.evoluzione.evo4.ui.flussimaestro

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Flussi maestro» (checklist P1-48): esiti dei passi dei
 * 5 flussi maestro (login, home, storici, pasto, seduta) DICHIARATI
 * in questa schermata, 4 passi per flusso = 20 passi. L'esecuzione
 * reale dei flussi sull'app NON e' collegata: nessun flusso viene
 * eseguito o navigato, si aggregano solo esiti dichiarati.
 */
@Composable
fun MasterFlowsScreen(
    state: MasterFlowsUiState,
    onBack: () -> Unit = {},
    onAddResult: (String, String, MasterFlowOutcome) -> Unit = { _, _, _ -> },
    onRemoveResult: (String, String) -> Unit = { _, _ -> },
) {
    var selectedFlow by remember { mutableStateOf(MasterFlowsSpec.first().id) }
    var selectedStep by remember { mutableStateOf(MasterFlowsSpec.first().steps.first().id) }
    var selectedOutcome by remember { mutableStateOf(MasterFlowOutcome.PASSED) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Flussi maestro", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo: gli esiti dei passi non vengono eseguiti in app. " +
                        "L'esecuzione reale dei flussi sull'app NON e' collegata: un passo " +
                        "assente resta NON dichiarato, mai presunto superato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Flussi", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                state.flows.flows.forEach { f ->
                    Text(f.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(6.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Esiti dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.declaredResults.isEmpty()) {
                    Text("Nessun esito dichiarato: passi superati 0/${state.flows.totalSteps}, mai presunti.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.declaredResults.forEach { r ->
                    Text("${r.flowId} / ${r.stepId}: ${r.outcome.name}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Button(onClick = { onRemoveResult(r.flowId, r.stepId) }) { Text("Rimuovi") }
                    Spacer(Modifier.height(6.dp))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterFlowsSpec.forEach { spec ->
                        Button(onClick = { selectedFlow = spec.id; selectedStep = spec.steps.first().id }) { Text(spec.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MasterFlowsSpec.first { it.id == selectedFlow }.steps.forEach { step ->
                        Button(onClick = { selectedStep = step.id }) { Text(step.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { selectedOutcome = MasterFlowOutcome.PASSED }) { Text("Superato") }
                    Button(onClick = { selectedOutcome = MasterFlowOutcome.FAILED }) { Text("Fallito") }
                }
                Text("Selezione: $selectedFlow / $selectedStep / ${selectedOutcome.name}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { onAddResult(selectedFlow, selectedStep, selectedOutcome) }) { Text("Dichiara esito") }
            }
        }
    }
}
