package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.pointerInput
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
/**
 * Maniglia della barra a scomparsa (lotto 604): a barra nascosta
 * resta SOLO questa linea sottile centrata al bordo inferiore
 * (sopra gli insets di sistema). La zona di tocco e' piu' alta
 * della linea: tocco sull'area o swipe verso l'alto dal bordo
 * richiama la barra (onReveal).
 */
@Composable
fun FloatingBarHandle(onReveal: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .height(BAR_HANDLE_ZONE_HEIGHT_DP.dp)
            .clickable { onReveal() }
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount < -4f) onReveal()
                }
            },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier.padding(bottom = 7.dp).width(BAR_HANDLE_WIDTH_DP.dp)
                .height(BAR_HANDLE_HEIGHT_DP.dp).clip(RoundedCornerShape(3.dp))
                .background(EvoTokens.SilverDim.copy(alpha = 0.55f)),
        )
    }
}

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
            .padding(horizontal = 6.dp, vertical = FLOATING_BAR_VERTICAL_PADDING_DP.dp),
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
                        // Lotto 589: tasto centrale DASHBOARD piu' grande
                        // e in evidenza — cerchio verde, sola icona.
                        Box(
                            itemModifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (!selected) onNavigate(item.destination.route) }
                                .padding(vertical = 2.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(FLOATING_BAR_CENTER_SIZE_DP.dp).offset(y = (-12).dp)
                                    .clip(CircleShape).background(EvoTokens.Primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    Icons.Filled.Dashboard,
                                    contentDescription = DashboardLogic.LABEL,
                                    tint = EvoTokens.OnPrimary,
                                    modifier = Modifier.size(FLOATING_BAR_CENTER_ICON_SIZE_DP.dp),
                                )
                            }
                        }
                    } else {
                        // Lotto 589: SOLE ICONE vere (niente etichette,
                        // niente segnaposto «•»): nome accessibile dalla
                        // label della destinazione.
                        Box(
                            itemModifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { if (!selected) onNavigate(item.destination.route) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = when (floatingBarIconName(item.destination.route)) {
                                    "home" -> Icons.Filled.Home
                                    "fitness" -> Icons.Filled.FitnessCenter
                                    "book" -> Icons.Filled.MenuBook
                                    "more" -> Icons.Filled.MoreHoriz
                                    else -> Icons.Filled.Circle
                                },
                                contentDescription = item.destination.label,
                                tint = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                modifier = Modifier.size(FLOATING_BAR_ICON_SIZE_DP.dp),
                            )
                        }
                    }
                }
                // Ultima voce della barra scorrevole: sola icona «+»,
                // apre gli inserimenti manuali (stesso foglio di prima).
                BottomBarItem.Insert -> Box(
                    itemModifier.clickable { onQuickAdd() }.padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    androidx.compose.material3.Icon(
                        Icons.Filled.Add,
                        contentDescription = DashboardLogic.INSERT_LABEL,
                        tint = EvoTokens.Primary,
                        modifier = Modifier.size(FLOATING_BAR_ICON_SIZE_DP.dp),
                    )
                }
            }
        }
    }
}
