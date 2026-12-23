package it.evoluzione.evo4.ui.ocrlabel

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
 * Sezione «OCR etichette» (checklist P1-14): le righe di testo lette
 * da uno screenshot o da una foto di etichetta vengono interpretate
 * solo per cio' che e' scritto per 100 g e l'alimento proposto resta
 * in revisione finche' l'utente non lo conferma o corregge; lo
 * scartato e le righe non riconosciute sono conservati. Dal passo
 * 342: importazione dell'alimento revisionato in un pasto vero del
 * diario collegata; qui le righe si incollano o si scrivono a mano
 * (il motore foto e' nella schermata OCR schede).
 */
@Composable
fun OcrLabelScreen(
    state: OcrLabelUiState,
    onBack: () -> Unit = {},
    onInterpret: (List<String>) -> Unit = {},
    onConfirm: () -> Unit = {},
    onCorrect: (String, LabelNutrients) -> Unit = { _, _ -> },
    onDiscard: () -> Unit = {},
    onImportMeal: (String, String, Double?) -> Unit = { _, _, _ -> },
) {
    var importDate by remember { mutableStateOf("") }
    var importMealType by remember { mutableStateOf("snack") }
    var importGrams by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var editName by remember { mutableStateOf("") }
    var editKcal by remember { mutableStateOf("") }
    var editProtein by remember { mutableStateOf("") }
    var editCarbs by remember { mutableStateOf("") }
    var editSugars by remember { mutableStateOf("") }
    var editFat by remember { mutableStateOf("") }
    var editSaturated by remember { mutableStateOf("") }
    var editFiber by remember { mutableStateOf("") }
    var editSalt by remember { mutableStateOf("") }
    var editPortion by remember { mutableStateOf("") }
    val candidate = state.candidate
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("OCR etichette", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.review.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Il candidato e' salvato in revisione su questo dispositivo. Il riconoscitore " +
                        "on-device reale non e' ancora collegato: per ora incolli o scrivi qui sotto le " +
                        "righe dell'etichetta e l'app le interpreta senza inventare nulla.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Leggi un'etichetta", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = rawText, onValueChange = { rawText = it },
                    label = { Text("Righe dell'etichetta, una per riga (nome, Energia … kcal, Proteine … g)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 4)
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onInterpret(rawText.split("\n")) }) { Text("Interpreta righe") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Interpretare sostituisce la revisione precedente. Vengono estratti solo i valori scritti per 100 g: i nutrienti non scritti restano vuoti, mai stimati ne' presi da database; l'energia scritta solo in kJ non viene convertita.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Alimento proposto da revisionare", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (candidate == null) {
                    Text("Nessun alimento proposto: interpreta le righe di un'etichetta qui sopra",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    val n = candidate.nutrients
                    Text(
                        (candidate.name ?: "Nome alimento non letto") + " · " + labelStatusLabel(candidate.status),
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    listOf(
                        "Energia per 100 g" to n.kcalPer100?.let { "${formatLabelNumber(it)} kcal" },
                        "Proteine" to n.proteinG?.let { "${formatLabelNumber(it)} g" },
                        "Carboidrati" to n.carbsG?.let { "${formatLabelNumber(it)} g" },
                        "di cui zuccheri" to n.sugarsG?.let { "${formatLabelNumber(it)} g" },
                        "Grassi" to n.fatG?.let { "${formatLabelNumber(it)} g" },
                        "di cui saturi" to n.saturatedFatG?.let { "${formatLabelNumber(it)} g" },
                        "Fibre" to n.fiberG?.let { "${formatLabelNumber(it)} g" },
                        "Sale" to n.saltG?.let { "${formatLabelNumber(it)} g" },
                        "Porzione" to n.portionGrams?.let { "${formatLabelNumber(it)} g" },
                    ).forEach { (label, valueText) ->
                        Text(
                            "$label: " + (valueText ?: "non scritto in etichetta"),
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    labelIncoherence(n)?.let { incoherence ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(incoherence, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                    }
                    validateLabelNutrients(n)?.let { invalid ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(invalid, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        if (candidate.status == LabelReviewStatus.PROPOSTA) {
                            Button(onClick = { onConfirm() }) { Text("Conferma") }
                        }
                        if (candidate.status != LabelReviewStatus.SCARTATA) {
                            Button(onClick = {
                                editing = true
                                editName = candidate.name ?: ""
                                fun fmt(v: Double?) = v?.let { formatLabelNumber(it) } ?: ""
                                editKcal = fmt(n.kcalPer100); editProtein = fmt(n.proteinG)
                                editCarbs = fmt(n.carbsG); editSugars = fmt(n.sugarsG)
                                editFat = fmt(n.fatG); editSaturated = fmt(n.saturatedFatG)
                                editFiber = fmt(n.fiberG); editSalt = fmt(n.saltG)
                                editPortion = fmt(n.portionGrams)
                            }) { Text("Correggi") }
                            Button(onClick = { onDiscard() }) { Text("Scarta") }
                        }
                    }
                }
            }
            if (editing && candidate != null && candidate.status != LabelReviewStatus.SCARTATA) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Correggi in revisione", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editName, onValueChange = { editName = it },
                        label = { Text("Nome alimento") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editKcal, onValueChange = { editKcal = it },
                        label = { Text("Energia kcal per 100 g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editProtein, onValueChange = { editProtein = it },
                        label = { Text("Proteine g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editCarbs, onValueChange = { editCarbs = it },
                        label = { Text("Carboidrati g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editSugars, onValueChange = { editSugars = it },
                        label = { Text("Zuccheri g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editFat, onValueChange = { editFat = it },
                        label = { Text("Grassi g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editSaturated, onValueChange = { editSaturated = it },
                        label = { Text("Grassi saturi g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editFiber, onValueChange = { editFiber = it },
                        label = { Text("Fibre g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editSalt, onValueChange = { editSalt = it },
                        label = { Text("Sale g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editPortion, onValueChange = { editPortion = it },
                        label = { Text("Porzione g (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Button(onClick = {
                        fun opt(text: String): Double? =
                            if (text.isBlank()) null
                            else text.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN
                        onCorrect(editName, LabelNutrients(
                            opt(editKcal), opt(editProtein), opt(editCarbs), opt(editSugars),
                            opt(editFat), opt(editSaturated), opt(editFiber), opt(editSalt),
                            opt(editPortion)))
                    }) { Text("Salva correzione") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Nome e almeno un valore vanno dichiarati nella correzione: senza, la correzione viene rifiutata con il motivo e non salva nulla. I campi vuoti restano non scritti, mai stimati.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Righe non riconosciute", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.unrecognizedLines.isEmpty()) {
                    Text("Nessuna riga non riconosciuta",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.unrecognizedLines.forEach { line ->
                    Text(line, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Le righe non riconosciute sono conservate come testo originale: non diventano valori inventati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Pronto dopo revisione", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val food = state.importable
                if (food == null) {
                    Text("Nessun alimento pronto: conferma o correggi l'alimento proposto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text(
                        "${food.name} · ${food.nutrients.presentCount} valori scritti in etichetta",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Solo l'alimento confermato o corretto in revisione arriva qui e puo' diventare un pasto del diario: quantita' dichiarata qui sotto, altrimenti la porzione scritta in etichetta, altrimenti 100 g; i valori si scalano dalla base per 100 g e l'alimento entra nel database della chat alimenti:",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                if (food != null) {
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = importDate, onValueChange = { importDate = it },
                        label = { Text("Data del pasto (AAAA-MM-GG)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = importGrams, onValueChange = { importGrams = it },
                        label = { Text("Quantita' in grammi (vuoto = porzione in etichetta o 100 g)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        listOf("breakfast" to "Colazione", "lunch" to "Pranzo", "dinner" to "Cena", "snack" to "Spuntino")
                            .forEach { (code, label) ->
                                Button(onClick = { importMealType = code }) { Text(label) }
                            }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                    Button(onClick = { onImportMeal(importDate.trim(), importMealType,
                        importGrams.trim().replace(',', '.').toDoubleOrNull()) }) {
                        Text("Crea pasto nel diario")
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.review.note, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
