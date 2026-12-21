package it.evoluzione.evo4.ui.copiapasti

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Copia pasti e template» (checklist P1-16): i template
 * nascono solo da un pasto reale con voci e sono salvati in locale;
 * la copia e' esatta, con gli stessi valori dell'originale (i campi
 * assenti restano assenti, mai stimati) e una data di destinazione
 * validata come data reale. ONESTA': la lettura dei pasti dal
 * diario Room e la scrittura della copia nel diario non sono ancora
 * collegate — qui il pasto sorgente si compone con voci dichiarate
 * e la copia viene preparata e mostrata, senza fingere salvataggi.
 */
@Composable
fun MealCopyScreen(
    state: MealCopyUiState,
    onBack: () -> Unit = {},
    onAddItem: (String, Double?, String?, Double?, Double?, Double?, Double?, Double?, String?) -> Unit =
        { _, _, _, _, _, _, _, _, _ -> },
    onRemoveItem: (Int) -> Unit = {},
    onSetMealType: (String) -> Unit = {},
    onCopySource: (String) -> Unit = {},
    onSaveTemplate: (String) -> Unit = {},
    onApplyTemplate: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onRemoveTemplate: (String) -> Unit = {},
) {
    var foodName by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("") }
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf("") }
    var carbs by remember { mutableStateOf("") }
    var fat by remember { mutableStateOf("") }
    var fiber by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }
    var templateName by remember { mutableStateOf("") }
    val lastCopy = state.lastCopy
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Copia pasti e template", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "I template sono salvati in locale su questo dispositivo. La lettura dei pasti " +
                        "reali dal diario e la scrittura della copia nel diario non sono ancora " +
                        "collegate: qui componi il pasto sorgente con voci dichiarate e la copia " +
                        "viene preparata e mostrata, senza fingere un salvataggio nel diario.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Pasto sorgente", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.sourceStatusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    MEAL_COPY_TYPES.forEach { type ->
                        val selected = state.sourceMealType == type
                        Text(
                            mealTypeLabel(type),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) EvoTokens.Gold else EvoTokens.SilverDim,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.clickable { onSetMealType(type) })
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.sourceItems.forEachIndexed { index, item ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Text(
                            "${item.foodName} · ${item.quantity?.toInt() ?: "—"} ${item.quantityUnit ?: ""}" +
                                (item.caloriesKcal?.let { " · ${it.toInt()} kcal" } ?: " · kcal non dichiarate"),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.weight(1f))
                        Button(onClick = { onRemoveItem(index) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
                OutlinedTextField(value = foodName, onValueChange = { foodName = it },
                    label = { Text("Nome alimento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = quantity, onValueChange = { quantity = it },
                    label = { Text("Quantita' (obbligatoria)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = unit, onValueChange = { unit = it },
                    label = { Text("Unita' (es. g, facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = kcal, onValueChange = { kcal = it },
                    label = { Text("Energia kcal (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = protein, onValueChange = { protein = it },
                    label = { Text("Proteine g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = carbs, onValueChange = { carbs = it },
                    label = { Text("Carboidrati g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = fat, onValueChange = { fat = it },
                    label = { Text("Grassi g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = fiber, onValueChange = { fiber = it },
                    label = { Text("Fibre g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = brand, onValueChange = { brand = it },
                    label = { Text("Marca (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = {
                    fun opt(text: String): Double? =
                        if (text.isBlank()) null
                        else text.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
                    onAddItem(foodName, opt(quantity), unit, opt(kcal), opt(protein),
                        opt(carbs), opt(fat), opt(fiber), brand)
                }) { Text("Aggiungi voce al pasto") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("I campi vuoti restano non dichiarati nella copia, mai stimati ne' presi da database.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Copia il pasto o salva un template", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = targetDate, onValueChange = { targetDate = it },
                    label = { Text("Data di destinazione (AAAA-MM-GG)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onCopySource(targetDate) }) { Text("Prepara la copia del pasto") }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = templateName, onValueChange = { templateName = it },
                    label = { Text("Nome del template") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onSaveTemplate(templateName) }) { Text("Salva il pasto come template") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("La data viene validata come data di calendario reale: una data impossibile viene rifiutata con il motivo, mai corretta in silenzio. Salvare un template con lo stesso nome sostituisce il precedente, dichiarato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Ultima copia preparata", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (lastCopy == null) {
                    Text("Nessuna copia ancora preparata in questa sessione",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text(
                        "${mealTypeLabel(lastCopy.mealType)} del ${lastCopy.mealDate} · ${lastCopy.items.size} voci · ${lastCopy.totalCaloriesKcal.toInt()} kcal dichiarate",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    lastCopy.items.forEach { item ->
                        Text(
                            "${item.foodName}: " +
                                (item.caloriesKcal?.let { "${it.toInt()} kcal" } ?: "kcal non dichiarate"),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Copia esatta dell'originale: nessun valore aggiunto o stimato. Non ancora scritta nel diario reale.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Template salvati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.templates.isEmpty()) {
                    Text("Nessun template salvato: componi un pasto sorgente e salvalo come template",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.templates.forEach { template ->
                    Text(
                        "${template.name} · ${mealTypeLabel(template.mealType)} · ${template.items.size} voci · ${template.totalCaloriesKcal.toInt()} kcal dichiarate",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Button(onClick = { onApplyTemplate(template.name, targetDate, false) }) {
                            Text("Applica nella data")
                        }
                        Button(onClick = { onRemoveTemplate(template.name) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                }
                Text("Applicare un template prepara un pasto nuovo con le sue voci nella data dichiarata qui sopra: data non valida o template assente = rifiuto dichiarato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Copiare un pasto serve a non riscrivere cio' che mangi spesso: la copia conserva voci, quantita' e valori tali e quali. La copia di un'intera giornata e' pronta nella logica (pasti vuoti saltati e conteggiati, ripetizioni senza duplicati) e si colleghera' ai pasti reali quando la lettura dal diario sara' agganciata a questa schermata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
