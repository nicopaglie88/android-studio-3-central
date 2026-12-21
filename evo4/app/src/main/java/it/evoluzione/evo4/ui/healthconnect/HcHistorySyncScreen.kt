package it.evoluzione.evo4.ui.healthconnect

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
 * Sezione «Storico e sync Health Connect» (checklist P1-21):
 * storico su finestra di 7 giorni dichiarata, sync idempotente
 * del lotto dichiarato e piano WorkManager solo dichiarato.
 * ONESTA': permessi, lotto e storico qui sono DICHIARATI in
 * questa schermata e salvati in locale — la lettura reale da
 * Health Connect e l'arruolamento reale del worker WorkManager
 * NON sono ancora collegati a questa schermata: nessun valore
 * viene letto dal sistema, il piano in background (ogni
 * [HC_SYNC_PERIODIC_HOURS] ore con vincolo di rete) non viene
 * mai presunto attivo e i giorni senza dati restano dichiarati
 * senza dati, mai riempiti con zero.
 */
@Composable
fun HcHistorySyncScreen(
    state: HcHistorySyncUiState,
    onBack: () -> Unit = {},
    onSetKindGranted: (HcDataKind, Boolean) -> Unit = { _, _ -> },
    onSetEndDate: (String) -> Unit = {},
    onAddPending: (HcDataKind, String, String) -> Unit = { _, _, _ -> },
    onRemovePending: (HcSample) -> Unit = {},
    onRunSync: () -> Unit = {},
) {
    var endDateText by remember { mutableStateOf(state.endDate ?: "") }
    var sampleKind by remember { mutableStateOf(HcDataKind.SLEEP) }
    var sampleDate by remember { mutableStateOf("") }
    var sampleValue by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Storico e sync Health Connect", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Permessi, lotto e storico qui sono DICHIARATI in questa schermata e salvati in locale " +
                        "su questo dispositivo. La lettura reale da Health Connect e l'arruolamento reale del " +
                        "worker WorkManager non sono ancora collegati a questa schermata: nessun valore viene " +
                        "letto dal sistema e il piano in background non e' mai presunto attivo.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Finestra di sync e piano in background", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Piano dichiarato: finestra di ${state.syncStatus.plan.windowDays} giorni, lavoro periodico ogni ${state.syncStatus.plan.periodicHours} ore, vincolo di rete: ${if (state.syncStatus.plan.requiresNetwork) "si'" else "no"}, arruolato in WorkManager: ${if (state.syncStatus.plan.workerEnqueued) "si'" else "no, non ancora collegato (dichiarato)"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = endDateText, onValueChange = { endDateText = it },
                    label = { Text("Data finale finestra (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetEndDate(endDateText) }) { Text("Imposta data finale dichiarata") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.history?.statusText ?: "Finestra non calcolabile: data finale dichiarata non impostata o non valida, mai corretta e mai inventata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Storico 7 giorni (record importati dichiarati)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val history = state.history
                if (history == null) {
                    Text("Nessuno storico da mostrare senza una data finale valida dichiarata",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    history.days.forEach { day ->
                        Text(day.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        day.records.forEach { r ->
                            Text("· ${r.kind.label}: ${formatHcValue(r.value)} ${r.kind.unit}",
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                    Text("I giorni senza record restano dichiarati senza dati: mai riempiti con zero o con valori di altri giorni.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Permessi dichiarati per tipo", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                HcDataKind.entries.forEach { kind ->
                    val granted = kind.isGranted(state.grantedPermissions)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${kind.label}: ${if (granted) "autorizzato dichiarato" else "non autorizzato dichiarato"}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onSetKindGranted(kind, !granted) }) {
                            Text(if (granted) "Revoca" else "Autorizza (dichiarato)")
                        }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Text("La concessione di un tipo non si estende mai agli altri: i record di tipi non autorizzati dichiarati vengono rifiutati e conteggiati dal sync, mai importati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Lotto dichiarato e sync idempotente", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    HcDataKind.entries.forEach { kind ->
                        Button(onClick = { sampleKind = kind }) { Text(kind.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Tipo scelto: ${sampleKind.label} (intervallo dichiarato ${formatHcValue(sampleKind.minValue)}–${formatHcValue(sampleKind.maxValue)} ${sampleKind.unit})",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = sampleDate, onValueChange = { sampleDate = it },
                    label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = sampleValue, onValueChange = { sampleValue = it },
                    label = { Text("Valore (${sampleKind.unit})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddPending(sampleKind, sampleDate, sampleValue) }) { Text("Aggiungi al lotto dichiarato") }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.pendingRecords.isEmpty()) {
                    Text("Nessun record nel lotto dichiarato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.pendingRecords.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${r.kind.label} · ${r.date} · ${formatHcValue(r.value)} ${r.kind.unit}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemovePending(r) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.batchPreview?.statusText ?: "Anteprima lotto non calcolabile senza una data finale valida dichiarata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onRunSync() }) { Text("Esegui sync dichiarato") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Il sync importa solo i record validi nella finestra di 7 giorni e li aggiunge allo storico per chiave tipo|data|valore: rieseguire lo stesso sync aggiunge 0 record e dichiara i gia' presenti, nessun duplicato mai. L'ultimo sync dichiarato usa la data finale della finestra, mai una data inventata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Quando la lettura reale Health Connect e il worker WorkManager saranno collegati, questa schermata li dichiarera' come fonte e come arruolamento attivo solo dopo verifica reale. Fino ad allora lo storico mostra solo cio' che e' stato dichiarato e sincronizzato in questa schermata su questo dispositivo.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
