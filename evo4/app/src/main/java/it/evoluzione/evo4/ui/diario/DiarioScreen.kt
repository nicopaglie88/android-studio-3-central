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
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Diario — NUOVO LAYOUT (passo 484, mockup approvato «04-Diario-EVO4.png»):
 * intestazione + totali giornata, UNA sola azione in alto («+ Aggiungi
 * pasto»), pagina centrale = RIEPILOGO PASTI a sei slot in ordine fisso
 * con somme per pasto e TOTALE GIORNATA. «Aggiungi pasto» apre due
 * opzioni: (1) CHAT (testo/fotocamera/foto-screen via OCR, pasto
 * riconosciuto dal testo); (2) LISTA PASTI -> per pasto: Manuale (modulo
 * con ricerca 477), Codice a barre (scanner esistente), Chat col pasto
 * fissato. La chat compare sempre (stato pubblicato dai dati locali,
 * correzione 483 invariata). Somme solo da voci reali salvate.
 */
@Composable
fun DiarioScreen(
    state: DiarioState,
    selectedMealId: String?,
    foodChatState: it.evoluzione.evo4.ui.foodchat.FoodChatUiState? = null,
    onFoodChatAnalyze: (String) -> Unit = {},
    onFoodChatAnalyzeFixed: (String, String?) -> Unit = { t, _ -> onFoodChatAnalyze(t) },
    onFoodChatAnalyzePhoto: (List<String>) -> Unit = {},
    onFoodChatAnalyzePhotoFixed: (List<String>, String?) -> Unit = { b, _ -> onFoodChatAnalyzePhoto(b) },
    // Lotto 655: foto + EAN dalla scansione barcode dedicata.
    onFoodChatAnalyzePhotoBarcode: (List<String>, String?) -> Unit = { b, _ -> onFoodChatAnalyzePhoto(b) },
    onFoodChatAnalyzePhotoBarcodeFixed: (List<String>, String?, String?) -> Unit = { b, _, _ -> onFoodChatAnalyzePhoto(b) },
    // Lotto 657: foto completa (blocchi, EAN, base64, mime) per il livello Gemini.
    onFoodChatAnalyzePhotoFull: (List<String>, String?, String?, String?) -> Unit = { b, ean, _, _ -> onFoodChatAnalyzePhotoBarcode(b, ean) },
    onFoodChatAnalyzePhotoFullFixed: (List<String>, String?, String?, String?, String?) -> Unit = { b, fixed, ean, _, _ -> onFoodChatAnalyzePhotoBarcodeFixed(b, fixed, ean) },
    onFoodChatQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onFoodChatManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onFoodChatRemove: (Int) -> Unit = {},
    onFoodChatConfirm: (String) -> Unit = {},
    onFoodChatSearchWeb: (Int) -> Unit = {},
    onFoodChatConfirmWeb: (Int) -> Unit = {},
    onFoodChatRejectWeb: (Int) -> Unit = {},
    onFoodChatSelectWeb: (Int, Int) -> Unit = { _, _ -> },
    onFoodChatRemovePhoto: (Int) -> Unit = {},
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
    onOpenBarcode: () -> Unit = {},
) {
    var showAddPanel by remember { mutableStateOf(false) }
    var listMealCode by remember { mutableStateOf<String?>(null) }
    var listMethod by remember { mutableStateOf<String?>(null) }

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
            Text("Oggi ${state.dayTotalText}", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
            state.residualText?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim) }

            // UNA sola azione in alto: il tasto grande «+ Aggiungi pasto».
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(EvoTokens.Primary)
                    .clickable { showAddPanel = !showAddPanel }
                    .padding(vertical = 15.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Text("＋ Aggiungi pasto", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Bg, fontWeight = FontWeight.Bold)
            }

            if (showAddPanel) {
                // OPZIONE 1 · CHAT
                Text("Opzione 1 · Chat", style = MaterialTheme.typography.titleSmall,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                foodChatState?.let { chat ->
                    // Lotto 612 (E4): il pasto scelto nella Lista pasti
                    // lega ANCHE questa chat (opzione 1), non solo la chat
                    // dell'opzione 2: un pasto gia' scelto non si richiede
                    // mai nel testo.
                    it.evoluzione.evo4.ui.foodchat.FoodChatCard(chat,
                        onAnalyze = { t -> if (listMealCode != null) onFoodChatAnalyzeFixed(t, listMealCode) else onFoodChatAnalyze(t) },
                        onAnalyzePhoto = { b -> if (listMealCode != null) onFoodChatAnalyzePhotoFixed(b, listMealCode) else onFoodChatAnalyzePhoto(b) },
                        onAnalyzePhotoWithBarcode = { b, ean -> if (listMealCode != null) onFoodChatAnalyzePhotoBarcodeFixed(b, listMealCode, ean) else onFoodChatAnalyzePhotoBarcode(b, ean) },
                        onAnalyzePhotoFull = { b, ean, b64, mime -> if (listMealCode != null) onFoodChatAnalyzePhotoFullFixed(b, listMealCode, ean, b64, mime) else onFoodChatAnalyzePhotoFull(b, ean, b64, mime) },
                        onSetQuantity = onFoodChatQuantity,
                        onSetManual = onFoodChatManual,
                        onRemoveLine = onFoodChatRemove,
                        onConfirm = onFoodChatConfirm,
                        onSearchWeb = onFoodChatSearchWeb,
                        onConfirmWeb = onFoodChatConfirmWeb,
                        onRejectWeb = onFoodChatRejectWeb,
                        onSelectWebProposal = onFoodChatSelectWeb,
                        onRemovePhoto = onFoodChatRemovePhoto,
                        fixedMealType = listMealCode)
                }

                // OPZIONE 2 · LISTA PASTI
                Text("Opzione 2 · Lista pasti", style = MaterialTheme.typography.titleSmall,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    MEAL_TYPES.forEach { (code, label) ->
                        Row(Modifier.fillMaxWidth().clickable {
                            listMealCode = code; listMethod = null
                        }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(label, style = MaterialTheme.typography.bodyLarge,
                                color = if (listMealCode == code) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = FontWeight.Bold)
                            Text("›", style = MaterialTheme.typography.bodyLarge, color = EvoTokens.Primary)
                        }
                    }
                    val chosen = listMealCode
                    if (chosen != null) {
                        Text("Come inserisci in ${mealTypeLabel(chosen)}?",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                            listOf("manuale" to "Manuale", "barcode" to "Codice a barre", "chat" to "Chat").forEach { (m, l) ->
                                Text(l, style = MaterialTheme.typography.bodyMedium,
                                    color = if (listMethod == m) EvoTokens.Primary else EvoTokens.SilverDim,
                                    fontWeight = if (listMethod == m) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.clickable {
                                        if (m == "barcode") onOpenBarcode() else listMethod = m
                                    })
                            }
                        }
                    }
                }
                if (listMethod == "chat" && listMealCode != null) {
                    foodChatState?.let { chat ->
                        it.evoluzione.evo4.ui.foodchat.FoodChatCard(chat,
                            onAnalyze = { t -> onFoodChatAnalyzeFixed(t, listMealCode) },
                            onAnalyzePhoto = { b -> onFoodChatAnalyzePhotoFixed(b, listMealCode) },
                            onAnalyzePhotoWithBarcode = { b, ean -> onFoodChatAnalyzePhotoBarcodeFixed(b, listMealCode, ean) },
                            onAnalyzePhotoFull = { b, ean, b64, mime -> onFoodChatAnalyzePhotoFullFixed(b, listMealCode, ean, b64, mime) },
                            onSetQuantity = onFoodChatQuantity,
                            onSetManual = onFoodChatManual,
                            onRemoveLine = onFoodChatRemove,
                            onConfirm = onFoodChatConfirm,
                            onSearchWeb = onFoodChatSearchWeb,
                            onConfirmWeb = onFoodChatConfirmWeb,
                            onRejectWeb = onFoodChatRejectWeb,
                            onSelectWebProposal = onFoodChatSelectWeb,
                            onRemovePhoto = onFoodChatRemovePhoto,
                            fixedMealType = listMealCode)
                    }
                }
                if (listMethod == "manuale" && listMealCode != null) {
                    val targetCode = listMealCode!!
                    // Il pasto bersaglio: esistente -> selezionato; assente -> creato una volta.
                    androidx.compose.runtime.LaunchedEffect(targetCode, state.meals.size) {
                        val existing = state.meals.firstOrNull { it.mealType == targetCode }
                        if (existing != null) onSelectMeal(existing.backendId) else onAddMeal(targetCode)
                    }
                    ManualItemForm(itemSearchState, onItemSearch, onItemSelectResult, onAddItem)
                }
            }

            // PAGINA CENTRALE = RIEPILOGO PASTI (sei slot, ordine fisso)
            Text("RIEPILOGO PASTI", style = MaterialTheme.typography.labelLarge,
                color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
            state.summary.forEach { slot ->
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(slot.label, style = MaterialTheme.typography.titleMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        if (slot.canRemoveMeal) {
                            Text("rimuovi pasto", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                                modifier = Modifier.clickable { onRemoveMeal(slot.meal!!.backendId) })
                        }
                    }
                    if (slot.isEmpty) {
                        Text("Nessuna voce", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    } else {
                        slot.items.forEachIndexed { index, item ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${item.foodName} · ${itemDetail(item)}",
                                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                                Text("${fmtIntIT(item.caloriesKcal ?: 0.0)} kcal · P ${fmtIntIT(item.proteinG ?: 0.0)} · C ${fmtIntIT(item.carbohydrateG ?: 0.0)} · G ${fmtIntIT(item.fatG ?: 0.0)}",
                                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                            }
                            val mealId = slot.meal?.backendId
                            if (mealId != null) {
                                Text("rimuovi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                                    modifier = Modifier.clickable { onRemoveItem(mealId, index) })
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Totale ${slot.label.lowercase()}", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        Text(slot.totalsText, style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    }
                }
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(EvoTokens.Surface).padding(12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("TOTALE GIORNATA", style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                    Text(state.dayTotalText, style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/** Modulo manuale «Aggiungi voce al pasto» con la ricerca del passo 477 (riusata, non duplicata). */
@Composable
private fun ManualItemForm(
    itemSearchState: DiarioItemSearchState?,
    onItemSearch: (String) -> Unit,
    onItemSelectResult: (Int, Boolean, Double?) -> Unit,
    onAddItem: (foodName: String, quantity: Double?, unit: String?, kcal: Double?,
                protein: Double?, carbs: Double?, fat: Double?) -> Unit,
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

    androidx.compose.runtime.LaunchedEffect(itemSearchState?.fillId) {
        val fill = itemSearchState?.fill ?: return@LaunchedEffect
        if ((itemSearchState?.fillId ?: 0) == 0) return@LaunchedEffect
        itemName = fill.foodName
        itemKcal = fmt(fill.kcal)
        itemProtein = fmt(fill.proteinG)
        itemCarbs = fmt(fill.carbsG)
        itemFat = fmt(fill.fatG)
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text("Aggiungi voce al pasto", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        OutlinedTextField(itemName, { itemName = it }, label = { Text("Alimento") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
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
