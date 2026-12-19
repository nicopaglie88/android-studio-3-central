package it.evoluzione.evo4.ui.diagnostica

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Diagnostica» (checklist P1-33/P1-34/P0-47): anteprima dai soli
 * fatti tecnici, copia controllata identica all'anteprima, segnalazioni
 * errori opt-in solo locali. Dichiarato in UI: la raccolta automatica
 * degli errori di sistema e la copia negli appunti Android non sono
 * ancora collegate — nessun invio simulato, nessuna copia silenziosa.
 */
@Composable
fun DiagnosticaScreen(
    state: DiagnosticaUiState,
    onBack: () -> Unit = {},
    onSetCrashEnabled: (Boolean) -> Unit = {},
    onClearEvents: () -> Unit = {},
    onCopyPreview: () -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Diagnostica", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "La raccolta automatica degli errori di sistema non è ancora collegata: qui puoi solo attivare o disattivare le segnalazioni. Nessun invio automatico esiste in questa sezione.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Anteprima diagnostica", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                state.preview.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                        modifier = Modifier.padding(vertical = 2.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("Copia anteprima", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onCopyPreview() })
                Spacer(Modifier.height(4.dp))
                Text(
                    "Copia controllata: il testo copiabile è esattamente questa anteprima. La copia negli appunti non è ancora collegata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Segnalazioni errori (opt-in)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Registra gli errori su questo dispositivo", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Text("Solo locale, testi filtrati, nessun invio automatico", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Switch(checked = state.crashEnabled, onCheckedChange = { onSetCrashEnabled(it) })
                }
                Spacer(Modifier.height(8.dp))
                Text("Eventi locali in questa sessione: ${state.crashEventCount}", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                if (state.crashEventCount > 0) {
                    Spacer(Modifier.height(10.dp))
                    Text("Svuota registro eventi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onClearEvents() })
                }
                Spacer(Modifier.height(8.dp))
                Text(state.noteText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
