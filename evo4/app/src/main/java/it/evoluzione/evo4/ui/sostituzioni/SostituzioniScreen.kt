package it.evoluzione.evo4.ui.sostituzioni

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
import it.evoluzione.evo4.ui.pianificazione.formatKg
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Sostituzioni e storico» (checklist P1-11): prestazioni
 * dichiarate dall'utente e salvate in locale, storico con volume e
 * 1RM stimata Epley dichiarata come stima, sostituti proposti solo
 * dallo stesso gruppo muscolare del catalogo dichiarato nell'app.
 * Nessuna prestazione o sostituzione simulata.
 */
@Composable
fun SostituzioniScreen(
    state: SostituzioniUiState,
    onBack: () -> Unit = {},
    onSelectExercise: (String) -> Unit = {},
    onAddEntry: (PerformanceEntry) -> Unit = {},
    onRemoveEntry: (Int) -> Unit = {},
) {
    var name by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var setsText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Sostituzioni e storico", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.base.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Volume totale registrato: ${formatKg(state.base.totalVolumeKg)} kg. " +
                        "Le prestazioni sono dichiarate da te in questa schermata e salvate su questo dispositivo; " +
                        "la lettura automatica dalle sedute non e' ancora collegata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Esercizio", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.base.exerciseNames.isEmpty()) {
                    Text("Nessun esercizio con prestazioni: registra la prima qui sotto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.base.exerciseNames.forEach { exerciseName ->
                    Text(exerciseName, style = MaterialTheme.typography.labelLarge,
                        color = if (state.selectedExercise == exerciseName) EvoTokens.Gold else EvoTokens.Primary,
                        modifier = Modifier.clickable { onSelectExercise(exerciseName) })
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.history.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                state.history.personalRecord?.let { record ->
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                    Text(
                        "Record: ${formatPerformanceDay(record.epochDay)} · ${formatKg(record.weightKg)} kg x " +
                            "${record.sets} serie x ${record.reps} ripetizioni",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                state.history.entries.forEach { entry ->
                    val position = state.entries.indexOf(entry)
                    Row {
                        Text(
                            "${formatPerformanceDay(entry.epochDay)} · ${formatKg(entry.weightKg)} kg x " +
                                "${entry.sets} x ${entry.reps} · volume ${formatKg(performanceVolumeKg(entry))} kg" +
                                (performanceOneRepMaxKg(entry)?.let { " · 1RM stimata ${formatKg(it)} kg" } ?: ""),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.weight(1f))
                        Text("Rimuovi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                            modifier = Modifier.clickable { if (position >= 0) onRemoveEntry(position) })
                    }
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Sostituzioni proposte", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.substitution.reason, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                state.substitution.candidates.forEach { candidate ->
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                    Text(
                        "${candidate.name} · ${muscleGroupLabel(candidate.muscleGroup)} · ${equipmentLabel(candidate.equipment)}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Registra una prestazione", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Esercizio (es. Panca piana)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = dayText, onValueChange = { dayText = it },
                    label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = weightText, onValueChange = { weightText = it },
                            label = { Text("Peso kg (0 = corpo libero)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = setsText, onValueChange = { setsText = it },
                            label = { Text("Serie (1-50)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = repsText, onValueChange = { repsText = it },
                            label = { Text("Ripetizioni (1-100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = {
                    onAddEntry(
                        PerformanceEntry(
                            exerciseName = name,
                            epochDay = parsePerformanceDay(dayText) ?: -1L,
                            weightKg = weightText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                            sets = setsText.trim().toIntOrNull() ?: -1,
                            reps = repsText.trim().toIntOrNull() ?: -1,
                        )
                    )
                }) { Text("Registra prestazione") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Una data o un dato fuori intervallo viene rifiutato con il motivo e non salva nulla: nessun valore viene corretto o inventato in silenzio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.base.note, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
