package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Home EVO 4.0 — implementazione fedele a SPEC-HOME (disegno approvato da
 * Nicola il 2026-12-19, 01-Home-EVO4.png su Drive). Tutta la logica e i testi
 * di stato (vuoto/errore/N-D) vivono in HomeLogic.kt, verificati su host.
 * Qui solo rendering: 1 schermata, scroll singolo, card interamente toccabili.
 * Densita' (passo 194): spaziature e testi da HomeDensity (richiesta Nicola
 * 2026-12-19, testi piu' piccoli/schermate piu' dense); target >=48dp invariati.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(state: HomeState, onCardClick: (String) -> Unit = {}) {
    var showQuickAdd by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = EvoTokens.Bg,
        bottomBar = { EvoBottomBarBar({ showQuickAdd = true }, onCardClick) },
    ) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = HomeDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(HomeDensity.CARD_SPACING_DP.dp),
        ) {
            SyncStrip(state.sync) { onCardClick("evoluzione") }
            HeroCard(state.hero) { onCardClick("allenamento") }
            state.morning?.let { MorningCard(it) { onCardClick("andamento") } }
            BalanceCard(state.balance) { onCardClick("diario") }
            state.goalBar?.let { GoalBarCard(it) { onCardClick("diario") } }
            Row(horizontalArrangement = Arrangement.spacedBy(HomeDensity.ROW_SPACING_DP.dp)) {
                Box(Modifier.weight(1f)) { StepsCard(state.steps) { onCardClick("passi") } }
                Box(Modifier.weight(1f)) { BodyCard(state.body) { onCardClick("corpo") } }
            }
            DiaryCard(state.diary) { onCardClick("diario") }
            TrendCard(state.trend, state.goalsLines) { onCardClick("andamento") }
        }
    }
    if (showQuickAdd) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAdd = false },
            containerColor = EvoTokens.Surface,
        ) {
            Column(Modifier.padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = 8.dp)) {
                Text(QUICK_ADD_TITLE, style = MaterialTheme.typography.titleMedium.copy(fontSize = HomeDensity.DIARY_SUMMARY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
                QUICK_ADD_ENTRIES.forEach { entry ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                            .background(EvoTokens.SurfaceAlt)
                            .then(if (entry.available) Modifier.clickable {
                                showQuickAdd = false
                                entry.route?.let { onCardClick(it) }
                            } else Modifier)
                            .padding(HomeDensity.CARD_PADDING_DP.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(entry.action.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = HomeDensity.DIARY_SUMMARY_SP.sp),
                                color = if (entry.available) EvoTokens.Silver else EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                            Text(entry.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp),
                                color = if (entry.available) EvoTokens.SilverDim else EvoTokens.Gold)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun CardBox(modifier: Modifier = Modifier, onClick: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .clickable { onClick() }.padding(HomeDensity.CARD_PADDING_DP.dp),
        content = content,
    )
}

@Composable
private fun CardLabel(text: String, color: androidx.compose.ui.graphics.Color = EvoTokens.SilverDim) {
    Text(text, style = MaterialTheme.typography.labelLarge.copy(fontSize = HomeDensity.LABEL_SP.sp), color = color, fontWeight = FontWeight.Bold)
}

@Composable
private fun SyncStrip(s: SyncStripState, onClick: () -> Unit) {
    val dot = when (s.kind) {
        SyncKind.OK, SyncKind.NO_NEWS -> EvoTokens.Primary
        SyncKind.STALE -> EvoTokens.Gold
        SyncKind.ERROR -> EvoTokens.Danger
        SyncKind.NOT_CONNECTED -> EvoTokens.SilverDim
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt)
            .clickable { onClick() }.padding(horizontal = HomeDensity.SYNC_H_PADDING_DP.dp, vertical = HomeDensity.SYNC_V_PADDING_DP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(10.dp))
        Text(s.text, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.Silver)
    }
}

@Composable
private fun HeroCard(h: HeroState, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.HeroBg)
            .border(1.dp, EvoTokens.HeroBorder, RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp))
            .clickable { onClick() }.padding(HomeDensity.CARD_PADDING_DP.dp),
    ) {
        CardLabel("PROSSIMA AZIONE", EvoTokens.PrimarySoft)
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        Text(h.title, style = MaterialTheme.typography.headlineSmall.copy(fontSize = HomeDensity.HERO_TITLE_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        h.subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.SilverDim) }
        Spacer(Modifier.height(HomeDensity.INNER_GAP_DP.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onClick, colors = ButtonDefaults.buttonColors(containerColor = EvoTokens.Primary, contentColor = EvoTokens.OnPrimary), shape = RoundedCornerShape(14.dp), modifier = Modifier.height(HomeDensity.BUTTON_HEIGHT_DP.dp)) {
                Text(h.primaryAction, fontWeight = FontWeight.Bold)
            }
            h.secondaryAction?.let {
                OutlinedButton(onClick = onClick, shape = RoundedCornerShape(14.dp), modifier = Modifier.height(HomeDensity.BUTTON_HEIGHT_DP.dp)) { Text(it, color = EvoTokens.Silver) }
            }
        }
    }
}

