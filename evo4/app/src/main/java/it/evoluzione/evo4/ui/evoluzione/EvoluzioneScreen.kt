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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Evoluzione» RIPROGETTATA (lotto 625, direttiva di Nicola
 * 2026-12-26 13:44, metro del 2026-12-23: davanti solo l'immediato):
 * - DAVANTI: stato delle fonti (collegata/non, ultima sync), tasto
 *   «Aggiorna» e TASTO UNICO permessi (visibile solo quando manca
 *   qualcosa, apre l'unico flusso di sistema con tutto il mancante);
 * - DIETRO «Dettagli tecnici» (sezione espandibile, nulla eliminato):
 *   sync manuale, import Health Connect, import Google Health,
 *   import dai grezzi e storico grezzi, esiti e testi diagnostici,
 *   analisi tecnica del mattino.
 * Solo rendering: testi e stati onesti arrivano da EvoluzioneLogic.
 */
@Composable
fun EvoluzioneScreen(state: EvoluzioneUiState, onBack: () -> Unit = {}, onSyncNow: () -> Unit = {}, onImportHealthConnect: () -> Unit = {}, onRequestHealthConnectPermissions: () -> Unit = {}, onImportGoogleHealth: () -> Unit = {}, onImportGoogleHealthRaw: () -> Unit = {}, onImportGoogleHealthRawHistory: () -> Unit = {}, onManualRefresh: () -> Unit = {}, onCollegaChatPasti: () -> Unit = {}) {
    var showTechnical by remember { mutableStateOf(false) }
    var showPermissions by remember { mutableStateOf(false) }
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
            // Ridisegno mockup 72 (lotto 996): sottotitolo e scheda
            // sintesi in testa, derivata solo dalle righe reali.
            Text("Il laboratorio dei tuoi dati · raccolti in automatico, decifrati da EVO",
                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
            val summary = evoluzioneSummary(state.rows)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                        .background(if (state.connectedCount == state.rows.size && state.rows.isNotEmpty()) EvoTokens.Primary else EvoTokens.Gold))
                    Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
                    Text(summary.title, style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                }
                Text(summary.detail, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)

            // Tasto «Aggiorna» entrambi i canali (passo 479): rilegge subito
            // Health Connect e dichiara onestamente lo stato del segnalino
            // server (ManualRefreshLogic); mai «aggiornato» senza dati nuovi letti.
            // Lotto 977 (scheda n. 32, E115): contenitore e padding
            // invariati (dimensioni del tasto identiche); dentro, Row
            // a tutta larghezza: scritta a SINISTRA e orario
            // dell'ultimo aggiornamento a DESTRA, solo se la marca
            // reale della sessione esiste (mai un'ora inventata).
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(if (state.manualRefreshRunning) EvoTokens.Surface else EvoTokens.Primary)
                    .clickable(enabled = !state.manualRefreshRunning) { onManualRefresh() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = AppDensity.CARD_PADDING_DP.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (state.manualRefreshRunning) ManualRefreshLogic.RUNNING_LABEL else ManualRefreshLogic.BUTTON_LABEL,
                        style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                        color = if (state.manualRefreshRunning) EvoTokens.SilverDim else EvoTokens.Bg,
                        modifier = Modifier.weight(1f),
                    )
                    if (!state.manualRefreshRunning) {
                        state.lastSourceUpdateText?.let {
                            Text(it, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                                color = EvoTokens.Bg)
                        }
                    }
                }
            }
            state.manualRefreshText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }

            // Tasto «Collega chat pasti» (lotto 839, E79): un tocco
            // invia la delega di sessione al canale pasti; la delega
            // si rinnova da sola a ogni accesso in Account.
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(EvoTokens.Surface)
                    .clickable(enabled = !state.mealDelegateRunning) { onCollegaChatPasti() }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (state.mealDelegateRunning) "Collegamento chat pasti in corso…" else "Collega chat pasti",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = EvoTokens.Primary,
                )
            }
            state.mealDelegateText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }

            // PULSANTE UNICO AUTORIZZAZIONI (ridisegno mockup 72/73,
            // lotto 996): «Gestisci autorizzazioni» sempre visibile in
            // facciata; il pannello elenca i permessi delle fonti con
            // stato in parole (solo fonti con stato reale in app —
            // scostamento dichiarato nel manifesto 996) e dentro il
            // pannello vive il TASTO UNICO del lotto 625 (SPOSTATO qui
            // da davanti, stessa callback e stesso testo conteggio):
            // un solo tocco apre l'unico flusso di sistema con TUTTO
            // il mancante (hcRequestText null = azione nascosta).
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(EvoTokens.Primary)
                    .clickable { showPermissions = !showPermissions }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Gestisci autorizzazioni", style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold, color = EvoTokens.Bg)
            }
            if (showPermissions) {
                val permissions = permissionRows(state)
                Text(missingPermissionsText(permissions), style = MaterialTheme.typography.bodySmall,
                    color = EvoTokens.SilverDim)
                permissions.forEach { permission ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                            .background(if (permission.connected) EvoTokens.Primary else EvoTokens.Gold))
                        Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
                        Column(Modifier.weight(1f)) {
                            Text(permission.label, style = MaterialTheme.typography.bodyMedium,
                                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                            Text(permission.description, style = MaterialTheme.typography.bodySmall,
                                color = EvoTokens.SilverDim)
                        }
                        Text(permission.statusText, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (permission.connected) EvoTokens.Primary else EvoTokens.Gold)
                    }
                }
                Text("Ogni permesso si può togliere da qui in qualsiasi momento. Bluetooth e notifiche: stato non letto in questa schermata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.hcRequestText?.let { requestText ->
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                            .background(if (state.hcCanRequestPermissions) EvoTokens.Gold else EvoTokens.Surface)
                            .clickable(enabled = state.hcCanRequestPermissions) { onRequestHealthConnectPermissions() }
                            .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(requestText, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (state.hcCanRequestPermissions) EvoTokens.Bg else EvoTokens.SilverDim)
                    }
                }
            }

            // DAVANTI: solo lo stato delle fonti.
            state.rows.forEach { row -> SourceCard(row) }

            // ---- SEZIONE TECNICA: tutto il resto, nulla eliminato ----
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(EvoTokens.Surface)
                    .clickable { showTechnical = !showTechnical }
                    .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (showTechnical) "Dettagli tecnici ▾" else "Dettagli tecnici ›",
                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                    color = EvoTokens.Primary,
                )
            }
            if (showTechnical) {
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

                // Import Google Health: senza fetcher server o consenso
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
                // Import dai grezzi: pulsante secondario; senza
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
                // Sincronizzazione storico dai grezzi: stessa
                // sessione di accesso, finestra completa da ottobre 2026.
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
                // Stato onesto della lettura grezzi (mai «collegata» senza percorso dedicato).
                state.ghRawText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                // Prontezza collaudo dispositivo dagli esiti
                // reali di sessione; nessuna voce dichiarata superata.
                state.checklistText?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }

                // Dettaglio analisi tecnica del mattino.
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
            }
        }
    }
}

