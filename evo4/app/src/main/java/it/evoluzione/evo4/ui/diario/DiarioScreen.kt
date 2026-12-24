package it.evoluzione.evo4.ui.diario

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Diario di oggi: pasti con voci e totali, residuo solo con fabbisogno reale,
 * aggiunta pasto (tipo) e voce (nome/quantita'/kcal/macro) con persistenza
 * immediata su Room via DiarioViewModel. Validazioni in DiarioLogic
 * (verificata su host). Token SPEC-HOME, raggi 20dp.
 */
@Composable
fun DiarioScreen(
    state: DiarioState,
    selectedMealId: String?,
    foodChatState: it.evoluzione.evo4.ui.foodchat.FoodChatUiState? = null,
    onFoodChatAnalyze: (String) -> Unit = {},
    onFoodChatQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onFoodChatManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onFoodChatRemove: (Int) -> Unit = {},
    onFoodChatConfirm: (String) -> Unit = {},
    onFoodChatSearchWeb: (Int) -> Unit = {},
    onFoodChatConfirmWeb: (Int) -> Unit = {},
    onFoodChatRejectWeb: (Int) -> Unit = {},
    onFoodChatSelectWeb: (Int, Int) -> Unit = { _, _ -> },
    itemSearchState: DiarioItemSearchState? = null,
    onItemSearch: (String) -> Unit = {},
    onItemSelectResult: (Int, Boolean, Double?) -> Unit = { _, _, _ -> },
    onBack: () -> Unit = {},
    onAddMeal: (String) -> Unit = {},
    onSelectMeal: (String) -> Unit = {},
    onAddItem: (foodName: String, quantity: Double?, unit: String?, kcal: Double?,
                protein: Double?, carbs: Double?, fat: Double?) -> Unit =
        { _, _, _, _, _, _, _ -> },
    onRemoveItem: (mealId: String, itemIndex: Int) -> Unit = { _, _ -> },
    onRemoveMeal: (String) -> Unit = {},
) {
    var itemName by remember { mutableStateOf("") }
    var itemQty by remember { mutableStateOf("") }
    var itemKcal by remember { mutableStateOf("") }
    var itemProtein by remember { mutableStateOf("") }
    var itemCarbs by remember { mutableStateOf("") }
    var itemFat by remember { mutableStateOf("") }

    fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    fun fmt(v: Double?): String = when {
        v == null -> ""
        v == v.toLong().toDouble() -> v.toLong().toString()
        else -> ((v * 10).toLong() / 10.0).toString()
    }

    // Passo 477: un risultato scelto nella ricerca compila i campi del modulo.
    androidx.compose.runtime.LaunchedEffect(itemSearchState?.fillId) {
        val fill = itemSearchState?.fill ?: return@LaunchedEffect
        if ((itemSearchState?.fillId ?: 0) == 0) return@LaunchedEffect
        itemName = fill.foodName
        itemKcal = fmt(fill.kcal)
        itemProtein = fmt(fill.proteinG)
        itemCarbs = fmt(fill.carbsG)
        itemFat = fmt(fill.fatG)
    }

    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text("Diario di oggi", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.header, style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
            state.totalsText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }
            state.residualText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }
            state.emptyText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver) }

            foodChatState?.let { chat ->
                it.evoluzione.evo4.ui.foodchat.FoodChatCard(chat,
                    onAnalyze = onFoodChatAnalyze,
                    onSetQuantity = onFoodChatQuantity,
                    onSetManual = onFoodChatManual,
                    onRemoveLine = onFoodChatRemove,
                    onConfirm = onFoodChatConfirm,
                    onSearchWeb = onFoodChatSearchWeb,
                    onConfirmWeb = onFoodChatConfirmWeb,
                    onRejectWeb = onFoodChatRejectWeb,
                    onSelectWebProposal = onFoodChatSelectWeb)
            }

            state.meals.forEach { meal ->
                val isSelected = meal.backendId == selectedMealId
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(if (isSelected) EvoTokens.SurfaceAlt else EvoTokens.Surface)
                        .clickable { onSelectMeal(meal.backendId) }.padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(mealTypeLabel(meal.mealType), style = MaterialTheme.typography.titleMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text("rimuovi pasto", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.clickable { onRemoveMeal(meal.backendId) })
                    }
                    Text(mealSummary(meal), style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    meal.items.forEachIndexed { index, item ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${item.foodName} — ${itemDetail(item)}",
                                style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                            Text("rimuovi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                                modifier = Modifier.clickable { onRemoveItem(meal.backendId, index) })
                        }
                    }
                    if (meal.items.isEmpty()) Text("Nessuna voce: aggiungi la prima qui sotto",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Nuovo pasto", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    MEAL_TYPES.forEach { (code, label) ->
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onAddMeal(code) })
                    }
                }
            }

            if (state.meals.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Aggiungi voce al pasto selezionato", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(itemName, { itemName = it }, label = { Text("Alimento") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    // Passo 477: dal campo Alimento parte la STESSA ricerca della chat
                    // alimenti (database integrato/storico, poi Open Food Facts in
                    // automatico); il risultato scelto compila i campi qui sotto,
                    // che restano modificabili a mano prima del salvataggio.
                    Text("CERCA ALIMENTO", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            if (itemName.isNotBlank()) onItemSearch(itemName)
                        })
                    itemSearchState?.statusText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    itemSearchState?.localResults?.forEachIndexed { idx, r ->
                        Text("${r.foodName}${r.brand?.let { b -> " · $b" } ?: ""} — ${fmt(r.caloriesKcal)} kcal/100 g",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                            modifier = Modifier.clickable { onItemSelectResult(idx, false, num(itemQty)) })
                    }
                    itemSearchState?.webResults?.forEachIndexed { idx, r ->
                        Text("${r.foodName}${r.brand?.let { b -> " · $b" } ?: ""} — ${fmt(r.caloriesKcal)} kcal/100 g (rete)",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                            modifier = Modifier.clickable { onItemSelectResult(idx, true, num(itemQty)) })
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        OutlinedTextField(itemQty, { itemQty = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("Quantita' g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(itemKcal, { itemKcal = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("kcal") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        OutlinedTextField(itemProtein, { itemProtein = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("Proteine g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(itemCarbs, { itemCarbs = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("Carb. g") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(itemFat, { itemFat = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("Grassi g") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text("Aggiungi voce", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                        fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                            if (itemName.isNotBlank()) {
                                onAddItem(itemName, num(itemQty), if (itemQty.isBlank()) null else "g",
                                    num(itemKcal), num(itemProtein), num(itemCarbs), num(itemFat))
                                itemName = ""; itemQty = ""; itemKcal = ""; itemProtein = ""; itemCarbs = ""; itemFat = ""
                            }
                        })
                }
            }
        }
    }
}
