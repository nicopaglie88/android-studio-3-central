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
 * la tastiera), analisi contro il database integrato (storico backend
 * completo, passo 361), proposta con quantita' modificabili, ricerca in
 * rete di riserva su Open Food Facts per i cibi non trovati (valori
 * proposti, mai usati senza conferma), valori a mano in alternativa,
 * conferma che salva il pasto nel diario e i nuovi alimenti nel database
 * locale. Logica pura in FoodChatLogic/OpenFoodFactsLogic (host).
 */
@Composable
fun FoodChatCard(
    state: FoodChatUiState,
    onAnalyze: (String) -> Unit = {},
    onSetQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onSetManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onRemoveLine: (Int) -> Unit = {},
    onConfirm: (String) -> Unit = {},
    onSearchWeb: (Int) -> Unit = {},
    onConfirmWeb: (Int) -> Unit = {},
    onRejectWeb: (Int) -> Unit = {},
    onSelectWebProposal: (Int, Int) -> Unit = { _, _ -> },
    fixedMealType: String? = null,
    onPhotoSource: (String) -> Unit = {},
) {
    var text by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("lunch") }
    var showSources by remember { mutableStateOf(false) }
    var inputSource by remember { mutableStateOf("testo") }
    fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
            .background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        // Passo 484: NESSUN blocco informativo iniziale — le specifiche
        // dei database stanno solo nel pannello «Database e fonti ›».
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Chat alimenti", style = MaterialTheme.typography.titleMedium,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text("Database e fonti ›", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showSources = !showSources })
        }
        if (showSources) {
            CHAT_SOURCES_PANEL_LINES.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
        state.historySyncText?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        OutlinedTextField(text, { text = it },
            label = { Text("Cibi, es. postworkout 50g farina avena") },
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
            listOf("testo" to "Testo scritto", "fotocamera" to "Fotocamera", "foto" to "Foto / screen").forEach { (mode, label) ->
                Text(label, style = MaterialTheme.typography.bodyMedium,
                    color = if (inputSource == mode) EvoTokens.Primary else EvoTokens.SilverDim,
                    fontWeight = if (inputSource == mode) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier.clickable { inputSource = mode })
            }
        }
        if (inputSource != "testo") {
            Text(if (inputSource == "fotocamera") "Apri fotocamera (lettura OCR)" else "Scegli foto / screen (lettura OCR)",
                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onPhotoSource(inputSource) })
        }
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
            var editingQty by remember(index) { mutableStateOf(false) }
            if (!line.quantityWasProposed && !editingQty) {
                // Passo 484: quantita' gia' scritta nel messaggio — NON si
                // richiede una seconda volta; si cambia solo con «correggi».
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Text("Quantita' dal messaggio: ${fmtIntIT(line.quantityG)} g",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    Text("correggi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { editingQty = true })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    OutlinedTextField(qtyText, { qtyText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("Quantita' g") }, singleLine = true, modifier = Modifier.weight(1f))
                    Text("Applica", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onSetQuantity(index, num(qtyText)); editingQty = false })
                }
            }
            if (!line.ready && line.webProposal == null) {
                Text(
                    if (state.webSearchingIndex == index) "Ricerca su Open Food Facts in corso…"
                    else "CERCA SU OPEN FOOD FACTS",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { if (state.webSearchingIndex < 0) onSearchWeb(index) })
            }
            if (state.webResultsIndex == index && state.webResults.isNotEmpty()) {
                // Lista risultati reali selezionabili (passo 473):
                // nome ed eventuale marca, kcal e macro per 100 g.
                state.webResults.forEachIndexed { pIndex, proposal ->
                    Column(
                        Modifier.fillMaxWidth().clickable { onSelectWebProposal(index, pIndex) }
                            .padding(vertical = 6.dp),
                    ) {
                        Text(
                            proposal.foodName + (proposal.brand?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text("${fmtIntIT(proposal.caloriesKcal ?: 0.0)} kcal/100g · " +
                            "P ${fmtIntIT(proposal.proteinG ?: 0.0)}g · C ${fmtIntIT(proposal.carbohydrateG ?: 0.0)}g · " +
                            "G ${fmtIntIT(proposal.fatG ?: 0.0)}g — tocca per usare",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
            }
            line.webProposal?.let { proposal ->
                Text("Proposta Open Food Facts: ${proposal.foodName} · " +
                    "${fmtIntIT(proposal.caloriesKcal ?: 0.0)} kcal/100g · " +
                    "P ${fmtIntIT(proposal.proteinG ?: 0.0)}g · C ${fmtIntIT(proposal.carbohydrateG ?: 0.0)}g · " +
                    "G ${fmtIntIT(proposal.fatG ?: 0.0)}g",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Text("Conferma valori", style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onConfirmWeb(index) })
                    Text("Rifiuta", style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.SilverDim,
                        modifier = Modifier.clickable { onRejectWeb(index) })
                }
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
            val effectiveMeal = fixedMealType ?: state.mealType
            if (effectiveMeal != null) {
                Text("Pasto: ${it.evoluzione.evo4.ui.diario.mealTypeLabel(effectiveMeal)}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            } else {
                if (state.mealMissing) {
                    Text("Per quale pasto e'? Sceglilo qui — non lo indovino.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    MEAL_TYPES.forEach { (code, label) ->
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = if (code == mealType) EvoTokens.Primary else EvoTokens.SilverDim,
                            fontWeight = if (code == mealType) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.clickable { mealType = code })
                    }
                }
            }
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text("Salva pasto nel diario", style = MaterialTheme.typography.bodyMedium,
                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onConfirm(effectiveMeal ?: mealType) })
        }
        state.savedMessage?.let {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
    }
}
