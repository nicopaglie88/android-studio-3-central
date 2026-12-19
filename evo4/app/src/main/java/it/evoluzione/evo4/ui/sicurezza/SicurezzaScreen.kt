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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Sicurezza / Blocco app» (checklist P0-36, P1-06, P1-36):
 * blocco opt-in con PIN (solo hash con salt conservato) o biometria
 * (attiva solo se il dispositivo la dichiara disponibile), timeout di
 * blocco automatico, disattivazione solo con credenziale corretta.
 * Dichiarato in UI: il gate di apertura e il prompt biometrico di
 * sistema non sono ancora collegati — qui si salvano le preferenze,
 * nessun blocco viene simulato all'apertura.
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Sicurezza", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(state.sessionNote, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Il gate di apertura e il prompt biometrico di sistema non sono ancora collegati: qui salvi le tue preferenze, nessun blocco all'apertura viene simulato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("PIN (4-6 cifre)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Del PIN viene conservato solo l'hash con salt, mai il PIN in chiaro. I PIN banali (cifre uguali o sequenze) sono rifiutati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(pin, { pin = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Nuovo PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(confirm, { confirm = it.filter { c -> c.isDigit() }.take(6) },
                    label = { Text("Conferma PIN") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Text("Imposta PIN", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSetupPin(pin, confirm); pin = ""; confirm = "" })
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Metodo e blocco automatico", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Biometria: ${if (state.biometricAvailable) "disponibile su questo dispositivo" else "non disponibile su questo dispositivo"} · Metodo attuale: ${lockMethodLabel(state.prefs.method)}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(8.dp))
                Text("Usa impronta / biometria", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSelectBiometria() })
                Spacer(Modifier.height(10.dp))
                AutoLock.entries.forEach { auto ->
                    Text(
                        "${if (state.prefs.autoLock == auto) "● " else "○ "}${autoLockLabel(auto)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (state.prefs.autoLock == auto) EvoTokens.Gold else EvoTokens.Silver,
                        modifier = Modifier.fillMaxWidth().clickable { onSetAutoLock(auto) }.padding(vertical = 4.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Disattiva blocco", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Con il metodo PIN serve il PIN corretto; la disattivazione non chiude la sessione e non cancella la cache.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                if (state.prefs.method == LockMethod.PIN) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(disablePin, { disablePin = it.filter { c -> c.isDigit() }.take(6) },
                        label = { Text("PIN attuale") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                Text("Disattiva blocco", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                    modifier = Modifier.clickable {
                        onDisableLock(if (state.prefs.method == LockMethod.PIN) disablePin else null)
                        disablePin = ""
                    })
            }
        }
    }
}
