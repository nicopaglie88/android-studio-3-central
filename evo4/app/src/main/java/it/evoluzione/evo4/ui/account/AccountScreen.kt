package it.evoluzione.evo4.ui.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Account»: testata con lo stato REALE della sessione (passo
 * 407: attiva e per chi, quando la sessione Auth e' valida), form di
 * accesso reale (passo 352) e catalogo pulito da AccountLogic: accesso
 * email in primo piano, altre opzioni raggruppate in una sola voce.
 * Densita' (passo 202): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194) e di Altro (passo 198).
 */
@Composable
fun AccountScreen(
    state: AccountUiState,
    onBack: () -> Unit = {},
    authState: AccountAuthUiState? = null,
    onSignIn: (String, String) -> Unit = { _, _ -> },
    onSignOut: () -> Unit = {},
) {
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
            if (authState != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Accesso", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(authState.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    authState.message?.let { msg ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Gold)
                    }
                    if (authState.hasValidSession) {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Esci (cancella la sessione da questo dispositivo)", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                            modifier = Modifier.clickable { onSignOut() })
                    } else if (authState.configured) {
                        var email by remember { mutableStateOf("") }
                        var password by remember { mutableStateOf("") }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        OutlinedTextField(email, { email = it }, label = { Text("Email") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(if (authState.signingIn) "Accesso in corso…" else "Accedi",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary,
                            modifier = Modifier.clickable(enabled = authState.canSignIn) { onSignIn(email, password) })
                    }
                }
            }
            state.capabilities.forEach { capability ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    // Lotto 785 (E57, quadro C.8): stato su riga propria
                    // sotto l'etichetta, mai compresso in coda alla stessa
                    // riga (stesso difetto di C.2 in Evoluzione).
                    Text(capability.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(if (capability.available) "Apri ›" else "Non ancora disponibile",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                        color = if (capability.available) EvoTokens.Primary else EvoTokens.SilverDim)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(capability.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    // Passo 407: la voce contenitore elenca le opzioni raggruppate (nessuna persa).
                    capability.groupedLabels.forEach { grouped ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("· $grouped", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                }
            }
        }
    }
}
