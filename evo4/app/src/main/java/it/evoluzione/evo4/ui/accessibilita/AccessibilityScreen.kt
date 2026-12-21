package it.evoluzione.evo4.ui.accessibilita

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
 * Sezione «Accessibilita'» (checklist P1-27): tema/icona,
 * contrasto AA WCAG, font 130% e target 48 dp, tutto dai soli
 * dati DICHIARATI in questa schermata e salvati in locale.
 * La lettura di tema/scala di sistema NON e' collegata: nessun
 * valore di sistema viene letto o presunto.
 */
@Composable
fun AccessibilityScreen(
    state: AccessibilityUiState,
    onBack: () -> Unit = {},
    onSetTheme: (A11yThemeMode) -> Unit = {},
    onClearTheme: () -> Unit = {},
    onSetIcon: (String) -> Unit = {},
    onClearIcon: () -> Unit = {},
    onSetScale: (String) -> Unit = {},
    onAddPair: (String, String, String, Boolean) -> Unit = { _, _, _, _ -> },
    onRemovePair: (String) -> Unit = {},
    onAddTarget: (String, String, String) -> Unit = { _, _, _ -> },
    onRemoveTarget: (String) -> Unit = {},
    onAddSample: (String, String) -> Unit = { _, _ -> },
    onRemoveSample: (String) -> Unit = {},
) {
    var iconText by remember { mutableStateOf(state.iconName ?: "") }
    var scaleText by remember { mutableStateOf(state.fontScalePercent?.toString() ?: "") }
    var pairName by remember { mutableStateOf("") }
    var pairFg by remember { mutableStateOf("") }
    var pairBg by remember { mutableStateOf("") }
    var pairLarge by remember { mutableStateOf(false) }
    var targetName by remember { mutableStateOf("") }
    var targetW by remember { mutableStateOf("") }
    var targetH by remember { mutableStateOf("") }
    var sampleName by remember { mutableStateOf("") }
    var sampleBase by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Accessibilita'", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. La lettura del tema e della scala font di sistema NON e' collegata: " +
                        "nessun valore di sistema viene letto, presunto o inventato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Tema e icona dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    A11yThemeMode.entries.forEach { mode ->
                        Button(onClick = { onSetTheme(mode) }) { Text(mode.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Tema dichiarato: ${state.themeMode?.label ?: "nessuno, mai presunto"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Button(onClick = { onClearTheme() }) { Text("Rimuovi tema dichiarato") }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(value = iconText, onValueChange = { iconText = it },
                    label = { Text("Nome icona dichiarata") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetIcon(iconText) }) { Text("Imposta icona dichiarata") }
                    Button(onClick = { onClearIcon() }) { Text("Rimuovi icona") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Contrasto AA (WCAG)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Soglie dichiarate: testo normale >= ${formatContrastRatio(AA_NORMAL_TEXT_RATIO)}, testo grande >= ${formatContrastRatio(AA_LARGE_TEXT_RATIO)}. Il rapporto e' calcolato dai soli colori dichiarati #RRGGBB; un colore non valido = coppia rifiutata, mai corretta.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.audit.pairResults.isEmpty()) {
                    Text("Nessuna coppia dichiarata", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.audit.pairResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemovePair(r.pair.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = pairName, onValueChange = { pairName = it },
                    label = { Text("Nome coppia") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pairFg, onValueChange = { pairFg = it },
                    label = { Text("Testo (#RRGGBB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pairBg, onValueChange = { pairBg = it },
                    label = { Text("Sfondo (#RRGGBB)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { pairLarge = false }) { Text("Testo normale") }
                    Button(onClick = { pairLarge = true }) { Text("Testo grande") }
                }
                Text("Tipo scelto: ${if (pairLarge) "testo grande" else "testo normale"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddPair(pairName, pairFg, pairBg, pairLarge) }) { Text("Aggiungi coppia dichiarata") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Target toccabili >= $MIN_TARGET_DP dp", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.audit.targetResults.isEmpty()) {
                    Text("Nessun target dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.audit.targetResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveTarget(r.target.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = targetName, onValueChange = { targetName = it },
                    label = { Text("Nome target") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = targetW, onValueChange = { targetW = it },
                    label = { Text("Larghezza (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = targetH, onValueChange = { targetH = it },
                    label = { Text("Altezza (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddTarget(targetName, targetW, targetH) }) { Text("Aggiungi target dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Font: scenario $REQUIRED_FONT_SCALE_PERCENT%", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Lo scenario $REQUIRED_FONT_SCALE_PERCENT% e' coperto solo se la scala dichiarata lo raggiunge; le dimensioni scalate sono calcolate dai soli campioni dichiarati, mai da una scala di sistema presunta.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = scaleText, onValueChange = { scaleText = it },
                    label = { Text("Scala font dichiarata (%)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetScale(scaleText) }) { Text("Imposta scala dichiarata") }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.audit.textResults.isEmpty()) {
                    Text("Nessun campione dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.audit.textResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveSample(r.sample.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = sampleName, onValueChange = { sampleName = it },
                    label = { Text("Nome campione") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sampleBase, onValueChange = { sampleBase = it },
                    label = { Text("Dimensione base (sp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddSample(sampleName, sampleBase) }) { Text("Aggiungi campione dichiarato") }
            }
        }
    }
}
