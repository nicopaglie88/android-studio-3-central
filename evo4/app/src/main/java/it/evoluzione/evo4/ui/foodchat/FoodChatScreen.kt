package it.evoluzione.evo4.ui.foodchat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Card CHAT ALIMENTI dentro il Diario: testo libero (scritto o dettato con
 * la tastiera), analisi contro il database integrato, proposta con quantita'
 * modificabili, valori a mano per i cibi non trovati, conferma che salva il
 * pasto nel diario e i nuovi alimenti nel database locale. Nessuna ricerca
 * in rete, dichiarato. Logica pura in FoodChatLogic (verificata su host).
 */
@Composable
fun FoodChatCard(
    state: FoodChatUiState,
    onAnalyze: (String) -> Unit = {},
    onSetQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onSetManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onRemoveLine: (Int) -> Unit = {},
    onConfirm: (String) -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("lunch") }
    fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
            .background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text("Chat alimenti", style = MaterialTheme.typography.titleMedium,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Text("Database integrato: ${state.catalogSize} alimenti (storico + catalogo locale). " +
            "Nessuna ricerca in rete: i cibi nuovi si inseriscono a mano e restano salvati.",
            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        OutlinedTextField(text, { text = it },
            label = { Text("Cibi, es. 200 g riso, 150 g pollo, 10 g olio") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Text("Analizza", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
            fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onAnalyze(text) })
        state.parseStatus?.let {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        state.lines.forEachIndexed { index, line ->
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(line.requestedName, style = MaterialTheme.typography.bodyMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Text("rimuovi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                    modifier = Modifier.clickable { onRemoveLine(index) })
            }
            Text(line.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            line.caloriesKcal?.let {
                Text("${fmtIntIT(it)} kcal · P ${fmtIntIT(line.proteinG ?: 0.0)}g · " +
                    "C ${fmtIntIT(line.carbohydrateG ?: 0.0)}g · G ${fmtIntIT(line.fatG ?: 0.0)}g",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
            }
            var qtyText by remember(line.quantityG, index) { mutableStateOf(line.quantityG.toString().replace('.', ',')) }
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                OutlinedTextField(qtyText, { qtyText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Quantita' g") }, singleLine = true, modifier = Modifier.weight(1f))
                Text("Applica", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { onSetQuantity(index, num(qtyText)) })
            }
            if (!line.ready) {
                var mKcal by remember(index) { mutableStateOf("") }
                var mP by remember(index) { mutableStateOf("") }
                var mC by remember(index) { mutableStateOf("") }
                var mF by remember(index) { mutableStateOf("") }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    OutlinedTextField(mKcal, { mKcal = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("kcal/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(mP, { mP = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("P/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(mC, { mC = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("C/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(mF, { mF = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("G/100g") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Text("Salva valori", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                        onSetManual(index, num(mKcal), num(mP), num(mC), num(mF))
                    })
            }
        }
        state.totalsText?.let {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        }
        if (state.lines.isNotEmpty()) {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                MEAL_TYPES.forEach { (code, label) ->
                    Text(label, style = MaterialTheme.typography.bodyMedium,
                        color = if (code == mealType) EvoTokens.Primary else EvoTokens.SilverDim,
                        fontWeight = if (code == mealType) FontWeight.Bold else FontWeight.Normal,
                        modifier = Modifier.clickable { mealType = code })
                }
            }
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text("Salva pasto nel diario", style = MaterialTheme.typography.bodyMedium,
                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onConfirm(mealType) })
        }
        state.savedMessage?.let {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
    }
}
