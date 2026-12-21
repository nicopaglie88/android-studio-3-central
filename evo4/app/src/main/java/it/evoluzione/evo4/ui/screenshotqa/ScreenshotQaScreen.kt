package it.evoluzione.evo4.ui.screenshotqa

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Prove screenshot» (checklist P1-47): strumento e risultati
 * delle prove screenshot JVM DICHIARATI in questa schermata per i
 * 5 casi x 2 font x 2 temi = 20 combinazioni. Il runner screenshot
 * JVM reale (Paparazzi/Roborazzi) NON e' collegato: nessun
 * screenshot viene eseguito, si aggregano solo risultati dichiarati.
 */
@Composable
fun ScreenshotQaScreen(
    state: ScreenshotQaUiState,
    onBack: () -> Unit = {},
    onSetTool: (String?) -> Unit = {},
    onClearTool: () -> Unit = {},
    onAddResult: (String, String, String, ScreenshotOutcome) -> Unit = { _, _, _, _ -> },
    onRemoveResult: (String, String, String) -> Unit = { _, _, _ -> },
) {
    var selectedCase by remember { mutableStateOf(ScreenshotQaCasesSpec.first().id) }
    var selectedFont by remember { mutableStateOf(ScreenshotQaFontsSpec.first().id) }
    var selectedTheme by remember { mutableStateOf(ScreenshotQaThemesSpec.first().id) }
    var selectedOutcome by remember { mutableStateOf(ScreenshotOutcome.PASSED) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Prove screenshot", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo: i risultati delle prove screenshot non vengono eseguiti in app. " +
                        "Il runner screenshot JVM reale (Paparazzi/Roborazzi) NON e' collegato: una " +
                        "combinazione assente resta NON dichiarata, mai presunta superata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Casi schermata", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.qa.cases.forEach { c ->
                    Text(c.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Strumento dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Strumento salvato: ${state.qa.tool ?: "NON dichiarato, mai presunto"}" +
                    if (state.qa.toolRejected) " (sconosciuto, rifiutato: mai mappato su uno ammesso)" else "",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ScreenshotQaTools.forEach { tool ->
                        Button(onClick = { onSetTool(tool) }) { Text(tool) }
                    }
                    Button(onClick = { onClearTool() }) { Text("Rimuovi") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Risultati dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.declaredResults.isEmpty()) {
                    Text("Nessun risultato dichiarato: copertura 0/${state.qa.totalCombinations}, mai presunta.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.declaredResults.forEach { r ->
                    Text("${r.caseId} / ${r.fontId} / ${r.themeId}: ${r.outcome.name}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Button(onClick = { onRemoveResult(r.caseId, r.fontId, r.themeId) }) { Text("Rimuovi") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ScreenshotQaCasesSpec.forEach { spec ->
                        Button(onClick = { selectedCase = spec.id }) { Text(spec.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ScreenshotQaFontsSpec.forEach { spec ->
                        Button(onClick = { selectedFont = spec.id }) { Text(spec.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ScreenshotQaThemesSpec.forEach { spec ->
                        Button(onClick = { selectedTheme = spec.id }) { Text(spec.label) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { selectedOutcome = ScreenshotOutcome.PASSED }) { Text("Superata") }
                    Button(onClick = { selectedOutcome = ScreenshotOutcome.FAILED }) { Text("Fallita") }
                }
                Text("Selezione: $selectedCase / $selectedFont / $selectedTheme / ${selectedOutcome.name}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddResult(selectedCase, selectedFont, selectedTheme, selectedOutcome) }) { Text("Dichiara risultato") }
            }
        }
    }
}
