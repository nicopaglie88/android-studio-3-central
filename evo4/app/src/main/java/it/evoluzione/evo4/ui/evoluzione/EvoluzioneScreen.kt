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
 * Sezione «Evoluzione» — rientro alla specifica dei mockup approvati
 * 72–74 (lotto 1001, E128; giudizio chat 4 sulla riprova 1202):
 * - FACCIATA (72): niente scorrimento; sintesi in testa e quattro
 *   schede fonte compatte (Fitbit Air · Health Connect · Bilancia
 *   Zepp · Canale dati EVO), una riga di contenuto + ultima sync a
 *   destra; in facciata restano solo sintesi, schede e il pulsante
 *   «Gestisci autorizzazioni».
 * - SCHERMATA FONTE (74): il tocco su una scheda apre la sua schermata
 *   propria («I canali», «Cosa arriva», limiti scritti); da lì vivono
 *   «Aggiorna» e l'ingresso ai «Dettagli tecnici».
 * - VISTA TECNICA: il contenuto tecnico di prima, invariato, dietro
 *   l'ingresso nella schermata fonte (nulla eliminato).
 * - Il tasto di collegamento alla chat dei pasti NON sta più qui
 *   (E128): la delega si rinnova in automatico in Account e la chat
 *   si apre dalla card Diario.
 * Solo rendering: testi e stati onesti arrivano dalle logiche pure.
 */
@Composable
fun EvoluzioneScreen(state: EvoluzioneUiState, onBack: () -> Unit = {}, onSyncNow: () -> Unit = {}, onImportHealthConnect: () -> Unit = {}, onRequestHealthConnectPermissions: () -> Unit = {}, onImportGoogleHealth: () -> Unit = {}, onImportGoogleHealthRaw: () -> Unit = {}, onImportGoogleHealthRawHistory: () -> Unit = {}, onManualRefresh: () -> Unit = {}) {
    var selected by remember { mutableStateOf<SourceCardModel?>(null) }
    var showTech by remember { mutableStateOf(false) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        when {
            showTech -> EvoluzioneTechView(state, padding,
                onBackToSource = { showTech = false },
                onSyncNow = onSyncNow, onImportHealthConnect = onImportHealthConnect,
                onImportGoogleHealth = onImportGoogleHealth,
                onImportGoogleHealthRaw = onImportGoogleHealthRaw,
                onImportGoogleHealthRawHistory = onImportGoogleHealthRawHistory)
            selected != null -> EvoluzioneDetailView(state, selected!!, padding,
                onBackToList = { selected = null },
                onManualRefresh = onManualRefresh,
                onOpenTech = { showTech = true })
            else -> EvoluzioneFacciata(state, padding, onBack = onBack,
                onRequestHealthConnectPermissions = onRequestHealthConnectPermissions,
                onOpenSource = { selected = it })
        }
    }
}

@Composable
private fun EvoluzioneFacciata(state: EvoluzioneUiState, padding: PaddingValues, onBack: () -> Unit, onRequestHealthConnectPermissions: () -> Unit, onOpenSource: (SourceCardModel) -> Unit) {
    var showPermissions by remember { mutableStateOf(false) }
    Column(
        Modifier.padding(padding)
            .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
    ) {
        Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
            modifier = Modifier.clickable { onBack() })
        Text("Evoluzione", style = MaterialTheme.typography.headlineSmall,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Text("Il laboratorio dei tuoi dati · raccolti in automatico, decifrati da EVO",
            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
        val cards = evoluzioneSourceCards(state.rows, state.canaleConnected, state.canaleLastUpdateText)
        val summary = evoluzioneSummary(state.rows, state.canaleConnected, canalePresente = true,
            canaleLastUpdate = state.canaleLastUpdateText)
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                .padding(AppDensity.CARD_PADDING_DP.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                    .background(if (cards.all { it.connected }) EvoTokens.Primary else EvoTokens.Gold))
                Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
                Text(summary.title, style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            }
            Text(summary.detail, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        Text(state.headerText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)

        // DAVANTI: le quattro schede fonte compatte del mockup 72.
        cards.forEach { card -> CompactSourceCard(card) { onOpenSource(card) } }

        // PULSANTE UNICO AUTORIZZAZIONI (mockup 72/73): il pannello
        // elenca i permessi delle fonti con stato in parole e il
        // pulsante «Autorizza tutto ciò che manca» col conteggio.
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
            val missing = permissions.count { !it.connected }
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
            authorizeAllLabel(missing)?.let { authorizeLabel ->
                if (state.hcRequestText != null) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                            .background(if (state.hcCanRequestPermissions) EvoTokens.Gold else EvoTokens.Surface)
                            .clickable(enabled = state.hcCanRequestPermissions) { onRequestHealthConnectPermissions() }
                            .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(authorizeLabel, style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (state.hcCanRequestPermissions) EvoTokens.Bg else EvoTokens.SilverDim)
                    }
                    Text(state.hcRequestText!!, style = MaterialTheme.typography.bodySmall,
                        color = EvoTokens.SilverDim)
                }
            }
        }
        Text("Qui si agganciano i moduli futuri, senza rifare l'app.",
            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
    }
}

