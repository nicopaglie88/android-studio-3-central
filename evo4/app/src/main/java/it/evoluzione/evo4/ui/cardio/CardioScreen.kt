package it.evoluzione.evo4.ui.cardio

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
 * Sezione «Cardio» (checklist P1-12): sedute dichiarate dall'utente e
 * salvate in locale, zona dalla sola FCmax dichiarata (misurata o
 * stimata dall'eta' e dichiarata come stima) e dalla FC media come
 * approssimazione dichiarata; kcal e passi di seduta separati dai
 * totali quotidiani, nessun doppio conteggio. Nessuna seduta o zona
 * simulata: la lettura automatica dalle fonti non e' ancora collegata.
 */
@Composable
fun CardioScreen(
    state: CardioUiState,
    onBack: () -> Unit = {},
    onAddSession: (CardioSession) -> Unit = {},
    onRemoveSession: (Int) -> Unit = {},
    onSetMeasuredMaxHr: (Int) -> Unit = {},
    onSetEstimatedMaxHr: (Int) -> Unit = {},
    onClearMaxHr: () -> Unit = {},
) {
    var activity by remember { mutableStateOf("") }
    var dayText by remember { mutableStateOf("") }
    var durationText by remember { mutableStateOf("") }
    var avgHrText by remember { mutableStateOf("") }
    var maxHrText by remember { mutableStateOf("") }
    var kcalText by remember { mutableStateOf("") }
    var stepsText by remember { mutableStateOf("") }
    var measuredText by remember { mutableStateOf("") }
    var ageText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Cardio", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.totals.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Durata totale: ${state.totals.totalDurationMin} min · kcal di seduta dichiarate: " +
                        "${formatKcal(state.totals.sessionKcal)} · passi di seduta dichiarati: ${state.totals.sessionSteps}. " +
                        "Le sedute sono dichiarate da te in questa schermata e salvate su questo dispositivo; " +
                        "la lettura automatica dalle fonti (Health Connect, Fitbit) non e' ancora collegata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("FC massima di riferimento", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.maxHrText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = measuredText, onValueChange = { measuredText = it },
                            label = { Text("FCmax misurata (120-230)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = ageText, onValueChange = { ageText = it },
                            label = { Text("Eta' per stima 220-eta' (10-100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Button(onClick = { onSetMeasuredMaxHr(measuredText.trim().toIntOrNull() ?: -1) }) {
                        Text("Salva misurata")
                    }
                    Button(onClick = { onSetEstimatedMaxHr(ageText.trim().toIntOrNull() ?: -1) }) {
                        Text("Usa stima da eta'")
                    }
                    if (state.maxHr != null) {
                        Button(onClick = { onClearMaxHr() }) { Text("Rimuovi") }
                    }
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("La stima da eta' e' dichiarata come stima ovunque compaia: non e' una misura. Senza riferimento dichiarato nessuna zona viene calcolata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Minuti per zona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.totals.minutesByZone.isEmpty()) {
                    Text("Nessun minuto attribuito a una zona: servono FC media della seduta e FCmax di riferimento dichiarata",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                HrZone.values().forEach { zone ->
                    val minutes = state.totals.minutesByZone[zone] ?: return@forEach
                    Text("${hrZoneLabel(zone)}: $minutes min",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
                if (state.totals.sessionsWithoutZone > 0) {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("${state.totals.sessionsWithoutZone} sedute senza zona (FC media o FCmax non dichiarata): conteggiate a parte, nessuna zona inventata",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("I minuti per zona attribuiscono l'intera durata alla zona della FC media: e' un'approssimazione dichiarata, non una distribuzione minuto-per-minuto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Sedute registrate", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.sessions.isEmpty()) {
                    Text("Nessuna seduta registrata: registra la prima qui sotto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.sessions.forEachIndexed { index, session ->
                    val zoneResult = cardioZone(session, state.maxHr)
                    Row {
                        Text(
                            "${formatCardioDay(session.epochDay)} · ${session.activity} · ${session.durationMin} min" +
                                (session.avgHrBpm?.let { " · FC media $it bpm" } ?: " · FC media non dichiarata") +
                                (session.maxHrBpm?.let { " · FC max $it bpm" } ?: "") +
                                (session.kcal?.let { " · ${formatKcal(it)} kcal seduta" } ?: " · kcal non dichiarate") +
                                (session.steps?.let { " · $it passi seduta" } ?: "") +
                                (zoneResult.zone?.let { " · ${hrZoneLabel(it)}" } ?: " · nessuna zona"),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.weight(1f))
                        Text("Rimuovi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                            modifier = Modifier.clickable { onRemoveSession(index) })
                    }
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Registra una seduta", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = activity, onValueChange = { activity = it },
                    label = { Text("Attivita' (es. Corsa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = dayText, onValueChange = { dayText = it },
                            label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = durationText, onValueChange = { durationText = it },
                            label = { Text("Durata min (1-1440)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = avgHrText, onValueChange = { avgHrText = it },
                            label = { Text("FC media bpm (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = maxHrText, onValueChange = { maxHrText = it },
                            label = { Text("FC max seduta (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = kcalText, onValueChange = { kcalText = it },
                            label = { Text("Kcal seduta (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = stepsText, onValueChange = { stepsText = it },
                            label = { Text("Passi seduta (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = {
                    fun optInt(text: String): Int? =
                        if (text.isBlank()) null else text.trim().toIntOrNull() ?: -1
                    onAddSession(
                        CardioSession(
                            epochDay = parseCardioDay(dayText) ?: -1L,
                            durationMin = durationText.trim().toIntOrNull() ?: -1,
                            avgHrBpm = optInt(avgHrText),
                            maxHrBpm = optInt(maxHrText),
                            kcal = if (kcalText.isBlank()) null
                                else kcalText.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                            steps = optInt(stepsText),
                            activity = activity,
                        )
                    )
                }) { Text("Registra seduta") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("I campi facoltativi lasciati vuoti restano non dichiarati e non vengono stimati. Una data o un dato fuori intervallo viene rifiutato con il motivo e non salva nulla.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.totals.note, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
