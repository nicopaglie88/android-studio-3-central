package it.evoluzione.evo4.ui.prove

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Checklist verifica remota» (passo 476): rende in app la
 * checklist delle novita' 784-794 (passi 475+478), finora solo logica
 * pura senza schermata. Durante la sessione remota concordata sul
 * S25 ogni voce si dichiara verificata SOLO dopo la vista reale;
 * le dichiarazioni sono salvate in locale. Senza dichiarazioni:
 * 0 verificate, tutte NON provate, mai presunte.
 */
@Composable
fun RemoteNoveltiesScreen(
    state: RemoteNoveltiesState,
    onBack: () -> Unit = {},
    onDeclareVerified: (String) -> Unit = {},
    onRemoveVerified: (String) -> Unit = {},
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Checklist verifica remota", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Dichiara una voce verificata solo dopo averla guardata a vista sul dispositivo " +
                        "nella sessione remota concordata. La checklist preparata non verifica nulla da sola.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            state.items.forEach { item ->
                val isVerified = item.itemId in state.verifiedIds
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("${item.itemId} · ${item.release} · ${item.title}", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Da guardare: ${item.whatToCheck}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    Text("Atteso: ${item.expected}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text(if (isVerified) "${item.itemId}: DICHIARATA VERIFICATA A VISTA" else "${item.itemId}: NON provata",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                        if (isVerified) {
                            Button(onClick = { onRemoveVerified(item.itemId) }) { Text("Rimuovi") }
                        } else {
                            Button(onClick = { onDeclareVerified(item.itemId) }) { Text("Dichiara verificata") }
                        }
                    }
                }
            }
        }
    }
}
