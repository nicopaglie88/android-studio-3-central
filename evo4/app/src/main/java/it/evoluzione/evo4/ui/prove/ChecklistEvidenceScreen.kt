package it.evoluzione.evo4.ui.prove

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Tracciabilita' prove» (parte trattabile di INC-12):
 * riferimenti-prova DICHIARATI per le voci dell'elenco atteso (le 6
 * voci INC da collaudare su build/dispositivo). Una voce senza
 * riferimento dichiarato resta NON provata e mai presunta collaudata;
 * il backup delle prove NON e' eseguito da questa schermata e il
 * contenuto delle prove richiamate non e' verificato.
 */
@Composable
fun ChecklistEvidenceScreen(
    state: ChecklistEvidenceUiState,
    onBack: () -> Unit = {},
    onAddEvidence: (String, String, String) -> Unit = { _, _, _ -> },
    onRemoveEvidence: (String, String, String) -> Unit = { _, _, _ -> },
) {
    var itemId by remember { mutableStateOf(state.expectedItems.firstOrNull().orEmpty()) }
    var kindId by remember { mutableStateOf(EvidenceKind.BUILD.id) }
    var referenceText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Tracciabilita' prove", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. Il backup delle prove NON e' eseguito: i riferimenti sono solo " +
                        "dichiarati, il contenuto delle prove non e' verificato ne' copiato, e una voce " +
                        "senza prova dichiarata non e' mai presunta collaudata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Voci dell'elenco atteso", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.traceability.items.forEach { item ->
                    Text(item.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Riferimenti dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.evidence.isEmpty()) {
                    Text("Nessun riferimento-prova dichiarato, mai inventato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.evidence.forEach { ev ->
                    Text("${ev.itemId} · ${ev.kindId}: ${ev.reference}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Button(onClick = { onRemoveEvidence(ev.itemId, ev.kindId, ev.reference) }) { Text("Rimuovi") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Dichiara un riferimento-prova", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    state.expectedItems.forEach { item ->
                        Button(onClick = { itemId = item }) { Text(item) }
                    }
                }
                Text("Voce: $itemId", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    EvidenceKind.entries.forEach { kind ->
                        Button(onClick = { kindId = kind.id }) { Text(kind.id) }
                    }
                }
                Text("Tipo prova: $kindId", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = referenceText, onValueChange = { referenceText = it },
                    label = { Text("Riferimento (es. tag release, nome artefatto)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddEvidence(itemId, kindId, referenceText) }) { Text("Salva riferimento dichiarato") }
            }
        }
    }
}
