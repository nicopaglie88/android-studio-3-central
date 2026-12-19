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
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Schermata «Misura / Acqua» (foglio rapido «+», SPEC-HOME §2.8): pesata di
 * oggi su daily weight_kg e aggiunta acqua su water_liters, entrambe reali
 * su Room via MisuraViewModel. La nota libera e' dichiarata non disponibile
 * (nessun contenitore note nel backend): mai un campo che non salva nulla.
 * Token SPEC, card raggio 20dp.
 */
@Composable
fun MisuraScreen(
    state: MisuraState,
    focusWater: Boolean = false,
    onBack: () -> Unit = {},
    onSaveWeight: (String) -> Unit = {},
    onAddWater: (String) -> Unit = {},
) {
    var weight by remember(state.weightKg) { mutableStateOf("") }
    var waterMl by remember(state.waterLiters) { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text(if (focusWater) "Acqua" else "Misura", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("PESO DI OGGI", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(state.weightLabel, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = weight, onValueChange = { weight = it },
                    label = { Text("Peso (kg, es. 82,4)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onSaveWeight(weight) },
                    colors = ButtonDefaults.buttonColors(containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp),
                ) { Text("Salva pesata", fontWeight = FontWeight.Bold) }
                Text("Una seconda pesata oggi sostituisce la prima: nessun duplicato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("ACQUA DI OGGI", style = MaterialTheme.typography.labelLarge,
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(state.waterLabel, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = waterMl, onValueChange = { waterMl = it },
                    label = { Text("Aggiungi acqua (ml, es. 250)") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onAddWater(waterMl) },
                    colors = ButtonDefaults.buttonColors(containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary),
                    shape = RoundedCornerShape(14.dp), modifier = Modifier.height(48.dp),
                ) { Text("Aggiungi acqua", fontWeight = FontWeight.Bold) }
                Text("L'aggiunta si somma al totale di oggi gia' registrato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Text(NOTE_UNAVAILABLE_TEXT, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
    }
}
