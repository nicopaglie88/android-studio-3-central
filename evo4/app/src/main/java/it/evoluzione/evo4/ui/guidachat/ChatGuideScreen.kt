package it.evoluzione.evo4.ui.guidachat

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
 * Sezione «Guida diario da chat» (checklist P1-46): proposta da chat
 * DICHIARATA in questa schermata passo per passo (pasto, alimento,
 * quantita', valori, revisione) con requisiti di accessibilita'
 * dichiarati. La bozza nasce solo con tutti i passi completi e la
 * conferma esplicita dichiarata; l'inserimento reale nel Diario
 * NON e' collegato: nessun inserimento automatico da chat.
 */
@Composable
fun ChatGuideScreen(
    state: ChatGuideUiState,
    onBack: () -> Unit = {},
    onSetProposal: (String?, String, String, String, String, String, String, String, Boolean) -> Unit =
        { _, _, _, _, _, _, _, _, _ -> },
    onClearProposal: () -> Unit = {},
    onAddA11y: (String) -> Unit = {},
    onRemoveA11y: (String) -> Unit = {},
) {
    var selectedMeal by remember { mutableStateOf<String?>(null) }
    var foodText by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("") }
    var unitText by remember { mutableStateOf("") }
    var caloriesText by remember { mutableStateOf("") }
    var proteinText by remember { mutableStateOf("") }
    var carbsText by remember { mutableStateOf("") }
    var fatText by remember { mutableStateOf("") }
    var review by remember { mutableStateOf(false) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Guida diario da chat", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo: la proposta arriva dalla chat solo come testo dichiarato dall'utente, " +
                        "mai come inserimento automatico. La bozza nasce solo con i 5 passi completi e la " +
                        "conferma esplicita di revisione. L'inserimento reale nel Diario NON e' collegato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Passi guida", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.guide.steps.forEach { s ->
                    Text(s.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                val draft = state.guide.draft
                Text(draft?.statusText ?: (state.guide.draftBlockedReason ?: "Bozza non disponibile"),
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Accessibilita' dichiarata", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                ChatGuideA11ySpec.forEach { spec ->
                    val declared = spec.id in state.declaredA11y
                    Text("${spec.label}: ${if (declared) "dichiarato" else "NON dichiarato, mai presunto soddisfatto"}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Button(onClick = { onAddA11y(spec.id) }) { Text("Dichiara") }
                        Button(onClick = { onRemoveA11y(spec.id) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Proposta dichiarata", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val p = state.proposal
                Text("Proposta salvata: pasto ${p.mealType ?: "NON dichiarato"}, alimento ${p.foodName ?: "NON dichiarato"}, " +
                    "quantita' ${p.quantity ?: "NON dichiarata"} ${p.quantityUnit ?: ""}, kcal ${p.caloriesKcal ?: "NON dichiarate"}, " +
                    "revisione ${if (p.reviewConfirmed) "confermata in modo dichiarato" else "NON confermata, mai presunta"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ChatGuideMealTypes.forEach { (code, label) ->
                        Button(onClick = { selectedMeal = code }) { Text(label) }
                    }
                }
                Text("Pasto selezionato: ${ChatGuideMealTypes.firstOrNull { it.first == selectedMeal }?.second ?: "nessuno"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                OutlinedTextField(value = foodText, onValueChange = { foodText = it },
                    label = { Text("Alimento descritto in chat") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = quantityText, onValueChange = { quantityText = it },
                    label = { Text("Quantita' dichiarata (vuoto = non dichiarata)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = unitText, onValueChange = { unitText = it },
                    label = { Text("Unita' (es. g)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = caloriesText, onValueChange = { caloriesText = it },
                    label = { Text("Kcal dichiarate (vuoto = non dichiarate)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = proteinText, onValueChange = { proteinText = it },
                    label = { Text("Proteine g (vuoto = N/D)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = carbsText, onValueChange = { carbsText = it },
                    label = { Text("Carboidrati g (vuoto = N/D)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fatText, onValueChange = { fatText = it },
                    label = { Text("Grassi g (vuoto = N/D)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { review = true }) { Text("Revisione confermata") }
                    Button(onClick = { review = false }) { Text("Non confermata") }
                }
                Text("Revisione selezionata: ${if (review) "conferma esplicita dichiarata" else "NON confermata"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetProposal(selectedMeal, foodText, quantityText, unitText, caloriesText, proteinText, carbsText, fatText, review) }) { Text("Dichiara proposta") }
                    Button(onClick = { onClearProposal() }) { Text("Rimuovi proposta") }
                }
            }
        }
    }
}
