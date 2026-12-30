package it.evoluzione.evo4.ui.formule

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
 * Sezione «Formule» (checklist P1-44): coefficienti base e
 * modificati e dati del giorno, tutto dai soli dati DICHIARATI in
 * questa schermata e salvati in locale, con anteprima dell'effetto
 * sul delta. L'applicazione reale ai calcoli dell'app NON e'
 * collegata: il fabbisogno reale resta quello del backend.
 */
@Composable
fun FormulasScreen(
    state: FormulasUiState,
    onBack: () -> Unit = {},
    onSetBaseline: (String, String) -> Unit = { _, _ -> },
    onSetModified: (String, String) -> Unit = { _, _ -> },
    onRemoveBaseline: (String) -> Unit = {},
    onRemoveModified: (String) -> Unit = {},
    onSetInputs: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onClearInputs: () -> Unit = {},
) {
    var selectedId by remember { mutableStateOf(FormulaCoefficientsSpec.first().id) }
    var valueText by remember { mutableStateOf("") }
    var intake by remember { mutableStateOf("") }
    var baseReq by remember { mutableStateOf("") }
    var steps by remember { mutableStateOf("") }
    var cardio by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Formule e coefficienti", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. L'anteprima usa il modello dichiarato: fabbisogno = base + passi/1000 x " +
                        "coefficiente passi + minuti cardio x coefficiente cardio + aggiustamento; delta = " +
                        "introiti - fabbisogno. L'applicazione reale ai calcoli dell'app NON e' collegata: " +
                        "il fabbisogno reale resta quello del backend.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Coefficienti dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.formulas.coefficients.forEach { r ->
                    Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text("Intervallo dichiarato: ${r.spec.minValue}..${r.spec.maxValue} ${r.spec.unit}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        if (r.baselineValue != null) Button(onClick = { onRemoveBaseline(r.spec.id) }) { Text("Rimuovi base") }
                        if (r.modifiedValue != null) Button(onClick = { onRemoveModified(r.spec.id) }) { Text("Rimuovi modificato") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    FormulaCoefficientsSpec.forEach { spec ->
                        Button(onClick = { selectedId = spec.id }) { Text(spec.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Coefficiente selezionato: ${FormulaCoefficientsSpec.first { it.id == selectedId }.label}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                OutlinedTextField(value = valueText, onValueChange = { valueText = it },
                    label = { Text("Valore dichiarato") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetBaseline(selectedId, valueText) }) { Text("Dichiara base") }
                    Button(onClick = { onSetModified(selectedId, valueText) }) { Text("Dichiara modificato") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Dati del giorno di anteprima", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val inp = state.inputs
                Text(if (inp == null) "Dati del giorno non impostati: nessuna anteprima"
                    else "Introiti ${inp.intakeKcal} kcal · fabbisogno base ${inp.baseRequirementKcal} kcal · ${inp.dailySteps} passi quotidiani · ${it.evoluzione.evo4.ui.home.minutiLabelIT(inp.cardioMinutes)} cardio (dichiarati)",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = intake, onValueChange = { intake = it },
                    label = { Text("Introiti (kcal)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = baseReq, onValueChange = { baseReq = it },
                    label = { Text("Fabbisogno base (kcal)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = steps, onValueChange = { steps = it },
                    label = { Text("Passi quotidiani") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cardio, onValueChange = { cardio = it },
                    label = { Text("Minuti cardio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetInputs(intake, baseReq, steps, cardio) }) { Text("Dichiara dati del giorno") }
                    Button(onClick = { onClearInputs() }) { Text("Rimuovi") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Anteprima effetto delta", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val preview = state.formulas.preview
                if (preview == null) {
                    Text("Anteprima NON calcolata: ${state.formulas.previewBlockedReason ?: "motivo non dichiarato"}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text(preview.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
            }
        }
    }
}
