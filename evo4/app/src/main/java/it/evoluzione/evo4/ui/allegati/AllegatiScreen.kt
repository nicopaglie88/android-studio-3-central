package it.evoluzione.evo4.ui.allegati

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Allegati» (checklist P0-27/P0-28/INC-10): stato onesto da
 * AllegatiLogic (host-verificata) — storico solo da metadati reali
 * (oggi nessuno verificato), coda locale con stati dichiarati e blocco
 * upload in oro. Nessun selettore file attivo finche' l'upload e'
 * disabilitato lato backend: nessun caricamento simulato.
 */
@Composable
fun AllegatiScreen(state: AllegatiUiState, onBack: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Allegati", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (state.uploadsEnabled) "Il caricamento di nuovi file è attivo."
                    else "I file scelti restano solo su questo dispositivo finché il blocco backend non viene risolto.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Allegati storici", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(state.historicalText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.historical.forEach { item ->
                    Spacer(Modifier.height(8.dp))
                    Text("${kindLabel(item)} · ${item.fileName}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text(stateLabel(item), style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Coda su questo dispositivo", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(state.queueText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.queue.forEach { item ->
                    Spacer(Modifier.height(8.dp))
                    Text("${kindLabel(item)} · ${item.fileName}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Text(
                        stateLabel(item) + if (canPreview(item)) " · Anteprima possibile" else "",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                state.lastReason?.let { reason ->
                    Spacer(Modifier.height(8.dp))
                    Text(reason, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
        }
    }
}
