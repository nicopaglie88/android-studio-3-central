package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Pagina DASHBOARD RIPENSATA (lotto 624, disegno 22 approvato da
 * Nicola il 2026-12-26 13:44, direttive 13:22):
 * - NIENTE banner «Allenamento attivo» (direttiva esplicita: la
 *   seduta in corso resta in Home e nella pagina Allenamento);
 * - BILANCIO SENZA ANELLO: numero delta grande, una riga di
 *   spiegazione, UNA barra lineare assunte/obiettivo, griglia a
 *   3 celle con etichette corte a riga singola (Consumate ·
 *   Presunte · Assunte, lotto 648) e macro a righe piene
 *   (nome+valore, barra sotto);
 * - motore non disponibile = UNA riga compatta di attesa
 *   (DashboardLogic.balancePendingText), mai un N/D gigante;
 *   assunte e macro restano visibili sotto;
 * - statistiche a tre tessere PESO / PASSI / DISTANZA, poi
 *   MINUTI ATTIVI e SONNO · SALUTE a tutta larghezza con testi
 *   piu' grandi e leggibili (bodyMedium, non bodySmall).
 * Ogni scheda e' toccabile verso il dettaglio (rotte lotto 587).
 *
 * SCORRIMENTO (lotto 630, difetto confermato sul campo da Nicola
 * il 2026-12-26 14:52 sulla 897): la colonna radice SCORRE
 * (verticalScroll) — prima il contenuto oltre il bordo inferiore
 * (blocco SONNO · SALUTE) era irraggiungibile. In coda allo
 * scorrimento uno spazio pari alla clearance della barra
 * fluttuante (DashboardLogic.SCROLL_END_SPACER_DP) porta l'ultima
 * scheda tutta sopra barra e barra di sistema; in testa resta
 * statusBarsPadding (insets di sistema rispettati).
 */
