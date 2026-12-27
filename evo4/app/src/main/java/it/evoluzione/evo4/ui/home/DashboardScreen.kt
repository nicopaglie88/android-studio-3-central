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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import it.evoluzione.evo4.ui.pageEntryMotion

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
 * GIRO 2 (lotto 742, fronte E40, feedback campo di Nicola
 * sulla 971 del 2026-12-27 17:05 «ancora troppo grande»):
 * valori statistica a 22sp e icone Minuti a 20dp; le altre
 * misure stanno nelle costanti di DashboardLogic (budget
 * facciata 460->425 dp). Contenuti e rotte invariati.
 *
 * ESSENZIALE (lotto 727, fronte E40-a, direttiva di Nicola
 * 2026-12-27 15:43 + piano RICERCA-E40): Bilancio senza
 * sottotitolo esplicativo, griglia a 2 celle (la terza cella
 * «Assunte» duplicava la riga Assunte/Obiettivo) e macro FUORI
 * dalla facciata — restano nel Diario, stessa rotta del tap
 * Bilancio; dato non perso, solo spostato (progressive
 * disclosure). Rimozioni dichiarate nel manifesto 727.
 *
 * PIANO UNICO (lotto 703, fronte E2, misura di campo sulla 938
 * del 2026-12-27): la colonna radice NON scorre. Lo scorrimento
 * del lotto 630 (rete di sicurezza contro il taglio del blocco
 * SONNO · SALUTE sulla 897) e' stato misurato sul campo: la sua
 * escursione residua era ~20 dp, creata da sola dallo spacer di
 * coda da 96 dp — senza spacer la facciata sta nel piano con
 * ~76 dp di margine (budget in DashboardLogic). Rimossi scroll
 * e spacer; inset di sistema su entrambi i lati (statusBars in
 * testa, navigationBars in coda, I-APP-01) cosi' l'ultima
 * scheda resta sopra la barra di navigazione di sistema.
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
        Modifier.fillMaxSize().background(EvoTokens.Bg)
            .pageEntryMotion()
            .statusBarsPadding().navigationBarsPadding()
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
                // Lotto 790 (E62, quadro C.12): Bilancio ANIMATO —
                // il delta conta fino al valore vero e la barra
                // cresce con lo stesso tween; a regime testo e tag
                // sono quelli reali (deltaText/deltaTag invariati).
                val animatedDelta by animateIntAsState(
                    targetValue = sum?.deltaKcal?.let { kotlin.math.round(it).toInt() } ?: 0,
                    animationSpec = tween(DashboardLogic.BALANCE_ANIM_MS), label = "bilancioDelta")
                val animatedFraction by animateFloatAsState(
                    targetValue = DashboardLogic.intakeFraction(sum),
                    animationSpec = tween(DashboardLogic.BALANCE_ANIM_MS), label = "bilancioBarra")
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(DashboardLogic.deltaText(animatedDelta.toDouble()),
                        style = MaterialTheme.typography.headlineLarge, color = Color.White, fontWeight = FontWeight.ExtraBold)
                    Text(DashboardLogic.deltaTag(sum?.deltaKcal),
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                }
                Box(Modifier.fillMaxWidth().padding(top = 5.dp).height(DashboardLogic.VS_BAR_HEIGHT_DP.dp).clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.14f))) {
                    Box(Modifier.fillMaxWidth(animatedFraction).fillMaxHeight().clip(RoundedCornerShape(4.dp))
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
        }
        // Lotto 790 (E62, C.12): il vuoto sotto la facciata si
        // distribuisce tra le sezioni (VOID_SPACERS spacer a peso),
        // mai un fondo nero unico; la pagina resta non scorrevole.
        Spacer(Modifier.weight(1f))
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
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), color = Color.White, fontWeight = FontWeight.ExtraBold)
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
            // Lotto 768 (E50, quadro C.1): tre gruppi a peso uguale,
            // niente freccia in coda (rimozione dichiarata nel
            // manifesto 768-769; la tessera resta toccabile) — il
            // terzo valore «Ore attive» non viene piu' tagliato.
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DashboardLogic.MINUTES_ROW_GAP_DP.dp)) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.Favorite, contentDescription = "Cardio", tint = Color(0xFFE5484D), modifier = Modifier.size(DashboardLogic.MINUTES_ICON_DP.dp))
                    Text("Cardio ${DashboardLogic.minutesText(sum?.cardioMin)}",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.FitnessCenter, contentDescription = "Pesi", tint = Color(0xFF2FCE7E), modifier = Modifier.size(DashboardLogic.MINUTES_ICON_DP.dp))
                    Text("Pesi ${DashboardLogic.minutesText(sum?.strengthMin)}",
                        style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Filled.DirectionsWalk, contentDescription = "Ore attive", tint = EvoTokens.Silver, modifier = Modifier.size(DashboardLogic.MINUTES_ICON_DP.dp))
                    Text(DashboardLogic.activeHoursText(sum?.activeTotalMin),
                        style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                }
            }
        }
        Spacer(Modifier.weight(1f))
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
        // Lotto 807 (E68, V4-07): la riga statistiche e' ad altezza
        // forzata (tessera Peso con sparkline+chip); il contenuto
        // corto di Passi/Distanza si CENTRA in verticale invece di
        // lasciare ~40% di vuoto tutto sotto il valore.
        verticalArrangement = Arrangement.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
            color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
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
