package it.evoluzione.evo4.ui.registro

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Sezione «Registro modifiche» (checklist P1-07/P0-47): traccia locale
 * append-only delle modifiche, correzioni come voci nuove collegate,
 * anomalie segnalate e mai risolte in silenzio. Dichiarato in UI: nessun
 * produttore di voci e' ancora collegato dalle altre sezioni — il
 * registro si popola quando le sezioni registreranno le modifiche,
 * nessuna voce simulata.
 */
@Composable
fun RegistroScreen(
    state: RegistroUiState,
    onBack: () -> Unit = {},
    onSetFilterEntity: (ChangeEntity?) -> Unit = {},
    onSetFilterQuery: (String) -> Unit = {},
) {
    val timeFmt = DateTimeFormatter.ofPattern("dd/MM HH:mm").withZone(ZoneId.systemDefault())
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Registro modifiche", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Nessuna sezione registra ancora le modifiche in automatico: il registro si popola quando le altre sezioni lo alimenteranno. Nessuna voce simulata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            if (state.totalCount > 0) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Riepilogo per azione", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    ChangeAction.entries.forEach { action ->
                        val n = state.countsByAction[action] ?: 0
                        if (n > 0) {
                            Text("${actionLabel(action)}: $n", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                                modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                        }
                    }
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Filtro", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Text("Tutte", style = MaterialTheme.typography.labelLarge,
                            color = if (state.filterEntity == null) EvoTokens.Gold else EvoTokens.Primary,
                            modifier = Modifier.clickable { onSetFilterEntity(null) })
                        ChangeEntity.entries.filter { e -> state.entries.any { it.entity == e } }.forEach { entity ->
                            Text(entityLabel(entity), style = MaterialTheme.typography.labelLarge,
                                color = if (state.filterEntity == entity) EvoTokens.Gold else EvoTokens.Primary,
                                modifier = Modifier.clickable { onSetFilterEntity(entity) })
                        }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                    OutlinedTextField(
                        value = state.filterQuery,
                        onValueChange = { onSetFilterQuery(it) },
                        label = { Text("Cerca in identificativo, campo e riepilogo") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Voci visibili: ${state.visibleEntries.size} di ${state.totalCount}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Voci", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    if (state.visibleEntries.isEmpty()) {
                        Text("Nessuna voce corrisponde al filtro corrente", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                    state.visibleEntries.forEach { e ->
                        Column(Modifier.padding(vertical = AppDensity.INNER_GAP_DP.dp)) {
                            Text(
                                "${timeFmt.format(Instant.ofEpochMilli(e.atMs))} · ${entityLabel(e.entity)} · ${actionLabel(e.action)} · ${sourceLabel(e.source)}",
                                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                            Text(
                                buildString {
                                    append(e.entityId)
                                    e.field?.let { append(" · campo: ").append(it) }
                                    e.correctsId?.let { append(" · corregge: ").append(it) }
                                },
                                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            if (e.summary.isNotEmpty()) {
                                Text(e.summary, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            }
                        }
                    }
                }
            }
            if (state.anomalies.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Anomalie da verificare", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    state.anomalies.forEach { a ->
                        Text("${anomalyLabel(a.kind)} (${a.entryId}): ${a.description}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                            modifier = Modifier.padding(vertical = (AppDensity.INNER_GAP_DP / 2).dp))
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Le anomalie vengono segnalate, mai risolte in silenzio riscrivendo la storia.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.noteText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
