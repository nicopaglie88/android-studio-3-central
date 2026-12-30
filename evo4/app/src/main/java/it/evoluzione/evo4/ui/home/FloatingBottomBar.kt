package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.EvoOtherDestination
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Barra dei menu NUOVA (lotto 915, E97/scheda n. 19, decisione di
 * Nicola 2026-12-29 11:40–11:42 — SUPERA la forma del mockup 27):
 * fissa a tutta larghezza e sempre visibile; ordine Oggi ·
 * Allenamento · Diario · Dashboard con icona + etichetta piccola
 * a pari altezza, voce attiva in verde NON rialzata; «Altro» nel
 * posto SEPARATO ex-Inserisci, oltre la linea verticale; il «+»
 * e' un cerchietto verde SOPRA la barra, a destra (area Altro),
 * e apre il menu' di inserimento esistente (onQuickAdd) — dal
 * lotto 964 (T6-44) visibile SOLO nella scheda Altro.
 * POSIZIONE (lotto 968, scheda n. 27): il «+» sta in FLUSSO sopra
 * la barra (riga propria nella Column, stacco gapAboveBarDp),
 * nell'area della pagina: mai un overlay ancorato al fondo, mai
 * sovrapposto alla voce «Altro» della barra.
 * Icone piu' curate: Diario = ristorante, Dashboard = griglia.
 */
@Composable
fun FloatingBottomBar(
    selectedRoute: String,
    onQuickAdd: () -> Unit,
    onNavigate: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth()) {
        // «+» SOPRA la barra (scheda n. 19 + posizione scheda
        // n. 27, lotto 968): riga propria in flusso, lato destro,
        // staccata dalla barra di gapAboveBarDp — fluttua
        // nell'area della pagina, la voce «Altro» resta intera.
        // Lotto 964 (E108/T6-44): reso SOLO nella scheda Altro —
        // assente da Dashboard/Allenamento/Diario/Oggi (barPlusVisible).
        if (barPlusVisible(selectedRoute)) {
        val plus = barPlusSpec()
        Box(
            Modifier.fillMaxWidth()
                .padding(end = plus.endMarginDp.dp, bottom = plus.gapAboveBarDp.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Box(
                Modifier.size(plus.diameterDp.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(EvoTokens.Primary)
                    .clickable { onQuickAdd() },
                contentAlignment = Alignment.Center,
            ) {
                androidx.compose.material3.Icon(
                    Icons.Filled.Add,
                    contentDescription = DashboardLogic.INSERT_LABEL,
                    tint = EvoTokens.OnPrimary,
                    modifier = Modifier.size(plus.iconSizeDp.dp),
                )
            }
        }
        }
        Column(
            Modifier.fillMaxWidth()
                .background(EvoTokens.Surface)
                .navigationBarsPadding(),
        ) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(EvoTokens.Divider))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EvoBottomBar.forEach { item ->
                    when (item) {
                        is BottomBarItem.Dest -> {
                            val selected = item.destination.route == selectedRoute
                            val spec = navLabelSpec(item.destination.label)
                            Column(
                                // Lotto 769 (E51, T6-05): il tap naviga SEMPRE.
                                Modifier.weight(1f).clickable { onNavigate(item.destination.route) }
                                    .padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = when (floatingBarIconName(item.destination.route)) {
                                        "home" -> Icons.Filled.Home
                                        "fitness" -> Icons.Filled.FitnessCenter
                                        "grid" -> Icons.Filled.GridView
                                        "restaurant" -> Icons.Filled.RestaurantMenu
                                        "more" -> Icons.Filled.MoreHoriz
                                        else -> Icons.Filled.Circle
                                    },
                                    contentDescription = item.destination.label,
                                    tint = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                    modifier = Modifier.size(FLOATING_BAR_ICON_SIZE_DP.dp),
                                )
                                Text(
                                    item.destination.label,
                                    color = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                    fontSize = spec.fontSizeSp.sp,
                                    maxLines = spec.maxLines,
                                    softWrap = spec.softWrap,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                        BottomBarItem.Other -> {
                            // «Altro» separato, nel posto ex-Inserisci (scheda 19).
                            Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(40.dp)
                                .background(EvoTokens.Divider))
                            val selected = EvoOtherDestination.route == selectedRoute
                            val spec = navLabelSpec(EvoOtherDestination.label)
                            Column(
                                Modifier.widthIn(min = 56.dp).clickable { onNavigate(EvoOtherDestination.route) }
                                    .padding(vertical = 2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = Icons.Filled.MoreHoriz,
                                    contentDescription = EvoOtherDestination.label,
                                    tint = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                    modifier = Modifier.size(FLOATING_BAR_ICON_SIZE_DP.dp),
                                )
                                Text(
                                    EvoOtherDestination.label,
                                    color = if (selected) EvoTokens.Primary else EvoTokens.Silver,
                                    fontSize = spec.fontSizeSp.sp,
                                    maxLines = spec.maxLines,
                                    softWrap = spec.softWrap,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                        BottomBarItem.Insert -> {
                            // Non piu' reso: il «+» vive sopra la barra (lotto 915).
                        }
                    }
                }
            }
        }
    }
}