@Composable
fun DashboardScreen(
    state: HomeState,
    onRefresh: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
    refreshStatusText: String? = null,
) {
    val dash = state.dashboard
    val sum = dash?.summary
    Column(
        Modifier.fillMaxSize().background(EvoTokens.Bg).statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = DashboardLogic.PAGE_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(DashboardLogic.SECTION_GAP_DP.dp),
    ) {
        Text(DashboardLogic.LABEL, style = MaterialTheme.typography.titleLarge,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        HomeRefreshBar(dash, refreshStatusText) { onRefresh() }
        // ---- BILANCIO senza anello (disegno 22) ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF173D27), Color(0xFF122A3D))))
                .border(1.dp, EvoTokens.Primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE)) }
                .padding(horizontal = 14.dp, vertical = DashboardLogic.BILANCIO_V_PADDING_DP.dp),
        ) {
            Text(DashboardLogic.BALANCE_LABEL,
                style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                color = Color(0xFFE8B54D), fontWeight = FontWeight.Bold)
            if (DashboardLogic.balanceAvailable(sum)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(DashboardLogic.deltaText(sum?.deltaKcal),
                        style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text(DashboardLogic.deltaTag(sum?.deltaKcal),
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                }
                Text(DashboardLogic.BALANCE_SUBTITLE,
                    style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C6D4), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(DashboardLogic.VS_BAR_HEIGHT_DP.dp).clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.14f))) {
                    Box(Modifier.fillMaxWidth(DashboardLogic.intakeFraction(sum)).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                        .background(Brush.horizontalGradient(listOf(EvoTokens.Primary, Color(0xFF57D9FF)))))
                }
                // Riga UNICA Assunte/Obiettivo (lotto 648): mai a capo.
                Text(DashboardLogic.intakeObjectiveText(sum?.intakeKcal ?: 0.0, sum?.projectedKcal),
                    style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(DashboardLogic.BILANCIO_SPACER_DP.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.13f))
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    BalanceCell(DashboardLogic.BALANCE_CELL_LABELS[0], sum?.soFarKcal, Modifier.weight(1f))
                    BalanceCell(DashboardLogic.BALANCE_CELL_LABELS[1], sum?.projectedKcal, Modifier.weight(1f))
                    BalanceCell(DashboardLogic.BALANCE_CELL_LABELS[2], sum?.intakeKcal, Modifier.weight(1f))
                }
            } else {
                // Riga compatta di attesa: mai N/D gigante (disegno 22).
                Text(DashboardLogic.balancePendingText(sum),
                    style = MaterialTheme.typography.bodyMedium, color = Color(0xFFB9C6D4))
                if (sum != null) {
                    Text("Assunte finora ${fmtIntIT(sum.intakeKcal)} kcal",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.SemiBold)
                }
            }
            if (sum != null) {
                Spacer(Modifier.height(DashboardLogic.BILANCIO_SPACER_DP.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.13f))
                MacroBar624("Proteine", sum.proteinG, sum.proteinGoalG, Color(0xFF4DA3E8))
                MacroBar624("Carboidrati", sum.carbsG, sum.carbsGoalG, Color(0xFFE8B54D))
                MacroBar624("Grassi", sum.fatG, sum.fatGoalG, Color(0xFFB07FE8))
            }
        }
        // ---- Statistiche: PESO | PASSI | DISTANZA ----
        val corpo = dash?.sections?.firstOrNull { it.title == "CORPO" }
        val attivita = dash?.sections?.firstOrNull { it.title == "ATTIVITÀ" }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(DashboardLogic.GRID_GAP_DP.dp)) {
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT)) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
            ) {
                Text("PESO", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Text(corpo?.big?.getOrNull(0)?.valueText ?: "N/D",
                    style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                val spark = sum?.weightSpark
                if (spark != null && spark.available) {
                    SparkCanvas(spark)
                    val chip = DashboardLogic.weightDeltaChipText(spark)
                    val chipKind = DashboardLogic.weightDeltaChipKind(spark)
                    if (chip != null && chipKind != null) {
                        val chipColor = when (chipKind) {
                            DashboardLogic.WeightChipKind.DROP -> EvoTokens.Primary
                            DashboardLogic.WeightChipKind.RISE -> EvoTokens.Danger
                            DashboardLogic.WeightChipKind.FLAT -> EvoTokens.SilverDim
                        }
                        val chipBg = when (chipKind) {
                            DashboardLogic.WeightChipKind.DROP -> Color(0xFF123B2A)
                            DashboardLogic.WeightChipKind.RISE -> Color(0xFF3B2323)
                            DashboardLogic.WeightChipKind.FLAT -> Color(0xFF2A2F36)
                        }
                        Text(chip, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                            color = chipColor, maxLines = 1, softWrap = false,
                            modifier = Modifier.padding(top = 3.dp).clip(RoundedCornerShape(8.dp))
                                .background(chipBg).padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
            StatTile("PASSI", attivita?.big?.getOrNull(0)?.valueText ?: "N/D",
                DashboardLogic.tapRouteFor(DashboardLogic.Block.STEPS), onNavigate, Modifier.weight(1f))
            StatTile("DISTANZA", attivita?.big?.getOrNull(1)?.valueText ?: "N/D",
                DashboardLogic.tapRouteFor(DashboardLogic.Block.DISTANCE), onNavigate, Modifier.weight(1f))
        }
        // ---- MINUTI ATTIVI a tutta larghezza ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_MINUTES)) }
                .padding(DashboardLogic.TILE_PADDING_DP.dp),
        ) {
            Text("MINUTI ATTIVI", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                color = Color(0xFFE8B54D), fontWeight = FontWeight.Bold, maxLines = 1)
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Icon(Icons.Filled.Favorite, contentDescription = "Cardio", tint = Color(0xFFE5484D), modifier = Modifier.size(22.dp))
                Text("Cardio ${DashboardLogic.minutesText(sum?.cardioMin)}",
                    style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Icon(Icons.Filled.FitnessCenter, contentDescription = "Pesi", tint = Color(0xFF2FCE7E), modifier = Modifier.size(22.dp))
                Text("Pesi ${DashboardLogic.minutesText(sum?.strengthMin)}",
                    style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Icon(Icons.Filled.DirectionsWalk, contentDescription = "Ore attive", tint = EvoTokens.Silver, modifier = Modifier.size(22.dp))
                Text(DashboardLogic.activeHoursText(sum?.activeTotalMin),
                    style = MaterialTheme.typography.bodyLarge, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Text("›", color = EvoTokens.Primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
            }
        }
        // ---- SONNO · SALUTE a tutta larghezza: due righe piene ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.HEALTH_SLEEP)) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
        ) {
            Text("SONNO · SALUTE", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                color = Color(0xFFE8B54D), fontWeight = FontWeight.Bold, maxLines = 1)
            DashboardLogic.sleepHealthLines(sum).forEach { line ->
                Text(line, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                    modifier = Modifier.padding(top = DashboardLogic.HEALTH_ROW_TOP_DP.dp), maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
        }
        // Coda di scorrimento (lotto 630): a fine scroll il blocco
        // SONNO · SALUTE si porta tutto sopra la barra fluttuante
        // e la barra di navigazione di sistema.
        Spacer(Modifier.height(DashboardLogic.SCROLL_END_SPACER_DP.dp))
    }
}

@Composable
private fun BalanceCell(label: String, valueKcal: Double?, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(valueKcal?.let { "${fmtIntIT(it)} kcal" } ?: "N/D",
            style = MaterialTheme.typography.titleMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C6D4), maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

@Composable
private fun StatTile(label: String, value: String, route: String, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
            .clickable { onNavigate(route) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
            color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}

/** Macro a riga piena (disegno 22): nome e valore sulla stessa riga, barra sotto. */
@Composable
private fun MacroBar624(name: String, takenG: Double, goalG: Int, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = DashboardLogic.MACRO_BAR_TOP_DP.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = Color(0xFFE6EDF5))
        Text(DashboardLogic.macroText(takenG, goalG), style = MaterialTheme.typography.bodyMedium,
            color = Color.White, fontWeight = FontWeight.SemiBold)
    }
    Box(Modifier.fillMaxWidth().padding(top = 3.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.16f))) {
        Box(Modifier.fillMaxWidth(DashboardLogic.macroFraction(takenG, goalG)).fillMaxHeight()
            .clip(RoundedCornerShape(3.dp)).background(color))
    }
}

@Composable
private fun SparkCanvas(spark: WeekSparkline) {
    Canvas(Modifier.fillMaxWidth().height(DashboardLogic.SPARK_HEIGHT_DP.dp).padding(top = 4.dp)) {
        val w = size.width; val h = size.height
        val xs = spark.slots.indices.map { i -> if (spark.slots.size <= 1) w / 2 else w * i / (spark.slots.size - 1) }
        for (seg in spark.segments) {
            for (j in 0 until seg.size - 1) {
                val a = seg[j]; val b = seg[j + 1]
                val ya = spark.normalizedY[a] ?: continue; val yb = spark.normalizedY[b] ?: continue
                drawLine(color = Color(0xFF4DA3E8),
                    start = Offset(xs[a], h - (ya * h).toFloat()),
                    end = Offset(xs[b], h - (yb * h).toFloat()),
                    strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
            }
        }
        spark.slots.indices.forEach { i ->
            val y = spark.normalizedY[i] ?: return@forEach
            drawCircle(color = Color(0xFF4DA3E8), radius = 2.4.dp.toPx(),
                center = Offset(xs[i], h - (y * h).toFloat()))
        }
    }
}
