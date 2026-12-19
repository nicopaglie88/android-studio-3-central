package it.evoluzione.evo4.ui.altro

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
 * Sezione «Altro» (SPEC-HOME §2.8): menu delle sezioni secondarie.
 * Solo rendering: voci e disponibilità oneste arrivano da AltroLogic
 * (verificata su host). Le voci senza schermata non sono toccabili.
 */
@Composable
fun AltroScreen(state: AltroUiState, onBack: () -> Unit = {}, onOpen: (String) -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Altro", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
            state.entries.forEach { entry -> AltroEntryCard(entry) { routeFor(entry)?.let(onOpen) } }
        }
    }
}

@Composable
private fun AltroEntryCard(entry: AltroEntry, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface)
            .then(if (entry.available) Modifier.clickable { onClick() } else Modifier)
            .padding(18.dp),
    ) {
        Row {
            Text(entry.label, style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(entry.statusText, style = MaterialTheme.typography.bodySmall,
                color = if (entry.available) EvoTokens.Primary else EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(4.dp))
        Text(entry.description, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
    }
}
