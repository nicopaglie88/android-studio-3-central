package it.evoluzione.evo4.ui.healthconnect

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
 * Sezione «Granularita' Health Connect» (checklist P1-20): i 7 tipi
 * (sonno, FC, HRV, SpO2, peso, kcal, esercizio) ognuno con i PROPRI
 * permessi dichiarati, calcolati dalla logica pura. ONESTA': i
 * permessi mostrati come concessi sono quelli DICHIARATI in questa
 * schermata e salvati in locale — la verifica reale dei permessi
 * di sistema Health Connect e la lettura reale dei dati NON sono
 * ancora collegate a questa schermata: nessun valore viene letto
 * dal sistema, un tipo non autorizzato dichiarato non mostra mai
 * valori e READ_EXERCISE / READ_TOTAL_CALORIES_BURNED non sono
 * ancora nel piano di lettura esistente dell'app.
 */
@Composable
fun HcGranularityScreen(
    state: HcGranularityUiState,
    onBack: () -> Unit = {},
    onSetKindGranted: (HcDataKind, Boolean) -> Unit = { _, _ -> },
    onAddSample: (HcDataKind, String, String) -> Unit = { _, _, _ -> },
    onRemoveSample: (HcDataKind, String) -> Unit = { _, _ -> },
) {
    var sampleKind by remember { mutableStateOf(HcDataKind.SLEEP) }
    var sampleDate by remember { mutableStateOf("") }
    var sampleValue by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Granularita' Health Connect", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Permessi e campioni qui sono DICHIARATI in questa schermata e salvati in locale " +
                        "su questo dispositivo. La verifica reale dei permessi di sistema Health Connect " +
                        "e la lettura reale dei dati non sono ancora collegate a questa schermata: nessun " +
                        "valore viene letto dal sistema e nessun permesso viene presunto concesso da Android.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Tipi e permessi dichiarati", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                state.granularity.kinds.forEach { ks ->
                    Text(ks.kind.label, style = MaterialTheme.typography.bodyLarge,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Text(ks.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    if (ks.granted && ks.validCount > 0) {
                        Text("Ultimo: ${ks.latestValue?.let { formatHcValue(it) }} ${ks.kind.unit} il ${ks.latestDate} · media: ${ks.meanValue?.let { formatHcValue(it) }} ${ks.kind.unit} sui soli ${ks.validCount} campioni validi",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Text("Permessi richiesti: ${ks.kind.permissions.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Button(onClick = { onSetKindGranted(ks.kind, !ks.granted) }) {
                        Text(if (ks.granted) "Segna come non autorizzato" else "Segna come autorizzato (dichiarato)")
                    }
                    Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                }
                Text("La concessione di un tipo non si estende mai agli altri: ognuno ha i suoi permessi. Kcal richiede entrambi i permessi (attive e totali): uno solo non basta, dichiarato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Aggiungi un campione dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    HcDataKind.entries.forEach { kind ->
                        Button(onClick = { sampleKind = kind }) { Text(kind.label) }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Tipo scelto: ${sampleKind.label} (intervallo dichiarato ${formatHcValue(sampleKind.minValue)}–${formatHcValue(sampleKind.maxValue)} ${sampleKind.unit})",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = sampleDate, onValueChange = { sampleDate = it },
                    label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = sampleValue, onValueChange = { sampleValue = it },
                    label = { Text("Valore (${sampleKind.unit})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddSample(sampleKind, sampleDate, sampleValue) }) { Text("Salva campione") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Un campione per un tipo non autorizzato dichiarato, con data non reale o valore fuori intervallo viene rifiutato e conteggiato, mai corretto. Un secondo campione dello stesso tipo nella stessa data sostituisce il primo, dichiarato nel messaggio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.samples.isEmpty()) {
                    Text("Nessun campione ancora dichiarato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.samples.sortedWith(compareBy({ it.kind.name }, { it.date })).forEach { s ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${s.kind.label} · ${s.date} · ${formatHcValue(s.value)} ${s.kind.unit}",
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemoveSample(s.kind, s.date) }) { Text("Rimuovi") }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Ogni tipo ha i suoi permessi di sola lettura dichiarati (8 distinti: kcal ne dichiara due) e la sua granularita': conteggio, ultimo valore e media sono calcolati sui soli campioni validi di quel tipo. Un tipo autorizzato senza campioni dichiara nessun dato, mai uno zero inventato. Nota dichiarata: READ_EXERCISE e READ_TOTAL_CALORIES_BURNED non sono ancora nel piano di lettura esistente dell'app (sezione Evoluzione): il loro inserimento e la richiesta reale al sistema restano un passo successivo. Quando la lettura reale Health Connect sara' collegata, questa schermata la dichiarera' come fonte.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
