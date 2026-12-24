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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Evoluzione»: laboratorio dati espandibile (fonti, stato sync).
 * Solo rendering: testi e stati onesti arrivano da EvoluzioneLogic
 * (verificata su host). Le tecnologie future si agganciano aggiungendo
 * una voce al catalogo, senza rifare la schermata.
 */
@Composable
fun EvoluzioneScreen(state: EvoluzioneUiState, onBack: () -> Unit = {}, onSyncNow: () -> Unit = {}, onImportHealthConnect: () -> Unit = {}, onRequestHealthConnectPermissions: () -> Unit = {}, onImportGoogleHealth: () -> Unit = {}, onImportGoogleHealthRaw: () -> Unit = {}, onImportGoogleHealthRawHistory: () -> Unit = {}, onManualRefresh: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Evoluzione", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)

            // Tasto «Aggiorna» entrambi i canali (passo 479): rilegge subito
            // Health Connect e dichiara onestamente lo stato del segnalino
            // server (ManualRefreshLogic); mai «aggiornato» senza dati nuovi letti.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(if (state.manualRefreshRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.manualRefreshRunning) { onManualRefresh() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.manualRefreshRunning) ManualRefreshLogic.RUNNING_LABEL else ManualRefreshLogic.BUTTON_LABEL,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.manualRefreshRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                )
            }
            state.manualRefreshText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt)
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("SINCRONIZZAZIONE", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.syncText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.periodicText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(if (state.syncRunning) EvoTokens.Surface else EvoTokens.Primary)
                        .clickable(enabled = !state.syncRunning) { onSyncNow() }
                        .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (state.syncRunning) MANUAL_SYNC_RUNNING_LABEL else MANUAL_SYNC_LABEL,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = if (state.syncRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                    )
                }
                state.lastSyncSummary?.let {
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }

            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(if (state.hcRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.hcRunning) { onImportHealthConnect() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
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
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(EvoTokens.Surface)
                        .clickable(enabled = state.hcCanRequestPermissions) { onRequestHealthConnectPermissions() }
                        .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(requestText, style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, color = EvoTokens.Primary)
                }
            }

            // Import Google Health (passo 239): senza fetcher server o consenso
            // OAuth il ViewModel dichiara il non-eseguito e non scrive nulla.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(if (state.ghRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.ghRunning) { onImportGoogleHealth() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.ghRunning) it.evoluzione.evo4.data.googlehealth.GoogleHealthImport.IMPORT_RUNNING_LABEL
                    else it.evoluzione.evo4.data.googlehealth.GoogleHealthImport.IMPORT_LABEL,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.ghRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                )
            }
            state.ghSummary?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            // Import dai grezzi (passo 249): pulsante secondario; senza
            // lettore collegato il ViewModel dichiara il non-eseguito.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(EvoTokens.Surface)
                    .clickable(enabled = !state.ghRawRunning) { onImportGoogleHealthRaw() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.ghRawRunning) it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_RUNNING_LABEL
                    else state.ghRawImportLabel,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.ghRawRunning) EvoTokens.SilverDim else EvoTokens.Primary,
                )
            }
            // Sincronizzazione storico dai grezzi (passo 353): stessa
            // sessione di accesso, finestra completa da ottobre 2026;
            // i valori persistiti alimentano la Home al ritorno.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(EvoTokens.Surface)
                    .clickable(enabled = !state.ghRawRunning) { onImportGoogleHealthRawHistory() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.ghRawRunning) it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_IMPORT_RUNNING_LABEL
                    else it.evoluzione.evo4.data.googlehealth.GoogleHealthRawTransport.RAW_HISTORY_LABEL,
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = if (state.ghRawRunning) EvoTokens.SilverDim else EvoTokens.Primary,
                )
            }
            // Passi 248-249: stato onesto della lettura grezzi (mai «collegata» senza percorso dedicato).
            state.ghRawText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            // Passo 383: prontezza collaudo dispositivo dagli esiti
            // reali di sessione; nessuna voce dichiarata superata.
            state.checklistText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }

            // Passo 471: dettaglio analisi tecnica del mattino —
            // e' qui (Evoluzione) che la specifica della Home
            // dashboard la dichiara consultabile, non in Home.
            state.morningText?.let { morning ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("ANALISI TECNICA", style = MaterialTheme.typography.labelLarge,
                        color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(morning, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                }
            }

            state.rows.forEach { row -> SourceCard(row) }
        }
    }
}

@Composable
private fun SourceCard(row: SourceRow) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                .background(if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim))
            Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
            Text(row.label, style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(row.statusText, style = MaterialTheme.typography.bodySmall,
                color = if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Text(row.providesText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        Text(row.howItConnects, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        row.note?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
    }
}
