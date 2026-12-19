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
fun EvoluzioneScreen(state: EvoluzioneUiState, onBack: () -> Unit = {}, onSyncNow: () -> Unit = {}, onImportHealthConnect: () -> Unit = {}, onRequestHealthConnectPermissions: () -> Unit = {}, onImportFitbit: () -> Unit = {}) {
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
                Spacer(Modifier.height(4.dp))
                Text(state.periodicText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(if (state.syncRunning) EvoTokens.Surface else EvoTokens.Primary)
                        .clickable(enabled = !state.syncRunning) { onSyncNow() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (state.syncRunning) MANUAL_SYNC_RUNNING_LABEL else MANUAL_SYNC_LABEL,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = if (state.syncRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                    )
                }
                state.lastSyncSummary?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }

            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (state.hcRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.hcRunning) { onImportHealthConnect() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.hcRunning) it.evoluzione.evo4.data.health.HealthConnectImport.IMPORT_RUNNING_LABEL
                    else it.evoluzione.evo4.data.health.HealthConnectImport.IMPORT_LABEL,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.hcRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                )
            }
            state.hcSummary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            // Pulsante richiesta permessi (passo 29): visibile solo se HC è
            // disponibile e mancano permessi (hcRequestText null = nascosto);
            // il tocco apre il launcher di sistema cablato in MainActivity.
            state.hcRequestText?.let { requestText ->
                Spacer(Modifier.height(4.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                        .background(EvoTokens.Surface)
                        .clickable(enabled = state.hcCanRequestPermissions) { onRequestHealthConnectPermissions() }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(requestText, style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = EvoTokens.Primary)
                }
            }

            // Import Fitbit (passo 33): senza fetcher server o consenso
            // OAuth il ViewModel dichiara il non-eseguito e non scrive nulla.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                    .background(if (state.fitbitRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.fitbitRunning) { onImportFitbit() }
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.fitbitRunning) it.evoluzione.evo4.data.fitbit.FitbitImport.IMPORT_RUNNING_LABEL
                    else it.evoluzione.evo4.data.fitbit.FitbitImport.IMPORT_LABEL,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.fitbitRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                )
            }
            state.fitbitSummary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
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
