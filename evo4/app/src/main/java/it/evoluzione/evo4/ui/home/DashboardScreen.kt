package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Pagina DASHBOARD (lotto 582, mockup approvato 07-Dashboard-EVO4):
 * UNA sola facciata, NESSUNO scorrimento. Tutti i valori vengono
 * dalla dashboard Home gia' calcolata (motore tempo reale): qui
 * solo rendering. Ogni blocco e' toccabile e porta al dettaglio.
 */
@Composable
fun DashboardScreen(
    state: HomeState,
    onRefresh: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
) {
    val dash = state.dashboard
    val sum = dash?.summary
    Column(
        Modifier.fillMaxSize().background(EvoTokens.Bg).statusBarsPadding()
            .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(DashboardLogic.LABEL, style = MaterialTheme.typography.headlineSmall,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        HomeRefreshBar(dash) { onRefresh() }
        // Allenamento attivo: solo se una sessione e' davvero in corso
        // (hero «Riprendi» della Home, stesso dato reale).
        if (state.hero.kind == HeroKind.RESUME_WORKOUT) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(EvoTokens.Surface)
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
        // BILANCIO: delta atteso in grande + tre celle + macro.
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(EvoTokens.Surface)
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE)) }.padding(12.dp),
        ) {
            Text("BILANCIO DI OGGI", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.6.sp),
                color = EvoTokens.Gold, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(DashboardLogic.deltaText(sum?.deltaKcal),
                    style = MaterialTheme.typography.displaySmall, color = EvoTokens.Silver, fontWeight = FontWeight.ExtraBold)
                Text(DashboardLogic.deltaTag(sum?.deltaKcal), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
            }
            Text("A fine giornata: dispendio presunto − calorie assunte",
                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DashCell(Modifier.weight(1f), sum?.soFarKcal?.let { "${fmtIntIT(it)} kcal" } ?: "N/D", "Consumate finora")
                DashCell(Modifier.weight(1f), sum?.projectedKcal?.let { "${fmtIntIT(it)} kcal" } ?: "N/D", "Presunte fine giornata")
                DashCell(Modifier.weight(1f), sum?.let { "${fmtIntIT(it.intakeKcal)} kcal" } ?: "N/D", "Assunte finora")
            }
            if (sum != null) {
                Spacer(Modifier.height(8.dp))
                MacroBar("Proteine", sum.proteinG, sum.proteinGoalG)
                MacroBar("Carboidrati", sum.carbsG, sum.carbsGoalG)
                MacroBar("Grassi", sum.fatG, sum.fatGoalG)
            }
        }
        // Peso · Passi · Distanza dalle sezioni reali della Home.
        // Ogni cella e' toccabile verso il suo dettaglio (lotto 587,
        // spec. approvata: ogni blocco della Dashboard porta al dettaglio).
        val corpo = dash?.sections?.firstOrNull { it.title == "CORPO" }
        val attivita = dash?.sections?.firstOrNull { it.title == "ATTIVITÀ" }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DashCell(Modifier.weight(1f).clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT)) },
                corpo?.big?.getOrNull(0)?.valueText ?: "N/D", "Peso")
            DashCell(Modifier.weight(1f).clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.STEPS)) },
                attivita?.big?.getOrNull(0)?.valueText ?: "N/D", "Passi")
            DashCell(Modifier.weight(1f).clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.DISTANCE)) },
                attivita?.big?.getOrNull(1)?.valueText ?: "N/D", "Distanza")
        }
        // Minuti attivi: SOLE icone (cuore rosso = cardio, manubrio
        // verde = pesi, colori fissati da Nicola) e minuti.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(EvoTokens.Surface)
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_MINUTES)) }.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Text("MINUTI ATTIVI", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                color = EvoTokens.Gold, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Filled.Favorite, contentDescription = "Cardio", tint = Color(0xFFE5484D))
                Text(DashboardLogic.minutesText(sum?.cardioMin), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Icon(Icons.Filled.FitnessCenter, contentDescription = "Pesi", tint = Color(0xFF2FCE7E))
                Text(DashboardLogic.minutesText(sum?.strengthMin), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Filled.DirectionsRun, contentDescription = null, tint = EvoTokens.SilverDim)
        }
        // Salute · Sonno compatto.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(EvoTokens.Surface)
                .clickable { onNavigate(DashboardLogic.tapRouteFor(DashboardLogic.Block.HEALTH_SLEEP)) }.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("SALUTE · SONNO", style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 1.4.sp),
                color = EvoTokens.Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(14.dp))
            Text(sum?.sleepText ?: "N/D", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        }
        Spacer(Modifier.height(FLOATING_BAR_CONTENT_CLEARANCE_DP.dp))
    }
}

@Composable
private fun DashCell(modifier: Modifier, value: String, caption: String) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = EvoTokens.Silver,
            fontWeight = FontWeight.Bold, maxLines = 1)
        Text(caption, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
    }
}

@Composable
private fun MacroBar(name: String, takenG: Double, goalG: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(name, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        Text(DashboardLogic.macroText(takenG, goalG), style = MaterialTheme.typography.bodyMedium,
            color = EvoTokens.Silver, fontWeight = FontWeight.SemiBold)
    }
    LinearProgressIndicator(
        progress = { DashboardLogic.macroFraction(takenG, goalG) },
        color = EvoTokens.Primary, trackColor = EvoTokens.Divider,
        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
    )
}
