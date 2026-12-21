package it.evoluzione.evo4.ui.statosync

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
 * Sezione «Stato sync unico» (checklist P1-45): ultimo successo
 * unico e diagnostica di errore aggregati dai soli eventi DICHIARATI
 * in questa schermata e salvati in locale. Il motore di sync reale
 * NON e' collegato: nessun successo o errore e' letto dalle fonti.
 */
@Composable
fun SyncStatusScreen(
    state: SyncStatusUiState,
    onBack: () -> Unit = {},
    onAddEvent: (String, SyncOutcome, String, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onRemoveEvent: (String, SyncOutcome, Long) -> Unit = { _, _, _ -> },
    onSetReference: (String) -> Unit = {},
    onClearReference: () -> Unit = {},
) {
    var selectedSource by remember { mutableStateOf(SyncSourcesSpec.first().id) }
    var selectedOutcome by remember { mutableStateOf(SyncOutcome.SUCCESS) }
    var atText by remember { mutableStateOf("") }
    var codeText by remember { mutableStateOf("") }
    var messageText by remember { mutableStateOf("") }
    var recordsText by remember { mutableStateOf("") }
    var referenceText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Stato sync unico", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo: ultimo successo unico = il successo dichiarato piu' recente tra le " +
                        "5 fonti; diagnostica solo dall'errore dichiarato piu' recente. Il motore di sync " +
                        "reale NON e' collegato: nessun evento e' letto dalle fonti reali.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Fonti sync", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.unified.sources.forEach { s ->
                    Text(s.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                val err = state.unified.latestError
                Text(if (err == null) "Diagnostica errore: nessun errore dichiarato"
                    else err.statusText,
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Istante di riferimento", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(if (state.referenceNowMillis > 0L) "Riferimento dichiarato: ${state.referenceNowMillis} (epoch millis)"
                    else "Riferimento NON dichiarato: gli eventi futuri non sono rifiutati e l'istante non e' mai presunto dall'orologio",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = referenceText, onValueChange = { referenceText = it },
                    label = { Text("Istante di riferimento (epoch millis)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetReference(referenceText) }) { Text("Dichiara riferimento") }
                    Button(onClick = { onClearReference() }) { Text("Rimuovi") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Eventi dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.events.isEmpty()) {
                    Text("Nessun evento sync dichiarato: ultimo successo MAI dichiarato, mai presunto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.events.forEach { e ->
                    val label = SyncSourcesSpec.firstOrNull { it.id == e.sourceId }?.label ?: e.sourceId
                    Text("$label · ${e.outcome} · a ${e.atMillis}" +
                        (e.records?.let { " · $it record dichiarati" } ?: "") +
                        (e.errorCode?.let { " · codice $it" } ?: "") +
                        (e.errorMessage?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Button(onClick = { onRemoveEvent(e.sourceId, e.outcome, e.atMillis) }) { Text("Rimuovi evento") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    SyncSourcesSpec.forEach { spec ->
                        Button(onClick = { selectedSource = spec.id }) { Text(spec.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Fonte selezionata: ${SyncSourcesSpec.first { it.id == selectedSource }.label}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { selectedOutcome = SyncOutcome.SUCCESS }) { Text("Successo") }
                    Button(onClick = { selectedOutcome = SyncOutcome.FAILURE }) { Text("Errore") }
                }
                Text("Esito selezionato: $selectedOutcome",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                OutlinedTextField(value = atText, onValueChange = { atText = it },
                    label = { Text("Istante evento (epoch millis)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = codeText, onValueChange = { codeText = it },
                    label = { Text("Codice errore dichiarato (solo errori)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = messageText, onValueChange = { messageText = it },
                    label = { Text("Messaggio errore dichiarato (solo errori)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = recordsText, onValueChange = { recordsText = it },
                    label = { Text("Record dichiarati (vuoto = non dichiarato)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddEvent(selectedSource, selectedOutcome, atText, codeText, messageText, recordsText) }) { Text("Dichiara evento") }
            }
        }
    }
}
