package it.evoluzione.evo4.ui.cancellazione

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Cancellazione guidata» (checklist P1-08): anteprima dai soli
 * conteggi reali locali, conferma scritta «ELIMINA», annullamento entro
 * 30 giorni di una cancellazione registrata. Dichiarato in UI:
 * l'esecutore che cancella davvero i dati locali e il backend remoto
 * non sono ancora collegati — qui la conferma viene solo validata,
 * nessun dato viene cancellato e nessun record viene creato.
 */
@Composable
fun CancellazioneScreen(
    state: CancellazioneUiState,
    onBack: () -> Unit = {},
    onConfirmDeletion: (String) -> Unit = {},
    onUndoDeletion: () -> Unit = {},
) {
    var typed by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Cancellazione guidata", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "L'esecutore che cancella davvero i dati locali non è ancora collegato: qui la conferma viene solo validata, nessun dato viene cancellato. I dati sul backend remoto non vengono toccati da questa sezione.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Anteprima dai dati locali", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                state.preview.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                        modifier = Modifier.padding(vertical = 2.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Conferma scritta", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Per confermare una cancellazione devi scrivere esattamente «ELIMINA» in maiuscolo. In questo passo la conferma viene solo validata: nessun dato viene cancellato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(typed, { typed = it.take(16) },
                    label = { Text("Scrivi ELIMINA") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text("Verifica conferma", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onConfirmDeletion(typed); typed = "" })
            }
            if (state.record != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Text("Annullamento (30 giorni)", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        when {
                            state.record.restored -> "Cancellazione già annullata."
                            state.purgeDue -> "Finestra di annullamento scaduta: la cancellazione è definitiva."
                            else -> "Annullamento ancora possibile per ${state.undoDaysRemaining} giorni."
                        },
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    if (!state.record.restored && !state.purgeDue) {
                        Spacer(Modifier.height(10.dp))
                        Text("Annulla cancellazione", style = MaterialTheme.typography.labelLarge,
                            color = EvoTokens.Primary,
                            modifier = Modifier.clickable { onUndoDeletion() })
                    }
                }
            }
        }
    }
}
