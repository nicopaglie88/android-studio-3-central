package it.evoluzione.evo4.ui.aggiornamenti

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
 * Sezione «Aggiornamenti»: versione installata, versione piu' nuova
 * indicata a mano, rinvio del promemoria e rollback. Testi brevi in
 * linguaggio utente (lotto 517); gli aggiornamenti arrivano come
 * file APK, nessun controllo automatico avviene qui.
 */
@Composable
fun AggiornamentiScreen(
    state: OtaUiState,
    onBack: () -> Unit = {},
    onSetReference: (String) -> Unit = {},
    onSetAvailable: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onClearAvailable: () -> Unit = {},
    onSetPrevious: (String, String) -> Unit = { _, _ -> },
    onDefer: (Long) -> Unit = {},
    onClearDeferral: () -> Unit = {},
    onCheckChannel: () -> Unit = {},
    onOpenDownload: (String) -> Unit = {},
) {
    var referenceText by remember { mutableStateOf(state.referenceAt ?: "") }
    var availName by remember { mutableStateOf(state.declaredAvailable?.version?.versionName ?: "") }
    var availCode by remember { mutableStateOf(state.declaredAvailable?.version?.versionCode?.toString() ?: "") }
    var availPublished by remember { mutableStateOf(state.declaredAvailable?.publishedAt ?: "") }
    var availNotes by remember { mutableStateOf(state.declaredAvailable?.notes?.joinToString("\n") ?: "") }
    var prevName by remember { mutableStateOf(state.declaredPrevious?.versionName ?: "") }
    var prevCode by remember { mutableStateOf(state.declaredPrevious?.versionCode?.toString() ?: "") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Aggiornamenti", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            // Lotto 916 (E98, scheda n. 20): canale «APK Yoghi» via
            // Worker — controllo vero su richiesta, esiti onesti; a
            // build piu' nuova il tasto verde apre il file su Drive.
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Aggiornamenti da «APK Yoghi»", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.channel.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val downloadUrl = state.channel.downloadUrl
                if (downloadUrl != null) {
                    Button(
                        onClick = { onOpenDownload(downloadUrl) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary),
                    ) { Text("Scarica ${state.channel.latest?.fileName ?: "la nuova build"}") }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                }
                Button(onClick = { onCheckChannel() }) { Text("Controlla aggiornamenti") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.base.versionLabel, style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Gli aggiornamenti arrivano come file APK. Qui vedi la versione installata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Data di riferimento", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Usata solo per i rinvii qui sotto.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = referenceText, onValueChange = { referenceText = it },
                    label = { Text("Riferimento (AAAA-MM-GGTHH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetReference(referenceText) }) { Text("Imposta data") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Versione disponibile", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val avail = state.ota.available
                if (avail != null) {
                    Text("Disponibile: ${avail.version.versionName} (build ${avail.version.versionCode})",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    avail.publishedAt?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Pubblicata il $it", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Note di rilascio", style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Text(state.ota.notesText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else if (state.ota.availableRejected) {
                    Text("Questa versione non e' piu' nuova di quella installata.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text("Nessuna versione disponibile indicata qui.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(value = availName, onValueChange = { availName = it },
                    label = { Text("Nome versione disponibile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availCode, onValueChange = { availCode = it },
                    label = { Text("Codice build disponibile") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availPublished, onValueChange = { availPublished = it },
                    label = { Text("Pubblicata il (AAAA-MM-GGTHH:MM, facoltativo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availNotes, onValueChange = { availNotes = it },
                    label = { Text("Note di rilascio (una per riga)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetAvailable(availName, availCode, availNotes, availPublished) }) { Text("Salva versione") }
                    Button(onClick = { onClearAvailable() }) { Text("Rimuovi") }
                }
                Text("Conta solo se la build e' piu' alta di quella installata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Rinvio del promemoria", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val def = state.ota.deferral
                if (def == null) {
                    Text("Nessun rinvio", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    val attivo = when (state.ota.deferralActive) {
                        true -> "attivo"
                        false -> "scaduto: promemoria di nuovo visibile"
                        null -> "data di riferimento non valida"
                    }
                    Text("Promemoria rinviato fino al ${def.deferredUntil} (${def.deferCount} rinvii) — $attivo",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    OTA_DEFER_DAYS.forEach { days ->
                        Button(onClick = { onDefer(days) }) { Text("Rinvia $days g") }
                    }
                    Button(onClick = { onClearDeferral() }) { Text("Annulla rinvio") }
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Rinvii possibili: 1, 3 o 7 giorni dalla data di riferimento.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Rollback alla versione precedente", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.ota.rollbackAvailable) {
                    state.ota.rollbackSteps.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                } else {
                    Text("Rollback non disponibile: nessuna versione precedente indicata.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(value = prevName, onValueChange = { prevName = it },
                    label = { Text("Nome versione precedente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = prevCode, onValueChange = { prevCode = it },
                    label = { Text("Codice build precedente") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetPrevious(prevName, prevCode) }) { Text("Salva versione precedente") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Per tornare indietro serve disinstallare: i dati sul server si recuperano con un nuovo accesso.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.base.noteText,
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
