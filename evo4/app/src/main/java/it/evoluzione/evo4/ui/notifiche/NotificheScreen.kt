package it.evoluzione.evo4.ui.notifiche

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
 * Sezione «Notifiche» (checklist P1-31/P1-32/P2-03, privacy P0-47):
 * categorie opt-in (default spente), orari silenziosi, anteprima sempre
 * generica senza dati di salute, centro interno da eventi reali (oggi
 * vuoto onesto). Preferenze salvate in locale dal ViewModel.
 * Dichiarato in UI: i promemoria reali (Worker) non sono ancora
 * collegati — nessun invio simulato.
 */
@Composable
fun NotificheScreen(
    state: NotificheUiState,
    onBack: () -> Unit = {},
    onToggleCategory: (NotificationCategory, Boolean) -> Unit = { _, _ -> },
    onSetQuietEnabled: (Boolean) -> Unit = {},
    onSetShowPreview: (Boolean) -> Unit = {},
    onSaveQuietWindow: (String, String) -> Unit = { _, _ -> },
) {
    var quietStart by remember(state.prefs.quietStartMin) { mutableStateOf(formatMinuteOfDay(state.prefs.quietStartMin)) }
    var quietEnd by remember(state.prefs.quietEndMin) { mutableStateOf(formatMinuteOfDay(state.prefs.quietEndMin)) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Notifiche", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Le anteprime sono sempre generiche: nessun dato di salute (peso, kcal, passi, frequenza) compare nelle notifiche. I promemoria reali non sono ancora collegati: qui salvi solo le tue preferenze, nessun invio viene simulato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Categorie (opt-in)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                NotificationCategory.entries.forEach { category ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(categoryLabel(category), style = MaterialTheme.typography.bodyMedium,
                                color = EvoTokens.Silver)
                            Text(previewTextFor(category), style = MaterialTheme.typography.bodySmall,
                                color = EvoTokens.SilverDim)
                        }
                        Switch(
                            checked = state.prefs.isEnabled(category),
                            onCheckedChange = { onToggleCategory(category, it) },
                        )
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Orari silenziosi e anteprima", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(quietText(state.prefs), style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.Silver, modifier = Modifier.weight(1f))
                    Switch(checked = state.prefs.quietEnabled, onCheckedChange = { onSetQuietEnabled(it) })
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(quietStart, { quietStart = it.filter { c -> c.isDigit() || c == ':' } },
                    label = { Text("Inizio (HH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(quietEnd, { quietEnd = it.filter { c -> c.isDigit() || c == ':' } },
                    label = { Text("Fine (HH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text("Salva orari silenziosi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSaveQuietWindow(quietStart, quietEnd) })
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Anteprima testo", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Text(
                            if (state.prefs.showPreview) "Mostra il testo generico della categoria"
                            else "Mostra solo «Nuova notifica»",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Switch(checked = state.prefs.showPreview, onCheckedChange = { onSetShowPreview(it) })
                }
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Centro notifiche", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(state.centerText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.events.forEach { event ->
                    Spacer(Modifier.height(8.dp))
                    Text("${categoryLabel(event.category)} · ${formatMinuteOfDay(event.minuteOfDay)}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text(
                        event.text + if (event.read) " · Letta" else " · Non letta",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
        }
    }
}