@Composable
private fun CompactSourceCard(card: SourceCardModel, onOpen: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .clickable { onOpen() }
            .padding(AppDensity.CARD_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
            .background(if (card.connected) EvoTokens.Primary else EvoTokens.Gold))
        Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
        Column(Modifier.weight(1f)) {
            Text(card.label, style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(card.contentLine, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(card.syncLabel, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            Text(card.syncValue, style = MaterialTheme.typography.labelLarge,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun EvoluzioneDetailView(state: EvoluzioneUiState, card: SourceCardModel, padding: PaddingValues, onBackToList: () -> Unit, onManualRefresh: () -> Unit, onOpenTech: () -> Unit) {
    val row = state.rows.firstOrNull { it.label == card.rowLabel }
    Column(
        Modifier.padding(padding)
            .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
    ) {
        Text("‹ Fonti", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
            modifier = Modifier.clickable { onBackToList() })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(AppDensity.CARD_SPACING_DP.dp).clip(CircleShape)
                .background(if (card.connected) EvoTokens.Primary else EvoTokens.Gold))
            Spacer(Modifier.width(AppDensity.CARD_SPACING_DP.dp))
            Text(card.label, style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
        // Stato e ultima sync della fonte (dalla sua riga reale; per il
        // Canale, dallo stato sync): mai orari inventati.
        Text(row?.statusText ?: if (card.connected) "Collegata" else "Non collegata",
            style = MaterialTheme.typography.bodyMedium,
            color = if (card.connected) EvoTokens.Primary else EvoTokens.SilverDim)
        Text("${card.syncLabel}: ${card.syncValue}", style = MaterialTheme.typography.bodySmall,
            color = EvoTokens.SilverDim)
        row?.note?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
        sourceDetailFor(card.label)?.let { detail ->
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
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
        // «Aggiorna» vive qui, dentro la schermata fonte (E128): rilegge
        // subito Health Connect e dichiara onestamente lo stato del
        // segnalino server; mai «aggiornato» senza dati nuovi letti.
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
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                .background(EvoTokens.Surface)
                .clickable { onOpenTech() }
                .padding(vertical = AppDensity.CARD_PADDING_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Dettagli tecnici ›", style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, color = EvoTokens.Primary)
        }
    }
}

@Composable
private fun EvoluzioneTechView(state: EvoluzioneUiState, padding: PaddingValues, onBackToSource: () -> Unit, onSyncNow: () -> Unit, onImportHealthConnect: () -> Unit, onImportGoogleHealth: () -> Unit, onImportGoogleHealthRaw: () -> Unit, onImportGoogleHealthRawHistory: () -> Unit) {
    Column(
        Modifier.padding(padding).verticalScroll(rememberScrollState())
            .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
    ) {
        Text("‹ Fonte", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
            modifier = Modifier.clickable { onBackToSource() })
        Text("Dettagli tecnici", style = MaterialTheme.typography.headlineSmall,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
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
        state.ghRawText?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        state.checklistText?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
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
