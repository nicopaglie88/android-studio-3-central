package it.evoluzione.evo4.ui.evoluzione

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Evoluzione»: laboratorio dati espandibile (fonti, stato sync).
 * Solo rendering: testi e stati onesti arrivano da EvoluzioneLogic
 * (verificata su host). Le tecnologie future si agganciano aggiungendo
 * una voce al catalogo, senza rifare la schermata.
 */
@Composable
fun EvoluzioneScreen(state: EvoluzioneUiState, onBack: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Evoluzione", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.SurfaceAlt)
                    .padding(18.dp),
            ) {
                Text("SINCRONIZZAZIONE", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(state.syncText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            }

            state.rows.forEach { row -> SourceCard(row) }
        }
    }
}

@Composable
private fun SourceCard(row: SourceRow) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(CircleShape)
                .background(if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim))
            Spacer(Modifier.width(10.dp))
            Text(row.label, style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(row.statusText, style = MaterialTheme.typography.bodySmall,
                color = if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(8.dp))
        Text(row.providesText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        Text(row.howItConnects, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        row.note?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
    }
}
