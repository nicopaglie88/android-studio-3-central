package it.evoluzione.evo4.ui.dimagrimento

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
 * Sezione «Dimagrimento» (checklist P1-18): ritmo, delta medio,
 * traguardo e foto progressi private, calcolati dalla logica
 * pura sui soli dati dichiarati in questa schermata e salvati
 * in locale. ONESTA': la lettura automatica dalla bilancia
 * Zepp / Health Connect e i delta kcal giornalieri del diario
 * non sono ancora collegati a questa schermata — il delta
 * medio resta «non calcolabile» dichiarato, mai presunto; le
 * foto sono solo riferimenti locali, sempre private, nessuna
 * foto viene copiata, caricata o condivisa.
 */
@Composable
fun WeightLossScreen(
    state: WeightLossUiState,
    onBack: () -> Unit = {},
    onAddWeight: (String, String, String) -> Unit = { _, _, _ -> },
    onRemoveWeight: (String) -> Unit = {},
    onSetTarget: (String) -> Unit = {},
    onClearTarget: () -> Unit = {},
    onAddPhoto: (String, String, String) -> Unit = { _, _, _ -> },
    onRemovePhoto: (String) -> Unit = {},
) {
    val loss = state.loss
    var weightDate by remember { mutableStateOf("") }
    var weightKg by remember { mutableStateOf("") }
    var weightSource by remember { mutableStateOf("") }
    var targetKg by remember { mutableStateOf("") }
    var photoDate by remember { mutableStateOf("") }
    var photoRef by remember { mutableStateOf("") }
    var photoNote by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Dimagrimento", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Ritmo e traguardo sono calcolati solo dai pesi dichiarati qui e salvati " +
                        "in locale su questo dispositivo. La lettura automatica dalla bilancia " +
                        "Zepp / Health Connect non e' ancora collegata a questa schermata, e " +
                        "nemmeno i delta kcal giornalieri del diario: per questo il delta medio " +
                        "qui sotto resta non calcolabile, mai presunto dai pasti.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Ritmo, delta e traguardo", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (loss.currentWeightKg != null) {
                    Text("Peso attuale: ${formatWeightKg(loss.currentWeightKg)} kg (${loss.currentDate})",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Text(loss.rateLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(loss.deltaLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(loss.targetLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                if (loss.rejectedPoints > 0 || loss.replacedSameDay > 0) {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Pesi rifiutati: ${loss.rejectedPoints} · misure sostituite nella stessa data: ${loss.replacedSameDay}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Registra un peso", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = weightDate, onValueChange = { weightDate = it },
                    label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = weightKg, onValueChange = { weightKg = it },
                    label = { Text("Peso in kg (es. 84,5)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = weightSource, onValueChange = { weightSource = it },
                    label = { Text("Fonte (facoltativa, es. bilancia Zepp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddWeight(weightDate, weightKg, weightSource) }) { Text("Salva peso") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Un secondo peso nella stessa data sostituisce il primo, dichiarato nel messaggio; data o peso non validi vengono rifiutati e conteggiati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (loss.points.isEmpty()) {
                    Text("Nessun peso valido ancora registrato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                loss.points.forEach { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${p.date} · ${formatWeightKg(p.weightKg)} kg" + (p.source?.let { " · $it" } ?: " · fonte non dichiarata"),
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveWeight(p.date) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Peso obiettivo", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (loss.targetWeightKg != null) {
                    Text("Obiettivo dichiarato: ${formatWeightKg(loss.targetWeightKg)} kg",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                } else {
                    Text("Nessun obiettivo impostato: il traguardo non e' calcolabile e nessun valore di default viene inventato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = targetKg, onValueChange = { targetKg = it },
                    label = { Text("Obiettivo in kg (es. 80,0)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetTarget(targetKg) }) { Text("Salva obiettivo") }
                    Button(onClick = { onClearTarget() }) { Text("Rimuovi obiettivo") }
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("La data di arrivo e' stimata solo se il ritmo misurato va nella direzione dell'obiettivo, ed e' dichiarata come stima, non promessa.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Foto progressi (private)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(loss.photosLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = photoDate, onValueChange = { photoDate = it },
                    label = { Text("Data foto (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = photoRef, onValueChange = { photoRef = it },
                    label = { Text("Riferimento locale della foto (URI/percorso)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = photoNote, onValueChange = { photoNote = it },
                    label = { Text("Nota (facoltativa)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddPhoto(photoDate, photoRef, photoNote) }) { Text("Registra riferimento foto") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Qui si salva solo il riferimento dichiarato: la foto resta dov'e' sul dispositivo, sempre privata, e non viene copiata, caricata o condivisa. Rimuovere un riferimento non cancella la foto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (loss.photos.isEmpty()) {
                    Text("Nessuna foto registrata ancora (sono facoltative e non bloccano ritmo e traguardo)",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                loss.photos.forEach { ph ->
                    Column {
                        Text("${ph.date} · ${ph.localRef}" + (ph.note?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Text(ph.visibility, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Button(onClick = { onRemovePhoto(ph.id) }) { Text("Rimuovi riferimento") }
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    }
                }
                if (loss.rejectedPhotos > 0) {
                    Text("Foto rifiutate: ${loss.rejectedPhotos}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Il ritmo e' la variazione tra primo e ultimo peso divisa per i giorni, in kg a settimana: serve almeno un secondo peso in una data diversa e non viene mai presunto da un singolo peso. Quando la lettura automatica dei pesi e i delta del diario saranno collegati, questa schermata li dichiarera' come fonte.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
