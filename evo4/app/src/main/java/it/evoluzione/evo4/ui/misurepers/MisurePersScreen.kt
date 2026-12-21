package it.evoluzione.evo4.ui.misurepers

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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Misure personalizzate» (checklist P1-09): definizioni con
 * nome/codice/categoria/unita'/tipo salvate in locale, codice stabile
 * mai modificabile, disattivazione invece di cancellazione. Valori
 * (passo 73): registrazione e storico reali salvati in locale e
 * preparati per il motore dati; dichiarato in UI che la
 * sincronizzazione col backend non e' ancora attiva (syncNote).
 */
@Composable
fun MisurePersScreen(
    state: MisurePersUiState,
    onBack: () -> Unit = {},
    onSetFilterCategory: (MeasureCategory?) -> Unit = {},
    onSetFilterQuery: (String) -> Unit = {},
    onSetActiveOnly: (Boolean) -> Unit = {},
    onAddDefinition: (CustomMeasureDef) -> Unit = {},
    onSetActive: (String, Boolean) -> Unit = { _, _ -> },
    onSelectValueCode: (String) -> Unit = {},
    onAddValue: (String, String, String) -> Unit = { _, _, _ -> },
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MeasureCategory.CORPO) }
    var unit by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(MeasureValueType.DECIMALE) }
    var decimalsText by remember { mutableStateOf("1") }
    var minText by remember { mutableStateOf("") }
    var maxText by remember { mutableStateOf("") }
    var valueText by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf(java.time.LocalDate.now().toString()) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Misure personalizzate", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.valuesState.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Definizioni e valori sono salvati su questo dispositivo. ${state.valuesState.syncNote}",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Nuova misura", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Nome (es. Giro vita)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = code, onValueChange = { code = it },
                    label = { Text("Codice (minuscole e underscore, non cambia piu')") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Categoria", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    MeasureCategory.entries.forEach { c ->
                        Text(categoryLabel(c), style = MaterialTheme.typography.labelLarge,
                            color = if (category == c) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { category = c })
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = unit, onValueChange = { unit = it },
                            label = { Text("Unita' (es. cm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = decimalsText, onValueChange = { decimalsText = it },
                            label = { Text("Decimali (0-4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Tipo di valore", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    MeasureValueType.entries.forEach { t ->
                        Text(valueTypeLabel(t), style = MaterialTheme.typography.labelLarge,
                            color = if (type == t) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { type = t })
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = minText, onValueChange = { minText = it },
                            label = { Text("Minimo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = maxText, onValueChange = { maxText = it },
                            label = { Text("Massimo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = {
                    onAddDefinition(
                        CustomMeasureDef(
                            code = code, name = name, category = category, unit = unit,
                            valueType = type,
                            decimals = decimalsText.trim().toIntOrNull() ?: -1,
                            minValue = minText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                            maxValue = maxText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                        )
                    )
                }) { Text("Crea misura") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("I codici delle misure di sistema (peso, passi, sonno…) sono riservati e vengono rifiutati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            if (state.totalCount > 0) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Filtro", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Text("Tutte", style = MaterialTheme.typography.labelLarge,
                            color = if (state.filterCategory == null) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { onSetFilterCategory(null) })
                        MeasureCategory.entries.filter { c -> (state.countsByCategory[c] ?: 0) > 0 }.forEach { c ->
                            Text(categoryLabel(c), style = MaterialTheme.typography.labelLarge,
                                color = if (state.filterCategory == c) EvoTokens.Gold else EvoTokens.Primary,
                                modifier = Modifier.clickable { onSetFilterCategory(c) })
                        }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    OutlinedTextField(
                        value = state.filterQuery,
                        onValueChange = { onSetFilterQuery(it) },
                        label = { Text("Cerca in nome e codice") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = state.activeOnly, onCheckedChange = { onSetActiveOnly(it) })
                        Spacer(Modifier.width(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Text("Solo misure attive", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Misure visibili: ${state.visibleDefinitions.size} di ${state.totalCount}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Le tue misure", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    if (state.visibleDefinitions.isEmpty()) {
                        Text("Nessuna misura corrisponde al filtro corrente", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    state.visibleDefinitions.forEach { d ->
                        Row(Modifier.padding(vertical = AppDensity.INNER_GAP_DP.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.name, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                                val latest = latestValue(state.values, d.code)
                                Text(
                                    "${d.code} · ${categoryLabel(d.category)} · ${valueTypeLabel(d.valueType)} · ${d.minValue}-${d.maxValue} ${d.unit}" +
                                        (if (d.active) "" else " · disattivata") +
                                        (if (latest == null) "" else " · ultimo: ${formatMeasureValue(latest.value)} ${d.unit} (${formatMeasureDay(latest.epochDay)})"),
                                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            }
                            Switch(checked = d.active, onCheckedChange = { onSetActive(d.code, it) })
                        }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Spegnere una misura la disattiva senza cancellarla: lo storico resta leggibile.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            if (state.definitions.any { it.active }) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Registra un valore", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        state.definitions.filter { it.active }.forEach { d ->
                            Text(d.name, style = MaterialTheme.typography.labelLarge,
                                color = if (state.selectedValueCode == d.code) EvoTokens.Gold else EvoTokens.Primary,
                                modifier = Modifier.clickable { onSelectValueCode(d.code) })
                        }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    val selectedDef = state.definitions.firstOrNull { it.code == state.selectedValueCode }
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value = valueText, onValueChange = { valueText = it },
                                label = { Text("Valore${if (selectedDef != null) " (${selectedDef.unit})" else ""}") },
                                singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value = dayText, onValueChange = { dayText = it },
                                label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                    Button(onClick = {
                        state.selectedValueCode?.let { onAddValue(it, valueText, dayText) }
                    }) { Text("Salva valore") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Il valore e' validato dalla definizione (tipo, intervallo, decimali): un rifiuto e' dichiarato e non salva nulla.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Storico valori", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.historyValues.isEmpty()) {
                    Text("Nessun valore registrato per la misura selezionata", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    val unitByCode = state.definitions.associate { it.code to it.unit }
                    state.historyValues.forEach { v ->
                        Text("${formatMeasureDay(v.epochDay)} · ${formatMeasureValue(v.value)} ${unitByCode[v.code] ?: ""}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                            modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Punti giornalieri pronti per il motore dati: ${state.valuesState.dailyPointCount} (ultimo valore del giorno).",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.noteText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