@Composable
private fun BalanceCard(b: BalanceState, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("BILANCIO OGGI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        when (b) {
            is BalanceState.Ready -> {
                Text("${fmtSignedKcal(b.deltaKcal)} · ${b.label}", style = MaterialTheme.typography.displaySmall.copy(fontSize = HomeDensity.BALANCE_NUMBER_SP.sp), color = if (b.isDeficit) EvoTokens.Primary else EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
                LinearProgressIndicator(progress = { b.progress }, color = EvoTokens.Primary, trackColor = EvoTokens.Divider)
                Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
                Text(b.detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            is BalanceState.NotCalculable -> Text("Delta non calcolabile — ${b.reason}", color = EvoTokens.Silver)
            is BalanceState.ProfileIncomplete -> Text(b.reason, color = EvoTokens.Silver)
            BalanceState.Empty -> Text("N/D — registra il primo pasto o collega una fonte", color = EvoTokens.Silver)
        }
    }
}

@Composable
private fun GoalBarCard(g: GoalBarState, onClick: () -> Unit) {
    // P1-17: barra obiettivo kcal/proteine con residuo. Segmento
    // calcolabile: barra grafica (frazione gia' ferma a [0,1] dalla
    // logica) + riga con percentuale che puo' superare 100 e residuo
    // con segno. Segmento non calcolabile: solo il motivo dichiarato
    // (es. proteine senza obiettivo impostato), nessuna barra finta.
    CardBox(onClick = onClick) {
        CardLabel("OBIETTIVO DI OGGI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        listOf(g.kcal, g.protein).forEach { seg ->
            if (seg.calculable) {
                Text(seg.line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(progress = { seg.barFraction }, color = EvoTokens.Primary, trackColor = EvoTokens.Divider)
            } else {
                Text("${seg.label}: ${seg.reason}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Gold)
            }
            Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        }
        Text(g.residualLine, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    }
}

@Composable
private fun StepsCard(s: StepsState, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("PASSI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        when (s) {
            is StepsState.Ready -> {
                Text(fmtIntIT(s.total), style = MaterialTheme.typography.titleLarge.copy(fontSize = HomeDensity.CARD_NUMBER_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                if (s.cardioSteps != null && s.dailySteps != null) {
                    Text("Cardio ${fmtIntIT(s.cardioSteps)}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Gold)
                    Text("Quotidiani ${fmtIntIT(s.dailySteps)}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Info)
                } else {
                    Text("Dettaglio cardio/quotidiani N/D", style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                }
                Text("Fonte ${s.sourceLabel}${s.sourceTime?.let { " · $it" } ?: ""}", style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            StepsState.NoSource -> Text("Collega una fonte per i passi", color = EvoTokens.Silver)
            is StepsState.Waiting -> Text("N/D · ${s.lastDataLabel}", color = EvoTokens.Silver)
        }
    }
}

@Composable
private fun BodyCard(b: BodyState, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("CORPO / RECUPERO")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        when (b) {
            is BodyState.Ready -> {
                Text("${fmtDecIT(b.weightKg)} kg${b.delta7dKg?.let { " · ${fmtDecIT(it)} /7g" } ?: ""}", style = MaterialTheme.typography.titleLarge.copy(fontSize = HomeDensity.CARD_NUMBER_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Text(b.sleepLabel, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Text(if (b.stale) "dato del ${b.weightDateLabel} · pesati per aggiornare" else "Fonte ${b.sourceLabel} · ${b.weightDateLabel}", style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = if (b.stale) EvoTokens.Gold else EvoTokens.SilverDim)
            }
            BodyState.NoWeight -> Text("Nessuna pesata · Tocca per registrare", color = EvoTokens.Silver)
        }
    }
}

@Composable
private fun DiaryCard(d: DiaryHomeState, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("DIARIO OGGI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        Text(d.summary, style = MaterialTheme.typography.titleMedium.copy(fontSize = HomeDensity.DIARY_SUMMARY_SP.sp), color = EvoTokens.Silver)
        d.residualLabel?.let { Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.SilverDim) }
        if (d.offline) Text("Diario offline: i pasti sono salvati sul telefono e si sincronizzeranno da soli", style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.Gold)
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        Text("+ Pasto", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary, modifier = Modifier.clickable { onClick() })
    }
}

@Composable
private fun MorningCard(m: MorningAnalysisState, onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("ANALISI DEL MATTINO · BASELINE 28 GIORNI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        Text(m.verdict.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = HomeDensity.DIARY_SUMMARY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        m.lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
        }
        Text(m.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    }
}

@Composable
private fun TrendCard(t: TrendState, goalsLines: List<String> = emptyList(), onClick: () -> Unit) {
    CardBox(onClick = onClick) {
        CardLabel("TREND 7 GIORNI")
        Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
        when (t) {
            is TrendState.Ready -> {
                Text(t.summary, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
                t.sparkline?.let { spark ->
                    Spacer(Modifier.height(HomeDensity.LABEL_GAP_DP.dp))
                    // Sparkline Canvas sui dati puri di TrendSparkline: segmenti
                    // separati ai buchi (nessuna interpolazione, SPEC §2.7).
                    androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(HomeDensity.SPARK_HEIGHT_DP.dp)) {
                        val stepX = if (spark.slots.size > 1) size.width / (spark.slots.size - 1) else size.width
                        val pad = 6f
                        fun pt(i: Int): androidx.compose.ui.geometry.Offset {
                            val y = spark.normalizedY[i] ?: 0.5
                            return androidx.compose.ui.geometry.Offset(stepX * i, pad + (1f - y.toFloat()) * (size.height - 2 * pad))
                        }
                        spark.segments.forEach { seg ->
                            for (k in 0 until seg.size - 1) drawLine(EvoTokens.Silver, pt(seg[k]), pt(seg[k + 1]), strokeWidth = 3f)
                            seg.forEach { i -> drawCircle(EvoTokens.Primary, radius = 5f, center = pt(i)) }
                        }
                    }
                }
            }
            is TrendState.Insufficient -> Text("Trend disponibile dopo 3 giorni di dati", color = EvoTokens.Silver)
        }
        if (goalsLines.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            CardLabel("OBIETTIVI")
            Spacer(Modifier.height(6.dp))
            goalsLines.forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
        }
    }
}

@Composable
private fun EvoBottomBarBar(onQuickAdd: () -> Unit, onNavigate: (String) -> Unit = {}) {
    NavigationBar(containerColor = EvoTokens.Surface) {
        EvoBottomBar.forEach { item ->
            when (item) {
                is BottomBarItem.Dest -> NavigationBarItem(
                    selected = item.destination.route == "oggi",
                    onClick = { if (item.destination.route != "oggi") onNavigate(item.destination.route) },
                    icon = { Text("•", color = EvoTokens.Silver) },
                    // Passi 389+407: etichetta su UNA riga sola, parola mai
                    // spezzata e dimensione da modello di larghezza con
                    // margine reale (NavLabelLogic); spaziatura lettere
                    // azzerata: quella del tema mangiava il margine e sul
                    // dispositivo «Allenamento» restava tronca.
                    label = {
                        val spec = navLabelSpec(item.destination.label)
                        Text(item.destination.label, maxLines = spec.maxLines, softWrap = spec.softWrap,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = spec.fontSizeSp.sp, letterSpacing = 0.sp))
                    },
                )
                BottomBarItem.QuickAdd -> Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(HomeDensity.QUICK_ADD_SIZE_DP.dp).offset(y = (-10).dp).clip(CircleShape).background(EvoTokens.Primary).clickable { onQuickAdd() }, contentAlignment = Alignment.Center) {
                        Text("+", color = EvoTokens.OnPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
