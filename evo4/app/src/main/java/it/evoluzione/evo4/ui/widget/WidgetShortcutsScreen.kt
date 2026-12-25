package it.evoluzione.evo4.ui.widget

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
 * Sezione «Widget e scorciatoie» (checklist P2-02): contenuti del
 * widget (delta con segno unico, passi con fonte e ora e split solo
 * se dichiarato, prossima azione) e 4 scorciatoie su rotte reali,
 * tutti DICHIARATI in questa schermata. Il provider widget Android
 * reale e' collegato dal passo 343: EvoWidgetProvider disegna questi
 * contenuti sul launcher; nessuna scorciatoia dinamica viene
 * registrata da questa schermata.
 */
@Composable
fun WidgetShortcutsScreen(
    state: WidgetShortcutsUiState,
    onBack: () -> Unit = {},
    onSetData: (String, String, String, String, String, String, String, String?) -> Unit =
        { _, _, _, _, _, _, _, _ -> },
    onClearData: () -> Unit = {},
    onSetRoute: (String, Boolean) -> Unit = { _, _ -> },
) {
    // Lotto 557 (propagazione regola 554): bozza LOCALE nata UNA volta dai
    // valori salvati e mai piu' riletta dai dati ripubblicati (prima i campi
    // erano remember(state.data): dichiarare una rotta cancellava tutti i
    // testi non salvati); si applica solo al salvataggio dei dati.
    val initialWidgetDrafts = remember { draftsFromDeclaredData(state.data) }
    var deltaText by remember { mutableStateOf(initialWidgetDrafts.delta) }
    var totalText by remember { mutableStateOf(initialWidgetDrafts.totalSteps) }
    var cardioText by remember { mutableStateOf(initialWidgetDrafts.cardioSteps) }
    var dailyText by remember { mutableStateOf(initialWidgetDrafts.dailySteps) }
    var sourceText by remember { mutableStateOf(initialWidgetDrafts.stepsSource) }
    var timeText by remember { mutableStateOf(initialWidgetDrafts.stepsTime) }
    var actionText by remember { mutableStateOf(initialWidgetDrafts.actionTitle) }
    var actionRoute by remember { mutableStateOf(initialWidgetDrafts.actionRoute) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Widget e scorciatoie", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Tutto cio' che questa schermata mostra e' DICHIARATO qui e salvato in locale su questo " +
                        "dispositivo. Il provider widget Android reale e' collegato dal passo 343 " +
                        "(EvoWidgetProvider): disegna questi contenuti sul launcher, nessuna scorciatoia dinamica viene creata; " +
                        "un valore assente resta NON dichiarato, mai inventato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Contenuti widget", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.widget.items.forEach { item ->
                    Text(item.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Scorciatoie (rotte reali)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                WidgetShortcutsSpec.forEach { spec ->
                    val present = spec.route in state.declaredRoutes
                    Text("${spec.label} → ${spec.route}: ${if (present) "presente dichiarata" else "NON dichiarata, mai presunta"}",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Button(onClick = { onSetRoute(spec.route, !present) }) {
                        Text(if (present) "Rimuovi" else "Dichiara presente")
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Dati dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = deltaText, onValueChange = { deltaText = it },
                    label = { Text("Delta kcal (segno unico)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = totalText, onValueChange = { totalText = it },
                    label = { Text("Passi totali") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = cardioText, onValueChange = { cardioText = it },
                    label = { Text("Passi cardio (solo se dichiarati)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dailyText, onValueChange = { dailyText = it },
                    label = { Text("Passi quotidiani (solo se dichiarati)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = sourceText, onValueChange = { sourceText = it },
                    label = { Text("Fonte passi") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timeText, onValueChange = { timeText = it },
                    label = { Text("Ora passi (es. alle 12:30)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = actionText, onValueChange = { actionText = it },
                    label = { Text("Prossima azione") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    WidgetShortcutsSpec.forEach { spec ->
                        Button(onClick = { actionRoute = spec.route }) { Text(spec.label) }
                    }
                }
                Text("Rotta prossima azione: ${actionRoute ?: "nessuna"}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = {
                    onSetData(deltaText, totalText, cardioText, dailyText, sourceText, timeText, actionText, actionRoute)
                }) { Text("Salva dati dichiarati") }
                Button(onClick = { onClearData() }) { Text("Cancella dati dichiarati") }
            }
        }
    }
}
