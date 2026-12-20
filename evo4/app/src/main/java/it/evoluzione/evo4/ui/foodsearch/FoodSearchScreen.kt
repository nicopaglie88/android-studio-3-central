package it.evoluzione.evo4.ui.foodsearch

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
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Ricerca alimenti» (checklist P1-17): ricerca SOLO nel
 * catalogo locale (in app: gli alimenti associati ai codici del
 * catalogo barcode su questo dispositivo), con recenti (tetto
 * dichiarato) e preferiti salvati in locale. ONESTA': nessuna
 * ricerca in rete e nessun alimento inventato; gli alimenti del
 * diario Room non sono ancora collegati come fonte del catalogo
 * e l'uso di un alimento qui lo registra solo nei recenti, senza
 * fingere un inserimento nel diario.
 */
@Composable
fun FoodSearchScreen(
    state: FoodSearchUiState,
    onBack: () -> Unit = {},
    onSearch: (String) -> Unit = {},
    onUseFood: (String) -> Unit = {},
    onToggleFavorite: (String) -> Unit = {},
) {
    var query by remember { mutableStateOf("") }
    val lastSearch = state.lastSearch
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Ricerca alimenti", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "La ricerca avviene solo nel catalogo locale: gli alimenti associati ai " +
                        "codici nella sezione Barcode di questo dispositivo. Nessuna ricerca " +
                        "in rete e nessun alimento inventato; gli alimenti del diario non " +
                        "sono ancora collegati come fonte del catalogo. Preferiti e recenti " +
                        "sono salvati in locale su questo dispositivo.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(8.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Cerca un alimento", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = query, onValueChange = { query = it },
                    label = { Text("Nome o marca dell'alimento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Button(onClick = { onSearch(query) }) { Text("Cerca nel catalogo locale") }
                Spacer(Modifier.height(6.dp))
                Text("Maiuscole e accenti sono ignorati («yogurt» trova «Yogùrt»); l'ordine e': nome esatto, prefisso, contenuto, marca, con i preferiti prima a parita' di rango.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                if (lastSearch != null) {
                    Spacer(Modifier.height(10.dp))
                    Text(lastSearch.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(6.dp))
                    lastSearch.results.forEach { food ->
                        FoodRow(food, state.isFavorite(food.foodName), onUseFood, onToggleFavorite)
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Recenti", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.recentFoods.isEmpty()) {
                    Text("Nessun recente ancora: usa un alimento dai risultati per registrarlo qui",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.recentFoods.forEach { food ->
                    FoodRow(food, state.isFavorite(food.foodName), onUseFood, onToggleFavorite)
                }
                Spacer(Modifier.height(4.dp))
                Text("Al massimo $MAX_RECENTS recenti: riusare un alimento lo riporta in testa, gli eccedenti piu' vecchi vengono scartati e conteggiati nel messaggio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Preferiti", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.favoriteFoods.isEmpty()) {
                    Text("Nessun preferito ancora: marca un alimento dai risultati o dai recenti",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.favoriteFoods.forEach { food ->
                    FoodRow(food, state.isFavorite(food.foodName), onUseFood, onToggleFavorite)
                }
                Spacer(Modifier.height(4.dp))
                Text("I preferiti compaiono prima nei risultati a parita' di rango di ricerca.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(EvoTokens.Surface).padding(18.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text("«Usa» registra l'alimento nei recenti di questa schermata: non lo inserisce nel diario, che resta il posto dove i pasti vengono composti. Per allargare il catalogo, associa nuovi alimenti ai codici nella sezione Barcode.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}

@Composable
private fun FoodRow(
    food: FoodItemRecord,
    isFavorite: Boolean,
    onUseFood: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
) {
    Column {
        Text(
            food.foodName +
                (food.brand?.let { " · $it" } ?: "") +
                (food.caloriesKcal?.let { " · ${it.toInt()} kcal" } ?: " · kcal non dichiarate") +
                (food.quantity?.let { " · ${it.toInt()} ${food.quantityUnit ?: ""}" } ?: ""),
            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { onUseFood(food.foodName) }) { Text("Usa") }
            Button(onClick = { onToggleFavorite(food.foodName) }) {
                Text(if (isFavorite) "Rimuovi dai preferiti" else "Preferito")
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
