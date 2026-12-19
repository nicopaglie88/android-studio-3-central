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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Account» (checklist Account/Auth): stato onesto NOT_CONNECTED,
 * sessione salvata dichiarata per quello che e' (mai «attiva» senza server)
 * e catalogo funzioni con disponibilita' reale da AccountLogic
 * (host-verificata). Nessun form di accesso attivo finche' l'Auth
 * Supabase non e' collegata: nessun accesso simulato.
 */
@Composable
fun AccountScreen(state: AccountUiState, onBack: () -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Account", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(state.sessionText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            state.capabilities.forEach { capability ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
                ) {
                    Row {
                        Text(capability.label, style = MaterialTheme.typography.titleMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(if (capability.available) "Apri ›" else "Non ancora disponibile",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (capability.available) EvoTokens.Primary else EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(capability.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
        }
    }
}
