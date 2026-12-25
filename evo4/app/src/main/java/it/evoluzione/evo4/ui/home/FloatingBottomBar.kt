package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Barra inferiore FLUTTUANTE condivisa (passo 473, rifinitura da
 * collaudo Nicola 2026-12-24 06:30): vive a livello di CONTENITORE
 * dell'app (MainActivity) ed e' visibile in OGNI schermata, non piu'
 * solo dentro la Home. Rispetto al passo 469: un po' piu' BASSA
 * (spazio sotto 6dp oltre agli insets di sistema), un PELO
 * TRASPARENTE (sfondo con alpha da FloatingBarLogic, il contenuto
 * sotto si intravede appena) e un po' piu' STRETTA (margini laterali
 * 28dp). Voci, etichette intere su una riga (NavLabelLogic) e
 * scorrimento orizzontale quando le voci non entrano: invariati.
 */
@Composable
fun FloatingBottomBar(
    selectedRoute: String,
    onQuickAdd: () -> Unit,
    onNavigate: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val spec = floatingBarSpec(LocalConfiguration.current.screenWidthDp)
    val shape = RoundedCornerShape(spec.cornerRadiusDp.dp)
    Row(
        modifier
            .padding(horizontal = spec.horizontalMarginDp.dp)
            .navigationBarsPadding()
            .padding(bottom = spec.bottomGapDp.dp)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(EvoTokens.Surface.copy(alpha = spec.backgroundAlpha))
            .border(1.dp, EvoTokens.Divider, shape)
            .then(
                if (spec.horizontalScroll) Modifier.horizontalScroll(rememberScrollState())
                else Modifier.fillMaxWidth(),
            )
            .padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EvoBottomBar.forEach { item ->
            val itemModifier = if (spec.horizontalScroll) {
                Modifier.widthIn(min = spec.itemMinWidthDp.dp)
            } else {
                Modifier.weight(1f)
            }
            when (item) {
                is BottomBarItem.Dest -> {
                    val selected = item.destination.route == selectedRoute
                    if (item.destination == it.evoluzione.evo4.navigation.EvoDestination.DASHBOARD) {
                        // Lotto 582: tasto centrale DASHBOARD — cerchio
                        // verde con icona riepilogo, etichetta sotto.
                        Column(
                            itemModifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (!selected) onNavigate(item.destination.route) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(HomeDensity.QUICK_ADD_SIZE_DP.dp).offset(y = (-10).dp)
                                    .clip(CircleShape).background(EvoTokens.Primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    Icons.Filled.Dashboard,
                                    contentDescription = DashboardLogic.LABEL,
                                    tint = EvoTokens.OnPrimary,
                                )
                            }
                            Text(
                                DashboardLogic.LABEL,
                                maxLines = 1, softWrap = false,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = navLabelSpec(DashboardLogic.LABEL).fontSizeSp.sp, letterSpacing = 0.sp,
                                ),
                                color = EvoTokens.Primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    } else {
                        Column(
                            itemModifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (!selected) onNavigate(item.destination.route) }
                                .padding(vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text("•", color = if (selected) EvoTokens.Primary else EvoTokens.SilverDim)
                            val labelSpec = navLabelSpec(item.destination.label)
                            Text(
                                item.destination.label,
                                maxLines = labelSpec.maxLines, softWrap = labelSpec.softWrap,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = labelSpec.fontSizeSp.sp, letterSpacing = 0.sp,
                                ),
                                color = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
                // Lotto 582: ultima voce della barra scorrevole —
                // apre gli inserimenti manuali (stesso foglio di prima).
                BottomBarItem.Insert -> Box(
                    itemModifier.clickable { onQuickAdd() }.padding(horizontal = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        DashboardLogic.INSERT_LABEL,
                        maxLines = 1, softWrap = false,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
        }
    }
}