@Composable
private fun SourceCard(row: SourceRow) {
    var expanded by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable { expanded = !expanded }) {
            Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                .background(if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim))
            Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
            Text(row.label, style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(if (expanded) "Dettaglio ▾" else "Dettaglio ›", style = MaterialTheme.typography.labelLarge,
                color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
        }
        // E53/C.2: lo stato sta su una riga propria a tutta larghezza, mai
        // compresso accanto al titolo (terza fonte sovrapposta sulla 986).
        Text(row.statusText, style = MaterialTheme.typography.bodySmall,
            color = if (row.connected) EvoTokens.Primary else EvoTokens.SilverDim)
        // Lotto 977: orario dell'ultimo aggiornamento del canale,
        // solo se la marca reale esiste per quel canale (Google
        // Health e Zepp dal giro diretto; Health Connect: nessuna).
        sourceUpdateLine(row.lastUpdateText)?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Text(row.providesText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        Text(row.howItConnects, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        row.note?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
        // Dettaglio fonte (mockup 74, lotto 996): espansione in linea
        // della scheda — «I canali» e «Cosa arriva» con i limiti
        // scritti nella scheda (scostamento dichiarato nel manifesto:
        // espansione invece di pagina separata).
        if (expanded) {
            sourceDetailFor(row.label)?.let { detail ->
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Text("I CANALI", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                detail.channels.forEach { channel ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(channel.label, style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.SilverDim, modifier = Modifier.weight(1f))
                        Text(channel.statusText, style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Silver)
                    }
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("COSA ARRIVA", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                detail.arrivals.forEach { arrival ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(arrival.label, style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.SilverDim, modifier = Modifier.weight(1f))
                        Text(arrival.valueText, style = MaterialTheme.typography.bodySmall,
                            color = if (arrival.valueText == "non trasmessi") EvoTokens.Gold else EvoTokens.Silver)
                    }
                }
            }
        }
    }
}
