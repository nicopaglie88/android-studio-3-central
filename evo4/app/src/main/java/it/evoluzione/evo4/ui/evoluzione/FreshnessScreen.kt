package it.evoluzione.evo4.ui.evoluzione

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
 * Sezione «Freschezza globale» (checklist P1-22): una riga per
 * ogni fonte dichiarata con ora di misura, eta' e livello
 * fresca/recente/datata, giorno provvisorio dichiarato mai
 * definitivo. ONESTA': misure e istante di riferimento qui sono
 * DICHIARATI in questa schermata e salvati in locale — il
 * collegamento alle misure reali delle fonti (Health Connect,
 * Zepp, Fitbit server, inserimenti) NON e' ancora collegato a
 * questa schermata: nessuna ora viene letta dal sistema, il
 * riferimento non e' mai un «adesso» presunto e una fonte senza
 * misure resta dichiarata senza dati, mai nascosta.
 */
@Composable
fun FreshnessScreen(
    state: FreshnessUiState,
    onBack: () -> Unit = {},
    onSetReference: (String) -> Unit = {},
    onAddRecord: (FreshnessSource, String) -> Unit = { _, _ -> },
    onRemoveRecord: (FreshnessRecord) -> Unit = {},
) {
    var referenceText by remember { mutableStateOf(state.referenceAt ?: "") }
    var recordSource by remember { mutableStateOf(FreshnessSource.HEALTH_CONNECT) }
    var recordInstant by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Freschezza globale", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Misure e istante di riferimento qui sono DICHIARATI in questa schermata e salvati in locale " +
                        "su questo dispositivo. Il collegamento alle misure reali delle fonti non e' ancora " +
                        "collegato a questa schermata: nessuna ora viene letta dal sistema e il riferimento " +
                        "non e' mai un adesso presunto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Istante di riferimento dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Soglie dichiarate: fresca entro $FRESHNESS_FRESH_MAX_MINUTES minuti, recente entro $FRESHNESS_RECENT_MAX_MINUTES minuti, oltre datata. L'eta' e' sempre la durata dall'ora di misura dichiarata al riferimento dichiarato.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = referenceText, onValueChange = { referenceText = it },
                    label = { Text("Riferimento (AAAA-MM-GGTHH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetReference(referenceText) }) { Text("Imposta riferimento dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Freschezza per fonte", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.global.sources.isEmpty()) {
                    Text("Freschezza non calcolabile senza un istante di riferimento valido dichiarato: mai sostituito con un adesso presunto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    state.global.sources.forEach { s ->
                        Text(s.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                    Text("Una riga per ogni fonte dichiarata, sempre: una fonte senza misure resta dichiarata senza dati, mai nascosta e mai con un'ora inventata. Se l'ultima misura di una fonte cade nel giorno del riferimento, quel giorno e' dichiarato provvisorio (giorno in corso), mai definitivo.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Misure dichiarate", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    FreshnessSource.entries.forEach { source ->
                        Button(onClick = { recordSource = source }) { Text(source.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Fonte scelta: ${recordSource.label}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = recordInstant, onValueChange = { recordInstant = it },
                    label = { Text("Ora di misura (AAAA-MM-GGTHH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddRecord(recordSource, recordInstant) }) { Text("Aggiungi misura dichiarata") }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.records.isEmpty()) {
                    Text("Nessuna misura dichiarata",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.records.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${r.source.label} · ${r.measuredAt}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveRecord(r) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Le misure con istante non reale o posteriore al riferimento vengono rifiutate e conteggiate dalla freschezza globale, mai usate e mai corrette. Per fonte conta solo la misura piu' recente per istante dichiarato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Quando le misure reali delle fonti saranno collegate, questa schermata le dichiarera' come fonte solo dopo verifica reale. Fino ad allora la freschezza mostra solo cio' che e' stato dichiarato in questa schermata su questo dispositivo.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
