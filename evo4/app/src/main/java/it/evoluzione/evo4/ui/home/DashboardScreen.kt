package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Pagina DASHBOARD DINAMICA «MIX2» (lotto 593, mockup approvato
 * «11-Dashboard-mix-macro-nel-bilancio.png», Nicola 2026-12-25
 * 18:16-18:30): UNA sola facciata, NESSUNO scorrimento.
 * - Riquadro BILANCIO unico con sfumatura verde-blu: ANELLO del
 *   dispendio a sinistra, DEFICIT/SURPLUS atteso a destra, barre
 *   Consumate vs Assunte e MACRO DENTRO il riquadro (colori del
 *   mockup: proteine azzurro, carboidrati giallo, grassi viola).
 * - Griglia: PESO (sparkline 7 giorni + chip delta), PASSI-DISTANZA,
 *   MINUTI (cuore rosso cardio, manubrio verde pesi), SONNO-SALUTE.
 * - Barre orarie dei passi: SOLO se i campioni orari esistono; il
 *   summary non li porta, quindi qui solo numero e distanza (onesto).
 * Ogni riquadro e' toccabile verso il dettaglio (rotte lotto 587).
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
            .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = DashboardLogic.PAGE_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(DashboardLogic.SECTION_GAP_DP.dp),
    ) {
        Text(DashboardLogic.LABEL, style = MaterialTheme.typography.headlineSmall,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        HomeRefreshBar(dash, refreshStatusText) { onRefresh() }
        if (state.hero.kind == HeroKind.RESUME_WORKOUT) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color(0xFF14231A))
                    .border(1.dp, EvoTokens.Primary, RoundedCornerShape(12.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_WORKOUT)) }.padding(horizontal = 13.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Allenamento attivo · ${state.hero.title}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("›", color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
            }
        }
        // ---- BILANCIO unico con sfumatura, anello e macro dentro ----
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFF173D27), Color(0xFF122A3D))))
                .border(1.dp, EvoTokens.Primary.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE)) }
                .padding(horizontal = 14.dp, vertical = DashboardLogic.BILANCIO_V_PADDING_DP.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                RingBox(DashboardLogic.ringPercent(sum?.soFarKcal, sum?.projectedKcal))
                Column(Modifier.weight(1f)) {
                    Text(DashboardLogic.deltaTag(sum?.deltaKcal),
                        style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                        color = Color(0xFF9BE8BE), fontWeight = FontWeight.Bold)
                    Text(DashboardLogic.deltaText(sum?.deltaKcal),
                        style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text("a fine giornata · presunte ${sum?.projectedKcal?.let { fmtIntIT(it) } ?: "N/D"} kcal in 24 h",
                        style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C6D4))
                }
            }
            Spacer(Modifier.height(DashboardLogic.BILANCIO_SPACER_DP.dp))
            HorizontalDivider(color = Color.White.copy(alpha = 0.13f))
            VsBar("Consumate finora", sum?.soFarKcal, EvoTokens.Primary,
                DashboardLogic.vsFraction(sum?.soFarKcal, sum?.projectedKcal))
            VsBar("Assunte finora", sum?.intakeKcal, EvoTokens.Gold,
                DashboardLogic.vsFraction(sum?.intakeKcal, sum?.projectedKcal))
            if (sum != null) {
                Spacer(Modifier.height(DashboardLogic.BILANCIO_SPACER_DP.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.13f))
                Spacer(Modifier.height(DashboardLogic.BILANCIO_SPACER_DP.dp))
                Text("MACRO ASSUNTI / OBIETTIVO",
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp),
                    color = Color(0xFF9BE8BE), fontWeight = FontWeight.Bold)
                MacroBar592("Proteine", sum.proteinG, sum.proteinGoalG, Color(0xFF4DA3E8))
                MacroBar592("Carboidrati", sum.carbsG, sum.carbsGoalG, Color(0xFFE8B54D))
                MacroBar592("Grassi", sum.fatG, sum.fatGoalG, Color(0xFFB07FE8))
            }
        }
        // ---- Griglia: PESO | PASSI-DISTANZA ----
        val corpo = dash?.sections?.firstOrNull { it.title == "CORPO" }
        val attivita = dash?.sections?.firstOrNull { it.title == "ATTIVITÀ" }
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(DashboardLogic.GRID_GAP_DP.dp)) {
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT)) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
            ) {
                Text("PESO", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Text(corpo?.big?.getOrNull(0)?.valueText ?: "N/D",
                    style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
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
                        Text(chip, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold,
                            color = chipColor,
                            modifier = Modifier.padding(top = 5.dp).clip(RoundedCornerShape(8.dp))
                                .background(chipBg).padding(horizontal = 8.dp, vertical = 3.dp))
                    }
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.STEPS)) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
            ) {
                Text("PASSI · DISTANZA", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Text(attivita?.big?.getOrNull(0)?.valueText ?: "N/D",
                    style = MaterialTheme.typography.headlineMedium, color = Color.White, fontWeight = FontWeight.ExtraBold)
                Text("${attivita?.big?.getOrNull(1)?.valueText ?: "N/D"} percorsi oggi",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                    modifier = Modifier.clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.DISTANCE)) })
            }
        }
        // ---- Griglia: MINUTI ATTIVI | SONNO-SALUTE (lotto 605:
        // altezze UGUALI via IntrinsicSize.Max + fillMaxHeight;
        // Minuti con TRE righe nominate, Sonno-Salute con QUATTRO
        // righe separate su una riga sola, mai accavallate) ----
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(DashboardLogic.GRID_GAP_DP.dp)) {
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_MINUTES)) }
                    .padding(DashboardLogic.TILE_PADDING_DP.dp),
            ) {
                Text("MINUTI ATTIVI", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold, maxLines = 1)
                MinuteRow("Cardio", DashboardLogic.minutesText(sum?.cardioMin)) {
                    Icon(Icons.Filled.Favorite, contentDescription = "Cardio", tint = Color(0xFFE5484D), modifier = Modifier.size(20.dp))
                }
                MinuteRow("Pesi", DashboardLogic.minutesText(sum?.strengthMin)) {
                    Icon(Icons.Filled.FitnessCenter, contentDescription = "Pesi", tint = Color(0xFF2FCE7E), modifier = Modifier.size(20.dp))
                }
                MinuteRow("Ore attive", DashboardLogic.activeHoursText(sum?.activeTotalMin)) {
                    Icon(Icons.Filled.DirectionsWalk, contentDescription = "Ore attive", tint = EvoTokens.Silver, modifier = Modifier.size(20.dp))
                }
            }
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                    .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                    .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.HEALTH_SLEEP)) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
            ) {
                Text("SONNO · SALUTE", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.3.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold, maxLines = 1)
                DashboardLogic.healthRows(sum).forEach { (k, v) -> HealthRow(k, v) }
            }
        }
    }
}

