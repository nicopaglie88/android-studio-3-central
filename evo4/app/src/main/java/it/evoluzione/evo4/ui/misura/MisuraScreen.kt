package it.evoluzione.evo4.ui.misura

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Schermata «Misura / Acqua» (foglio rapido «+», SPEC-HOME §2.8): pesata di
 * oggi su daily weight_kg e aggiunta acqua su water_liters, entrambe reali
 * su Room via MisuraViewModel. La nota libera e' dichiarata non disponibile
 * (nessun contenitore note nel backend): mai un campo che non salva nulla.
 * Token SPEC. Densita' (passo 220): spaziature e testi da AppDensity,
 * stessa griglia della Home (passo 194), di Altro (198), Account (202),
 * Dettaglio (205), Sicurezza (208), Storici (211), Allegati (214) e
 * Seduta (217); raggio pulsanti 14dp SPEC e altezza pulsante 48dp
 * (MIN_TARGET) invariati.
 */
@Composable
fun MisuraScreen(
    state: MisuraState,
    focusWater: Boolean = false,
    onBack: () -> Unit = {},
    onSaveWeight: (String) -> Unit = {},
    onAddWater: (String) -> Unit = {},
) {
    // Lotto 556 (propagazione regola 554): bozza LOCALE nata UNA volta e
    // mai piu' riletta dallo stato salvato: una ripubblicazione di state
    // (salvataggio acqua/peso, ricarica snapshot) non cancella piu' il
    // testo non salvato nell'altro campo; si applica solo ai pulsanti.
    val initialMisuraDrafts = remember { draftsFromMisuraState(state) }
    var weight by remember { mutableStateOf(initialMisuraDrafts.weight) }
    var waterMl by remember { mutableStateOf(initialMisuraDrafts.waterMl) }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text(if (focusWater) "Acqua" else "Misura", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("PESO DI OGGI", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.weightLabel, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(
                    value = weight, onValueChange = { weight = it },
                    label = { Text("Peso (kg, es. 82,4)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(
                    onClick = { onSaveWeight(weight) },
                    colors = ButtonDefaults.buttonColors(containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.height(AppDensity.MIN_TARGET_DP.dp),
                ) { Text("Salva pesata", fontWeight = FontWeight.Bold) }
                Text("Una seconda pesata oggi sostituisce la prima: nessun duplicato.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("ACQUA DI OGGI", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.waterLabel, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(
                    value = waterMl, onValueChange = { waterMl = it },
                    label = { Text("Aggiungi acqua (ml, es. 250)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(
                    onClick = { onAddWater(waterMl) },
                    colors = ButtonDefaults.buttonColors(containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.height(AppDensity.MIN_TARGET_DP.dp),
                ) { Text("Aggiungi acqua", fontWeight = FontWeight.Bold) }
                Text("L'aggiunta si somma al totale di oggi gia' registrato.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            Text(NOTE_UNAVAILABLE_TEXT, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Gold)
        }
    }
}
