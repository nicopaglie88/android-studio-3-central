package it.evoluzione.evo4.ui.ocr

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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import it.evoluzione.evo4.data.ocr.MlKitOcrEngine
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «OCR schede» (checklist P1-13): le righe di testo lette
 * dalla scheda vengono interpretate solo per cio' che e' scritto e
 * ogni esercizio proposto resta in revisione finche' l'utente non lo
 * conferma o corregge; gli scartati e le righe non riconosciute sono
 * conteggiati e conservati. Dal passo 342: motore OCR on-device
 * collegato (ML Kit, foto dalla galleria) e importazione degli
 * esercizi revisionati in una scheda vera. Il riconoscimento reale
 * si prova solo sul dispositivo.
 */
@Composable
fun OcrScreen(
    state: OcrUiState,
    onBack: () -> Unit = {},
    onInterpret: (List<String>) -> Unit = {},
    onConfirm: (Int) -> Unit = {},
    onCorrect: (Int, String, Int?, Int?, Double?) -> Unit = { _, _, _, _, _ -> },
    onDiscard: (Int) -> Unit = {},
    onEngineResult: (List<String>?, String?) -> Unit = { _, _ -> },
    onImportPlan: (String, String) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            MlKitOcrEngine.recognize(context, uri) { blocks, error -> onEngineResult(blocks, error) }
        }
    }
    var importPlanName by remember { mutableStateOf("") }
    var importDayLabel by remember { mutableStateOf("") }
    var rawText by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(-1) }
    var editName by remember { mutableStateOf("") }
    var editSets by remember { mutableStateOf("") }
    var editReps by remember { mutableStateOf("") }
    var editWeight by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("OCR schede", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.review.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "I candidati sono salvati in revisione su questo dispositivo. " +
                        OcrEngineInfo.STATUS_READY + " In alternativa incolli o scrivi qui sotto le " +
                        "righe della scheda, una per esercizio: l'app le interpreta senza inventare nulla.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Leggi una scheda", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Scegli la foto della scheda (OCR on-device)") }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = rawText, onValueChange = { rawText = it },
                    label = { Text("Righe della scheda, una per riga (es. Panca piana 4x8 60 kg)") },
                    modifier = Modifier.fillMaxWidth(), minLines = 3)
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onInterpret(rawText.split("\n")) }) { Text("Interpreta righe") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Interpretare sostituisce la revisione precedente. Vengono estratti solo nome, serie×ripetizioni e peso scritti nella riga: i campi non letti restano vuoti, mai stimati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Esercizi proposti da revisionare", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.candidates.isEmpty()) {
                    Text("Nessun esercizio proposto: interpreta le righe di una scheda qui sopra",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.candidates.forEachIndexed { index, c ->
                    Row {
                        Text(
                            "${c.name} · " +
                                (if (c.sets != null && c.amrap) "${c.sets}×AMRAP"
                                    else if (c.sets != null && c.reps != null) "${c.sets}×${c.reps}"
                                    else if (c.sets != null && c.durationSeconds != null) "${c.sets}×${ocrDurationTargetText(c.durationSeconds)}"
                                    else "serie/ripetizioni non lette") +
                                (c.weightKg?.let { " · ${formatOcrWeight(it)} kg" } ?: " · peso non letto") +
                                (if (c.amrap) " · AMRAP" else "") +
                                (c.rpe?.let { " · ${ocrRpeText(it)}" } ?: "") +
                                (c.rir?.let { " · ${ocrRirText(it)}" } ?: "") +
                                (c.tempo?.let { " · ${ocrTempoText(it)}" } ?: "") +
                                (if (c.bodyweight) " · ${ocrBodyweightText()}" else "") +
                                (if (c.superset) " · ${ocrSupersetText()}" else "") +
                                (if (c.dropSet) " · ${ocrDropSetText()}" else "") +
                                (if (c.restPause) " · ${ocrRestPauseText()}" else "") +
                                (if (c.pyramid) " · ${ocrPyramidText()}" else "") +
                                (if (c.toFailure) " · ${ocrFailureText()}" else "") +
                                " · ${ocrStatusLabel(c.status)}",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.weight(1f))
                    }
                    Text("Riga letta: ${c.rawLine}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        if (c.status == OcrReviewStatus.PROPOSTA) {
                            Button(onClick = { onConfirm(index) }) { Text("Conferma") }
                        }
                        if (c.status != OcrReviewStatus.SCARTATA) {
                            Button(onClick = {
                                selected = index
                                editName = c.name
                                editSets = c.sets?.toString() ?: ""
                                editReps = c.reps?.toString() ?: ""
                                editWeight = c.weightKg?.let { formatOcrWeight(it) } ?: ""
                            }) { Text("Correggi") }
                            Button(onClick = { onDiscard(index) }) { Text("Scarta") }
                        }
                    }
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                }
            }
            if (selected in state.candidates.indices && state.candidates[selected].status != OcrReviewStatus.SCARTATA) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Correggi in revisione", style = MaterialTheme.typography.titleMedium,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = editName, onValueChange = { editName = it },
                        label = { Text("Nome esercizio") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value = editSets, onValueChange = { editSets = it },
                                label = { Text("Serie (1-20)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value = editReps, onValueChange = { editReps = it },
                                label = { Text("Ripetizioni (1-100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                        Box(Modifier.weight(1f)) {
                            OutlinedTextField(value = editWeight, onValueChange = { editWeight = it },
                                label = { Text("Peso kg (facolt.)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        }
                    }
                    Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                    Button(onClick = {
                        fun optInt(text: String): Int? =
                            if (text.isBlank()) null else text.trim().toIntOrNull() ?: -1
                        onCorrect(
                            selected, editName, optInt(editSets), optInt(editReps),
                            if (editWeight.isBlank()) null
                            else editWeight.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN,
                        )
                    }) { Text("Salva correzione") }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Serie e ripetizioni vanno dichiarate nella correzione: senza, la correzione viene rifiutata con il motivo e non salva nulla. Il peso vuoto resta non letto.",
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
                Text("Le righe non riconosciute sono conservate come testo originale: non diventano esercizi inventati.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Pronti dopo revisione", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.importable.isEmpty()) {
                    Text("Nessun esercizio pronto: conferma o correggi almeno un esercizio proposto",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.importable.forEach { ex ->
                    Text(
                        "${ex.name} · ${ex.sets}×${ocrImportedTargetText(ex)}" +
                            (ex.weightKg?.let { " · ${formatOcrWeight(it)} kg" } ?: " · peso non letto"),
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height((AppDensity.INNER_GAP_DP / 2).dp))
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Solo gli esercizi confermati o corretti in revisione arrivano qui e possono diventare una scheda vera:",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                if (state.importable.isNotEmpty()) {
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = importPlanName, onValueChange = { importPlanName = it },
                        label = { Text("Nome nuova scheda (es. Scheda OCR)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(value = importDayLabel, onValueChange = { importDayLabel = it },
                        label = { Text("Giornata per gli esercizi senza intestazione (es. Giornata A)") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                    Button(onClick = { onImportPlan(importPlanName, importDayLabel) }) {
                        Text("Crea scheda da questi esercizi")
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
