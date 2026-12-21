package it.evoluzione.evo4.ui.grafici

import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Grafici» (checklist P1-19): giorni vuoti dichiarati,
 * anomalie marcate con recinti IQR e periodi estesi 7/30/90/365,
 * calcolati dalla logica pura sui soli punti dichiarati in
 * questa schermata e salvati in locale. ONESTA': le fonti reali
 * (diario, pesi, misure) non sono ancora collegate a questa
 * schermata; i giorni senza dato restano vuoti nel grafico —
 * mai riempiti con zero o interpolati — e le anomalie restano
 * disegnate e nelle statistiche, solo marcate in oro.
 */
@Composable
fun ChartsScreen(
    state: ChartsUiState,
    onBack: () -> Unit = {},
    onAddPoint: (String, String) -> Unit = { _, _ -> },
    onRemovePoint: (String) -> Unit = {},
    onSetPeriod: (Int) -> Unit = {},
    onSetEndDate: (String) -> Unit = {},
) {
    val chart = state.chart
    var pointDate by remember { mutableStateOf("") }
    var pointValue by remember { mutableStateOf("") }
    var endDateText by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Grafici", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Il grafico e' calcolato solo dai punti dichiarati qui e salvati in locale " +
                        "su questo dispositivo. Le fonti reali (diario, pesi e misure) non sono " +
                        "ancora collegate a questa schermata: nessun valore viene letto o " +
                        "presunto da altre sezioni.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Periodo e data finale", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Periodo dichiarato: ${state.periodDays} giorni · data finale: ${state.endDate}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    ChartPeriodsDays.forEach { days ->
                        Button(onClick = { onSetPeriod(days) }) { Text("$days giorni") }
                    }
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = endDateText, onValueChange = { endDateText = it },
                    label = { Text("Data finale (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onSetEndDate(endDateText) }) { Text("Imposta data finale") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Sono ammessi solo i periodi dichiarati di 7, 30, 90 o 365 giorni: un periodo diverso viene rifiutato, mai corretto in silenzio.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Grafico", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(chart.periodLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(chart.anomalyLine, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (chart.slots.isEmpty()) {
                    Text("Grafico non calcolabile con le impostazioni dichiarate",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else if (chart.validCount == 0) {
                    Text("Nessuna barra da disegnare: tutti i ${chart.slots.size} giorni della finestra sono vuoti dichiarati",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    val maxV = chart.maxValue ?: 0.0
                    val minV = chart.minValue ?: 0.0
                    val range = if (maxV > minV) maxV - minV else 1.0
                    Canvas(Modifier.fillMaxWidth().height(160.dp)) {
                        val n = chart.slots.size
                        val slotW = size.width / n
                        val barW = (slotW * 0.7f).coerceAtLeast(1f)
                        chart.slots.forEachIndexed { i, slot ->
                            val v = slot.value ?: return@forEachIndexed // giorno vuoto: nessuno spazio riempito, resta il vuoto
                            val frac = ((v - minV) / range).toFloat().coerceIn(0.05f, 1f)
                            val barH = size.height * frac
                            drawRect(
                                color = if (slot.isAnomaly) EvoTokens.Gold else EvoTokens.Primary,
                                topLeft = Offset(i * slotW + (slotW - barW) / 2f, size.height - barH),
                                size = Size(barW, barH))
                        }
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Barre oro = anomalie marcate (restano nel grafico); i giorni vuoti non hanno barra e non vengono riempiti.",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (chart.minValue != null && chart.maxValue != null && chart.meanValue != null) {
                    Text("Minimo: ${formatChartValue(chart.minValue)} · massimo: ${formatChartValue(chart.maxValue)} · media: ${formatChartValue(chart.meanValue)} (sui soli ${chart.validCount} valori validi)",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text("Statistiche non calcolabili: nessun valore valido nella finestra",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                if (chart.anomalyDates.isNotEmpty()) {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Date anomale marcate: ${chart.anomalyDates.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Aggiungi un punto", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = pointDate, onValueChange = { pointDate = it },
                    label = { Text("Data (AAAA-MM-GG)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = pointValue, onValueChange = { pointValue = it },
                    label = { Text("Valore (vuoto = giorno senza dato)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Button(onClick = { onAddPoint(pointDate, pointValue) }) { Text("Salva punto") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Un secondo punto nella stessa data sostituisce il primo, dichiarato nel messaggio; data o valore non validi vengono rifiutati e conteggiati. Un valore vuoto dichiara un giorno senza dato: resta vuoto nel grafico.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                if (state.points.isEmpty()) {
                    Text("Nessun punto ancora dichiarato",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                state.points.sortedBy { it.date }.forEach { p ->
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        Text("${p.date} · " + (p.value?.let { formatChartValue(it) } ?: "senza dato (giorno vuoto dichiarato)"),
                            style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Button(onClick = { onRemovePoint(p.date) }) { Text("Rimuovi") }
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
                Text("Le anomalie sono marcate con la regola dichiarata dei recinti IQR di Tukey (Q1−1,5×IQR, Q3+1,5×IQR) sui soli valori validi, e solo con almeno 4 valori: con meno dati non sono valutabili e nessun punto viene marcato. Le anomalie non vengono mai rimosse ne' corrette: restano nel grafico e nelle statistiche. Quando le fonti reali saranno collegate, questa schermata le dichiarera' come fonte.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