@Composable
private fun RingBox(percent: Int?) {
    Box(Modifier.size(DashboardLogic.RING_SIZE_DP.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 11.dp.toPx()
            val inset = stroke / 2
            val arcSize = Size(size.width - stroke, size.height - stroke)
            drawArc(color = Color.White.copy(alpha = 0.16f), startAngle = -90f, sweepAngle = 360f,
                useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
            if (percent != null) {
                drawArc(color = Color(0xFF2FCE7E), startAngle = -90f, sweepAngle = percent * 3.6f,
                    useCenter = false, topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(percent?.let { "$it%" } ?: "N/D", color = Color.White,
                fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.titleLarge)
            Text(DashboardLogic.RING_CAPTION, color = Color(0xFFB9C6D4),
                style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun VsBar(label: String, valueKcal: Double?, color: Color, fraction: Float) {
    Row(Modifier.fillMaxWidth().padding(top = DashboardLogic.VS_BAR_TOP_DP.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = Color(0xFFB9C6D4))
        Text(valueKcal?.let { "${fmtIntIT(it)} kcal" } ?: "N/D",
            style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Bold)
    }
    Box(Modifier.fillMaxWidth().padding(top = 2.dp).height(DashboardLogic.VS_BAR_HEIGHT_DP.dp).clip(RoundedCornerShape(4.dp))
        .background(Color.White.copy(alpha = 0.14f))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(color))
    }
}

@Composable
private fun MacroBar592(name: String, takenG: Double, goalG: Int, color: Color) {
    Row(Modifier.fillMaxWidth().padding(top = DashboardLogic.MACRO_BAR_TOP_DP.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        Box(Modifier.size(9.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Text(name, style = MaterialTheme.typography.bodySmall, color = Color(0xFFE6EDF5), modifier = Modifier.width(82.dp))
        Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(Color.White.copy(alpha = 0.16f))) {
            Box(Modifier.fillMaxWidth(DashboardLogic.macroFraction(takenG, goalG)).fillMaxHeight()
                .clip(RoundedCornerShape(3.dp)).background(color))
        }
        Text(DashboardLogic.macroText(takenG, goalG), style = MaterialTheme.typography.bodySmall,
            color = Color.White, fontWeight = FontWeight.SemiBold)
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
        // Fix D2: ogni pesata e' un punto visibile, anche isolata
        // (segmento di un solo giorno): la 876 rendeva solo i
        // segmenti con almeno due punti, lasciando un tratto solo.
        spark.slots.indices.forEach { i ->
            val y = spark.normalizedY[i] ?: return@forEach
            drawCircle(color = Color(0xFF4DA3E8), radius = 2.4.dp.toPx(),
                center = Offset(xs[i], h - (y * h).toFloat()))
        }
    }
}

@Composable
private fun MinuteRow(name: String, value: String, icon: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = DashboardLogic.HEALTH_ROW_TOP_DP.dp + 5.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        icon()
        Text(name, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun HealthRow(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(top = DashboardLogic.HEALTH_ROW_TOP_DP.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(k, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        Text(v, style = MaterialTheme.typography.bodySmall, color = Color.White, fontWeight = FontWeight.Bold,
            maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
