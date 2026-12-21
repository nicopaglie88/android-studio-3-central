package it.evoluzione.evo4.ui.carico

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
 * Sezione «Carico percepito» (checklist P1-30): skeleton con
 * layout stabile, animazioni brevi e stato di caricamento, tutto
 * dai soli dati DICHIARATI in questa schermata e salvati in
 * locale. Il rendering reale di skeleton e animazioni NON e'
 * collegato e nessun effetto reale viene presunto.
 */
@Composable
fun PerceivedLoadScreen(
    state: PerceivedLoadUiState,
    onBack: () -> Unit = {},
    onSetScreen: (String) -> Unit = {},
    onClearScreen: () -> Unit = {},
    onSetLoading: (Boolean) -> Unit = {},
    onAddPlaceholder: (String, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onRemovePlaceholder: (String) -> Unit = {},
    onAddAnimation: (String, AnimationKind, String) -> Unit = { _, _, _ -> },
    onRemoveAnimation: (String) -> Unit = {},
) {
    var screenName by remember { mutableStateOf("") }
    var section by remember { mutableStateOf("") }
    var width by remember { mutableStateOf("") }
    var height by remember { mutableStateOf("") }
    var finalWidth by remember { mutableStateOf("") }
    var finalHeight by remember { mutableStateOf("") }
    var animName by remember { mutableStateOf("") }
    var animKind by remember { mutableStateOf(AnimationKind.FADE) }
    var animDuration by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Carico percepito", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. Il rendering reale di skeleton e animazioni NON e' collegato: un segnaposto " +
                        "e' stabile solo se uguale alle dimensioni finali dichiarate della stessa sezione e " +
                        "un'animazione e' breve solo entro $MAX_BRIEF_ANIMATION_MS ms dichiarati, mai accorciata in silenzio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Schermata e caricamento dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Schermata dichiarata: ${state.screenId ?: "nessuna, mai presunta"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Text("Caricamento: ${if (state.loadingDeclared) "dichiarato" else "NON dichiarato: skeleton mai presunto"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = screenName, onValueChange = { screenName = it },
                    label = { Text("Nome schermata") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetScreen(screenName) }) { Text("Dichiara schermata") }
                    Button(onClick = { onClearScreen() }) { Text("Rimuovi") }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetLoading(true) }) { Text("Caricamento dichiarato") }
                    Button(onClick = { onSetLoading(false) }) { Text("Caricamento non dichiarato") }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Segnaposto skeleton dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.perceived.skeletonResults.isEmpty()) {
                    Text("Nessun segnaposto dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.perceived.skeletonResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemovePlaceholder(r.placeholder.sectionId) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = section, onValueChange = { section = it },
                    label = { Text("Sezione") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = width, onValueChange = { width = it },
                    label = { Text("Larghezza segnaposto (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = height, onValueChange = { height = it },
                    label = { Text("Altezza segnaposto (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = finalWidth, onValueChange = { finalWidth = it },
                    label = { Text("Larghezza finale (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = finalHeight, onValueChange = { finalHeight = it },
                    label = { Text("Altezza finale (dp)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddPlaceholder(section, width, height, finalWidth, finalHeight) }) { Text("Aggiungi segnaposto dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Animazioni dichiarate", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.perceived.animationResults.isEmpty()) {
                    Text("Nessuna animazione dichiarata", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.perceived.animationResults.forEach { r ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveAnimation(r.spec.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    AnimationKind.entries.forEach { kind ->
                        Button(onClick = { animKind = kind }) { Text(kind.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Tipo selezionato: ${animKind.label}", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                OutlinedTextField(value = animName, onValueChange = { animName = it },
                    label = { Text("Nome animazione") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = animDuration, onValueChange = { animDuration = it },
                    label = { Text("Durata (ms)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onAddAnimation(animName, animKind, animDuration) }) { Text("Aggiungi animazione dichiarata") }
            }
        }
    }
}
