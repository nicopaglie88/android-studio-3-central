package it.evoluzione.evo4.ui.sicurezza

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Sicurezza / Blocco app» (checklist P0-36, P1-06, P1-36):
 * blocco opt-in con PIN (solo hash con salt conservato) o biometria
 * (attiva solo se il dispositivo la dichiara disponibile), timeout di
 * blocco automatico, disattivazione solo con credenziale corretta.
 * Dichiarato in UI: il gate di apertura e il prompt biometrico di
 * sistema non sono ancora collegati — qui si salvano le preferenze,
 * nessun blocco viene simulato all'apertura.
 * Densita' (passo 208): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194), di Altro (198), Account (202) e Dettaglio (205).
 */
@Composable
fun SicurezzaScreen(
    state: SicurezzaUiState,
    onBack: () -> Unit = {},
    onSetupPin: (String, String) -> Unit = { _, _ -> },
    onDisableLock: (String?) -> Unit = {},
    onSelectBiometria: () -> Unit = {},
    onSetAutoLock: (AutoLock) -> Unit = {},
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var disablePin by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Sicurezza", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.sessionNote, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Il gate di apertura e il prompt biometrico di sistema non sono ancora collegati: qui salvi le tue preferenze, nessun blocco all'apertura viene simulato.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("PIN (4-6 cifre)", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Del PIN viene conservato solo l'hash con salt, mai il PIN in chiaro. I PIN banali (cifre uguali o sequenze) sono rifiutati.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Nuovo PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(confirm, { confirm = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Conferma PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Imposta PIN", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSetupPin(pin, confirm); pin = ""; confirm = "" })
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Metodo e blocco automatico", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(
                    "Biometria: ${if (state.biometricAvailable) "disponibile su questo dispositivo" else "non disponibile su questo dispositivo"} · Metodo attuale: ${lockMethodLabel(state.prefs.method)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Usa impronta / biometria", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSelectBiometria() })
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                AutoLock.entries.forEach { auto ->
                    Text(
                        "${if (state.prefs.autoLock == auto) "● " else "○ "}${autoLockLabel(auto)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                        color = if (state.prefs.autoLock == auto) EvoTokens.Gold else EvoTokens.Silver,
                        modifier = Modifier.fillMaxWidth().clickable { onSetAutoLock(auto) }.padding(vertical = AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Disattiva blocco", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Con il metodo PIN serve il PIN corretto; la disattivazione non chiude la sessione e non cancella la cache.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                if (state.prefs.method == LockMethod.PIN) {
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(disablePin, { disablePin = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("PIN attuale") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text("Disattiva blocco", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    modifier = Modifier.clickable {
                        onDisableLock(if (state.prefs.method == LockMethod.PIN) disablePin else null)
                        disablePin = ""
                    })
            }
        }
    }
}
