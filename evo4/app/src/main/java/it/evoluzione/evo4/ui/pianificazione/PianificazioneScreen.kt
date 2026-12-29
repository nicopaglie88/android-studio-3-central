package it.evoluzione.evo4.ui.pianificazione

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
 * Sezione «Pianificazione settimanale» (checklist P1-10): ciclo con
 * ultima settimana di scarico, carichi salvati in locale con esiti
 * dichiarati e suggerimenti di progressione calcolati dalla logica
 * pura. Le giornate della settimana vengono dalle schede Room locali
 * (stato.linked, passo 80) con nota onesta su scarti/duplicati o vuoto;
 * nessun carico o giornata simulati.
 */
@Composable
fun PianificazioneScreen(
    state: PianificazioneUiState,
    onBack: () -> Unit = {},
    onSetWeekIndex: (Int) -> Unit = {},
    onSetCycleWeeks: (Int) -> Unit = {},
    onAddLoad: (ExerciseLoad) -> Unit = {},
    onRemoveLoad: (Int) -> Unit = {},
) {
    var name by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var setsText by remember { mutableStateOf("") }
    var repsText by remember { mutableStateOf("") }
    var completed by remember { mutableStateOf(false) }
    var dumbbell by remember { mutableStateOf(false) }
    var stalledText by remember { mutableStateOf("0") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Pianificazione settimanale", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.base.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Volume totale pianificato: ${formatKg(state.base.totalVolumeKg)} kg. " +
                        "I carichi sono salvati su questo dispositivo. ${state.schedule.statusText}.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.linked.note, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.linked.days.forEach { day ->
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                    Text("${day.planName} · ${day.dayLabel} — ${day.exerciseCount} esercizi",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                }
                if (state.linked.totalExercises > 0) {
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                    Text("Totale esercizi nelle giornate collegate: ${state.linked.totalExercises}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Ciclo", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Settimana corrente: ${state.weekIndex}" +
                    (weekInCycle(state.weekIndex, state.cycleWeeks)?.let { " ($it di ${state.cycleWeeks} del ciclo)" } ?: "") +
                    if (state.schedule.isDeload) " — settimana di scarico (deload)" else "",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Text("Settimana -", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onSetWeekIndex(state.weekIndex - 1) })
                    Text("Settimana +", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onSetWeekIndex(state.weekIndex + 1) })
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Durata del ciclo (settimane): l'ultima e' di scarico", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    (MIN_CYCLE_WEEKS..MAX_CYCLE_WEEKS).forEach { weeks ->
                        Text(weeks.toString(), style = MaterialTheme.typography.labelLarge,
                            color = if (state.cycleWeeks == weeks) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { onSetCycleWeeks(weeks) })
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Aggiungi un carico", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = name, onValueChange = { name = it },
                    label = { Text("Esercizio (es. Panca piana)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = weightText, onValueChange = { weightText = it },
                            label = { Text("Peso kg (0 = corpo libero)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = setsText, onValueChange = { setsText = it },
                            label = { Text("Serie (1-20)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = repsText, onValueChange = { repsText = it },
                            label = { Text("Ripetizioni (1-100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = completed, onCheckedChange = { completed = it })
                    Spacer(Modifier.width(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text("Obiettivo completato in tutte le serie", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = dumbbell, onCheckedChange = { dumbbell = it })
                    Spacer(Modifier.width(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text("Peso del singolo manubrio (volume ×2)", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = stalledText, onValueChange = { stalledText = it },
                    label = { Text("Settimane di stallo (0 se nessuna)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = {
                    onAddLoad(
                        ExerciseLoad(
                            exerciseName = name,
                            weightKg = weightText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                            targetSets = setsText.trim().toIntOrNull() ?: -1,
                            targetReps = repsText.trim().toIntOrNull() ?: -1,
                            allSetsCompleted = completed,
                            weeksStalled = stalledText.trim().toIntOrNull() ?: -1,
                            singleDumbbell = dumbbell,
                        )
                    )
                }) { Text("Aggiungi carico") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Un dato fuori intervallo viene rifiutato con il motivo e non salva nulla: nessun carico viene corretto o inventato in silenzio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Carichi e suggerimenti", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.loads.isEmpty()) {
                    Text("Nessun esercizio pianificato: nessun carico o suggerimento mostrato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.loads.forEachIndexed { index, load ->
                    val suggestion = state.base.suggestions.getOrNull(index)
                    val oneRm = estimateOneRepMaxKg(load.weightKg, load.targetReps)
                    Column(Modifier.padding(vertical = AppDensity.INNER_GAP_DP.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(load.exerciseName, style = MaterialTheme.typography.bodyMedium,
                                color = EvoTokens.Silver, modifier = Modifier.weight(1f))
                            Text("Rimuovi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                                modifier = Modifier.clickable { onRemoveLoad(index) })
                        }
                        Text(
                            "${formatKg(load.weightKg)} kg · ${load.targetSets} serie x ${load.targetReps} ripetizioni" +
                                " · volume ${formatKg(volumeLoadKg(load))} kg" +
                                (if (oneRm != null) " · 1RM stimata (Epley) ${formatKg(oneRm)} kg" else "") +
                                (if (load.allSetsCompleted) " · obiettivo completato" else "") +
                                (if (load.weeksStalled > 0) " · stallo da ${load.weeksStalled} settimane" else ""),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        if (suggestion != null) {
                            Text(
                                "Prossima settimana: ${formatKg(suggestion.suggestedWeightKg)} kg · " +
                                    "${suggestion.suggestedSets} serie x ${suggestion.suggestedReps} — ${suggestion.reason}",
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                        }
                    }
                }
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
