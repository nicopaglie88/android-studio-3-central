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
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Diagnostica» (checklist P1-33/P1-34/P0-47): anteprima dai soli
 * fatti tecnici, copia controllata identica all'anteprima, segnalazioni
 * errori opt-in solo locali. Dichiarato in UI: la raccolta automatica
 * degli errori di sistema e la copia negli appunti Android non sono
 * ancora collegate — nessun invio simulato, nessuna copia silenziosa.
 * Densita' (passo 222): spaziature e testi da AppDensity, stessa griglia
 * di Home (194), Altro (198), Account (202), Dettaglio (205), Sicurezza
 * (208), Storici (211), Allegati (214), Seduta (217) e Misura (220).
 */
@Composable
fun DiagnosticaScreen(
    state: DiagnosticaUiState,
    onBack: () -> Unit = {},
    onSetCrashEnabled: (Boolean) -> Unit = {},
    onClearEvents: () -> Unit = {},
    onCopyPreview: () -> Unit = {},
    onCopyOcrExport: () -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Diagnostica", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "La raccolta automatica degli errori di sistema non è ancora collegata: qui puoi solo attivare o disattivare le segnalazioni. Nessun invio automatico esiste in questa sezione.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Anteprima diagnostica", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.preview.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver,
                        modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Copia anteprima", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onCopyPreview() })
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Copia controllata: il testo copiabile è esattamente questa anteprima. La copia negli appunti non è ancora collegata.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Ultima chiamata Gemini", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.geminiLines.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver,
                        modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Esito tecnico dell'ultima analisi Gemini del Diario: stato, codice di rete, durata e modello. Mai la chiave e mai il contenuto dei messaggi. Solo su questo dispositivo, nessun invio.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Ultima foto alimenti (OCR)", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.ocrLines.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver,
                        modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Copia export OCR", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onCopyOcrExport() })
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Righe lette dalla fotocamera nell'ultima foto della chat alimenti, con la classificazione assegnata dall'app. Servono a capire perché una foto viene letta o scartata. L'export è il record completo nel formato del banco prove. Solo su questo dispositivo, nessun invio.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Segnalazioni errori (opt-in)", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Registra gli errori su questo dispositivo", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                        Text("Solo locale, testi filtrati, nessun invio automatico", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                    Switch(checked = state.crashEnabled, onCheckedChange = { onSetCrashEnabled(it) })
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Eventi locali in questa sessione: ${state.crashEventCount}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                if (state.crashEventCount > 0) {
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    Text("Svuota registro eventi", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onClearEvents() })
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.noteText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
        }
    }
}
