package it.evoluzione.evo4.ui.account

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
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Account» (checklist Account/Auth): stato onesto NOT_CONNECTED,
 * sessione salvata dichiarata per quello che e' (mai «attiva» senza server)
 * e catalogo funzioni con disponibilita' reale da AccountLogic
 * (host-verificata). Nessun form di accesso attivo finche' l'Auth
 * Supabase non e' collegata: nessun accesso simulato.
 * Densita' (passo 202): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194) e di Altro (passo 198).
 */
@Composable
fun AccountScreen(state: AccountUiState, onBack: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Account", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.sessionText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            state.capabilities.forEach { capability ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Row {
                        Text(capability.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(if (capability.available) "Apri ›" else "Non ancora disponibile",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                            color = if (capability.available) EvoTokens.Primary else EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(capability.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                }
            }
        }
    }
}
