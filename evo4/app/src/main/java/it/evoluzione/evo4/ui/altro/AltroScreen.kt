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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Altro» (SPEC-HOME §2.8): menu delle sezioni secondarie.
 * Passo 407 (raggruppamento chiesto da Nicola): in primo piano solo
 * Evoluzione, Storici, Impostazioni, Account; tutte le altre voci sono
 * sotto l'unica voce contenitore «Strumenti e diagnostica» (lotto 626,
 * area tecnica), apribile al tocco — nessuna voce eliminata. Solo rendering: voci e raggruppamento da
 * AltroLogic (verificata su host).
 * Densita' (passo 198): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194).
 */
@Composable
fun AltroScreen(state: AltroUiState, onBack: () -> Unit = {}, onOpen: (String) -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Altro", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
            state.primaryEntries.forEach { entry -> AltroEntryCard(entry) { routeFor(entry)?.let(onOpen) } }
            var groupOpen by remember { mutableStateOf(false) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .clickable { groupOpen = !groupOpen }
                    .padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Row {
                    Text(ALTRO_GROUP_LABEL, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(if (groupOpen) "Chiudi ›" else "Apri ›", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                        color = EvoTokens.Primary)
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("${state.groupedEntries.size} sezioni", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            if (groupOpen) {
                state.groupedEntries.forEach { entry -> AltroEntryCard(entry) { routeFor(entry)?.let(onOpen) } }
            }
        }
    }
}

@Composable
private fun AltroEntryCard(entry: AltroEntry, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .then(if (entry.available) Modifier.clickable { onClick() } else Modifier)
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Row {
            Text(entry.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(entry.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                color = if (entry.available) EvoTokens.Primary else EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(entry.description, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    }
}
