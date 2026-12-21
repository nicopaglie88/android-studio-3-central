package it.evoluzione.evo4.ui.personalizzazione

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
 * Sezione «Personalizzazione» (checklist P1-29): tema
 * chiaro/scuro/sistema, densita', haptics per categoria e
 * riordino delle sezioni Home, tutto dai soli dati DICHIARATI
 * in questa schermata e salvati in locale. Applicazione reale
 * al tema, seguire-sistema, vibrazione reale e applicazione
 * dell'ordine alla Home reale NON sono collegati.
 */
@Composable
fun PersonalizationScreen(
    state: PersonalizationUiState,
    onBack: () -> Unit = {},
    onSetTheme: (ThemePreference) -> Unit = {},
    onClearTheme: () -> Unit = {},
    onSetDensity: (DensityMode) -> Unit = {},
    onClearDensity: () -> Unit = {},
    onSetHaptic: (HapticCategory, Boolean) -> Unit = { _, _ -> },
    onRemoveHaptic: (HapticCategory) -> Unit = {},
    onAddSample: (String, String) -> Unit = { _, _ -> },
    onRemoveSample: (String) -> Unit = {},
    onDeclareSpecOrder: () -> Unit = {},
    onMoveSection: (String, Boolean) -> Unit = { _, _ -> },
    onClearOrder: () -> Unit = {},
) {
    var sampleName by remember { mutableStateOf("") }
    var sampleBase by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Personalizzazione", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. L'applicazione reale della preferenza al tema dell'app, il seguire il tema " +
                        "di sistema, la vibrazione reale e l'applicazione dell'ordine alla Home reale NON sono " +
                        "collegati: EvoTheme resta il tema scuro fisso SPEC-HOME e nessun effetto reale viene presunto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Tema dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ThemePreference.entries.forEach { mode ->
                        Button(onClick = { onSetTheme(mode) }) { Text(mode.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Tema dichiarato: ${state.themePreference?.label ?: "nessuno, mai presunto"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Button(onClick = { onClearTheme() }) { Text("Rimuovi tema dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Densita' dichiarata e campioni di spaziatura", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    DensityMode.entries.forEach { mode ->
                        Button(onClick = { onSetDensity(mode) }) { Text("${mode.label} ${mode.factorPercent}%") }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Densita' dichiarata: ${state.densityMode?.let { "${it.label} (${it.factorPercent}%)" } ?: "nessuna, mai presunta standard"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Button(onClick = { onClearDensity() }) { Text("Rimuovi densita' dichiarata") }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.personalization.densityResults.isEmpty()) {
                    Text("Nessun campione dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.personalization.densityResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveSample(r.sample.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = sampleName, onValueChange = { sampleName = it },
                    label = { Text("Nome campione") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sampleBase, onValueChange = { sampleBase = it },
                    label = { Text("Spaziatura base (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddSample(sampleName, sampleBase) }) { Text("Aggiungi campione dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Haptics per categoria dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("La vibrazione reale del dispositivo NON e' collegata: qui si dichiara solo l'interruttore per categoria; una categoria non dichiarata resta non dichiarata, mai presunta attiva o spenta.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                HapticCategory.entries.forEach { category ->
                    val declared = state.haptics.firstOrNull { it.category == category }
                    Text("${category.label}: ${declared?.let { if (it.enabled) "dichiarato attivo" else "dichiarato spento" } ?: "NON dichiarato, mai presunto"}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Button(onClick = { onSetHaptic(category, true) }) { Text("Attivo") }
                        Button(onClick = { onSetHaptic(category, false) }) { Text("Spento") }
                        Button(onClick = { onRemoveHaptic(category) }) { Text("Rimuovi dichiarazione") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Riordino sezioni Home dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Sezioni riordinabili SPEC-HOME: ${HOME_SECTION_IDS.joinToString(", ") { HOME_SECTION_LABELS[it] ?: it }}. La barra di navigazione a 5 voci e' fissa ed esclusa. L'ordine e' efficace solo se e' una permutazione esatta delle 6 sezioni; l'applicazione alla Home reale NON e' collegata.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Ordine efficace dichiarato: ${state.personalization.effectiveHomeOrder?.joinToString(", ") { HOME_SECTION_LABELS[it] ?: it } ?: "nessuno: resta il riferimento SPEC-HOME dichiarato"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.declaredHomeOrder.isEmpty()) {
                    Text("Nessun ordine dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Button(onClick = { onDeclareSpecOrder() }) { Text("Dichiara ordine SPEC-HOME") }
                } else {
                    state.declaredHomeOrder.forEach { id ->
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                            Text(HOME_SECTION_LABELS[id] ?: id, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                            Button(onClick = { onMoveSection(id, true) }) { Text("Su") }
                            Button(onClick = { onMoveSection(id, false) }) { Text("Giu'") }
                        }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                    Button(onClick = { onClearOrder() }) { Text("Rimuovi ordine dichiarato") }
                }
            }
        }
    }
}
