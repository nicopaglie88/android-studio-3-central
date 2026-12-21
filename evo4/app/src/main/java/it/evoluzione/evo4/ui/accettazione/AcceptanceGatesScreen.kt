package it.evoluzione.evo4.ui.accettazione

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
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Porte di accettazione» (checklist P1-49): esiti delle
 * 5 porte di accettazione finale DICHIARATI in questa schermata,
 * in sequenza (CI/release, flussi maestro, prove screenshot,
 * collaudo Android LAB, cambio telefono). L'accettazione reale
 * NON e' eseguita ne' presunta: resta un atto reale esterno
 * (collaudo e cambio telefono di Nicola).
 * Densita' (passo 224): spaziature e testi da AppDensity, stessa griglia
 * delle altre schermate secondarie.
 */
@Composable
fun AcceptanceGatesScreen(
    state: AcceptanceGatesUiState,
    onBack: () -> Unit = {},
    onAddResult: (String, AcceptanceGateOutcome) -> Unit = { _, _ -> },
    onRemoveResult: (String) -> Unit = {},
) {
    var selectedGate by remember { mutableStateOf(AcceptanceGatesSpec.first().id) }
    var selectedOutcome by remember { mutableStateOf(AcceptanceGateOutcome.PASSED) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Porte di accettazione", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo: nessun collaudo o cambio telefono viene eseguito da questa schermata. " +
                        "L'accettazione reale NON e' eseguita e mai presunta: una porta " +
                        "assente resta NON dichiarata, mai presunta superata.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Porte in sequenza", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.gates.gates.forEach { g ->
                    Text(g.statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Esiti dichiarati", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.declaredResults.isEmpty()) {
                    Text("Nessun esito dichiarato: porte superate 0/${state.gates.totalGates}, mai presunte.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                }
                state.declaredResults.forEach { r ->
                    Text("${r.gateId}: ${r.outcome.name}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    Button(onClick = { onRemoveResult(r.gateId) }) { Text("Rimuovi") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    AcceptanceGatesSpec.forEach { spec ->
                        Button(onClick = { selectedGate = spec.id }) { Text(spec.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { selectedOutcome = AcceptanceGateOutcome.PASSED }) { Text("Superata") }
                    Button(onClick = { selectedOutcome = AcceptanceGateOutcome.FAILED }) { Text("Fallita") }
                }
                Text("Selezione: $selectedGate / ${selectedOutcome.name}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddResult(selectedGate, selectedOutcome) }) { Text("Dichiara esito") }
            }
        }
    }
}
