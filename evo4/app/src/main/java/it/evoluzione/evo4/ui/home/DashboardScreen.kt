package it.evoluzione.evo4.ui.home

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    // Lotto 990 (Coppia B · B1, pattern ℹ): pannello chiuso di default.
    var showInfo by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(EvoTokens.Bg)
            .pageEntryMotion()
            .statusBarsPadding().navigationBarsPadding()
            .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = DashboardLogic.PAGE_V_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(DashboardLogic.SECTION_GAP_DP.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(DashboardLogic.LABEL, style = MaterialTheme.typography.titleLarge,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            // Lotto 990 (Coppia B · B1, pattern ℹ): fonti, allarmi,
            // tempi e «cosa non vedi qui» solo dietro il tap su ℹ.
            InfoPanelButton(showInfo) { showInfo = !showInfo }
        }
        HomeRefreshBar(dash, refreshStatusText, state.refreshLastUpdateText) { onRefresh() }
        if (showInfo) {
            InfoPanelView(InfoPanelLogic.panelLines(dash, state.refreshLastUpdateText, InfoSurface.DASHBOARD))
        }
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
            // Lotto 869 (K5/K6, mockup 35): NIENTE sparkline nel Peso
            // (illeggibile e coperta, diagnosi chat 6 sulla 1075) —
            // le tre tessere hanno UNA sola struttura: etichetta,
            // valore con unita' piccola, riga di contesto (Peso =
            // variazione 7 giorni scritta; Passi = obiettivo con
            // check; Distanza = «oggi»).
            StatTile(StatTileSpec("PESO", corpo?.big?.getOrNull(0)?.valueText ?: "N/D",
                DashboardTilesLogic.weightContextText(sum?.weightSpark),
                DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT)), onNavigate, Modifier.weight(1f))
            StatTile(StatTileSpec("PASSI", attivita?.big?.getOrNull(0)?.valueText ?: "N/D",
                DashboardTilesLogic.stepsContextText(sum?.stepsToday, sum?.stepsGoal ?: 10_000),
                DashboardLogic.tapRouteFor(DashboardLogic.Block.STEPS)), onNavigate, Modifier.weight(1f))
            StatTile(StatTileSpec("DISTANZA", attivita?.big?.getOrNull(1)?.valueText ?: "N/D",
                DashboardTilesLogic.DISTANCE_CONTEXT_TEXT,
                DashboardLogic.tapRouteFor(DashboardLogic.Block.DISTANCE)), onNavigate, Modifier.weight(1f))
        }
        // ---- MINUTI ATTIVI a tutta larghezza ----
        // Lotto 869 (K7, mockup 35): tre RIGHE SEPARATE, ognuna con
        // la sua destinazione — Cardio -> attivita' cardio, Pesi ->
        // attivita' pesi (rotte distinte in DashboardLogic; sulla
        // 1075 entrambe finivano sulla scheda PESI); l'etichetta e
        // le Ore attive sono inerti, come chiesto da Nicola.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
                .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
                .padding(DashboardLogic.TILE_PADDING_DP.dp),
        ) {
            Text("MINUTI ATTIVI", style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
                color = Color(0xFFE8B54D), fontWeight = FontWeight.Bold, maxLines = 1)
            MinutesRow(Icons.Filled.Favorite, Color(0xFFE5484D),
                "Cardio ${DashboardLogic.minutesText(sum?.cardioMin)}",
                DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.CARDIO), onNavigate)
            MinutesRow(Icons.Filled.FitnessCenter, Color(0xFF2FCE7E),
                "Pesi ${DashboardLogic.minutesText(sum?.strengthMin)}",
                DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.PESI), onNavigate)
            MinutesRow(Icons.Filled.DirectionsWalk, EvoTokens.Silver,
                "Ore attive ${DashboardLogic.activeHoursText(sum?.activeTotalMin)}",
                DashboardTilesLogic.minutesRowRoute(DashboardTilesLogic.MinutesRow.ACTIVE_HOURS), onNavigate)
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

/** Lotto 869 (K6): dati di una tessera statistica uniforme. */
private data class StatTileSpec(val label: String, val value: String, val context: String, val route: String)

@Composable
private fun StatTile(spec: StatTileSpec, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    // Lotto 869 (K6): struttura UNICA per Peso/Passi/Distanza —
    // etichetta, valore su una riga con unita' piu' piccola, riga
    // di contesto sotto; allineamento in testa per tutte e tre
    // (sostituisce la centratura del lotto 807, legata alla vecchia
    // tessera Peso con sparkline: rimozione dichiarata in manifesto).
    val (valuePart, unitPart) = DashboardTilesLogic.statValueParts(spec.value)
    Column(
        modifier.fillMaxHeight().clip(RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .border(1.dp, EvoTokens.Divider, RoundedCornerShape(DashboardLogic.TILE_RADIUS_DP.dp))
            .clickable { onNavigate(spec.route) }.padding(DashboardLogic.TILE_PADDING_DP.dp),
    ) {
        Text(spec.label, style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.3.sp),
            color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(valuePart, style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp), color = Color.White, fontWeight = FontWeight.ExtraBold, maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            if (unitPart != null) {
                Text(unitPart, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold, maxLines = 1)
            }
        }
        Text(spec.context, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim, maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun MinutesRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: Color,
    text: String, route: String?, onNavigate: (String) -> Unit) {
    // Lotto 869 (K7): riga separata della tessera Minuti attivi;
    // route null = riga inerte (Ore attive), nessun tocco morto.
    // Icona decorativa: il testo accanto la descrive (contentDescription null).
    Row(
        Modifier.fillMaxWidth().padding(top = DashboardTilesLogic.MINUTES_ROW_TOP_DP.dp)
            .then(if (route != null) Modifier.clickable { onNavigate(route) } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(DashboardLogic.MINUTES_ICON_DP.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        if (route != null) {
            Spacer(Modifier.weight(1f))
            Text("›", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
        }
    }
}
