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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Misure personalizzate» (checklist P1-09): definizioni con
 * nome/codice/categoria/unita'/tipo salvate in locale, codice stabile
 * mai modificabile, disattivazione invece di cancellazione. Dichiarato
 * in UI: i valori misurati non sono ancora collegati al motore dati —
 * qui si definiscono le misure, nessun valore viene salvato o simulato.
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
) {
    var name by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MeasureCategory.CORPO) }
    var unit by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(MeasureValueType.DECIMALE) }
    var decimalsText by remember { mutableStateOf("1") }
    var minText by remember { mutableStateOf("") }
    var maxText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Misure personalizzate", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Le definizioni sono salvate su questo dispositivo. I valori misurati non sono ancora collegati al motore dati: qui si definiscono le misure, nessun valore viene salvato o simulato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Nuova misura", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Nome (es. Giro vita)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = code, onValueChange = { code = it },
                    label = { Text("Codice (minuscole e underscore, non cambia piu')") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text("Categoria", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MeasureCategory.entries.forEach { c ->
                        Text(categoryLabel(c), style = MaterialTheme.typography.labelLarge,
                            color = if (category == c) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { category = c })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = unit, onValueChange = { unit = it },
                            label = { Text("Unita' (es. cm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = decimalsText, onValueChange = { decimalsText = it },
                            label = { Text("Decimali (0-4)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text("Tipo di valore", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MeasureValueType.entries.forEach { t ->
                        Text(valueTypeLabel(t), style = MaterialTheme.typography.labelLarge,
                            color = if (type == t) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { type = t })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = minText, onValueChange = { minText = it },
                            label = { Text("Minimo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = maxText, onValueChange = { maxText = it },
                            label = { Text("Massimo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(12.dp))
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
                Spacer(Modifier.height(6.dp))
                Text("I codici delle misure di sistema (peso, passi, sonno…) sono riservati e vengono rifiutati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            if (state.totalCount > 0) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Text("Filtro", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Tutte", style = MaterialTheme.typography.labelLarge,
                            color = if (state.filterCategory == null) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { onSetFilterCategory(null) })
                        MeasureCategory.entries.filter { c -> (state.countsByCategory[c] ?: 0) > 0 }.forEach { c ->
                            Text(categoryLabel(c), style = MaterialTheme.typography.labelLarge,
                                color = if (state.filterCategory == c) EvoTokens.Gold else EvoTokens.Primary,
                                modifier = Modifier.clickable { onSetFilterCategory(c) })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = state.filterQuery,
                        onValueChange = { onSetFilterQuery(it) },
                        label = { Text("Cerca in nome e codice") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Switch(checked = state.activeOnly, onCheckedChange = { onSetActiveOnly(it) })
                        Spacer(Modifier.width(8.dp))
                        Text("Solo misure attive", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Misure visibili: ${state.visibleDefinitions.size} di ${state.totalCount}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Text("Le tue misure", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    if (state.visibleDefinitions.isEmpty()) {
                        Text("Nessuna misura corrisponde al filtro corrente", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    state.visibleDefinitions.forEach { d ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(d.name, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                                Text(
                                    "${d.code} · ${categoryLabel(d.category)} · ${valueTypeLabel(d.valueType)} · ${d.minValue}-${d.maxValue} ${d.unit}" +
                                        if (d.active) "" else " · disattivata",
                                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            }
                            Switch(checked = d.active, onCheckedChange = { onSetActive(d.code, it) })
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Spegnere una misura la disattiva senza cancellarla: lo storico resta leggibile.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(state.noteText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
