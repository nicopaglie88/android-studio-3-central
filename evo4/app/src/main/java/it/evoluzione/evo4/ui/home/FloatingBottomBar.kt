package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Barra dei menu FISSA (mockup 27, scelta di Nicola 2026-12-27
 * 17:18 «5, il piu' sempre fisso»): a tutta larghezza, sempre
 * visibile (mai auto-hide, mai pillola fluttuante), 5 voci con
 * icona + etichetta piccola A PARI ALTEZZA, voce attiva in verde
 * (Dashboard compresa: verde, NON rialzata), e «+ Inserisci»
 * integrato all'estremita' destra, separato da una linea
 * verticale, con tasto circolare verde ed etichetta sotto.
 * Sostituisce la barra fluttuante (469/473/477/589) e quella a
 * scomparsa (604, scelta A) su decisione esplicita di Nicola.
 */
@Composable
fun FloatingBottomBar(
    selectedRoute: String,
    onQuickAdd: () -> Unit,
    onNavigate: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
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
                            // Lotto 769 (E51, T6-05): il tap naviga SEMPRE —
                            // dalle pagine figlie la voce selezionata e' quella
                            // del genitore (es. «altro» su Storici/Evoluzione)
                            // ma la schermata non e' la destinazione: sopprimere
                            // il tap la rendeva inerte.
                            Modifier.weight(1f).clickable { onNavigate(item.destination.route) }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            androidx.compose.material3.Icon(
                                imageVector = when (floatingBarIconName(item.destination.route)) {
                                    "home" -> Icons.Filled.Home
                                    "fitness" -> Icons.Filled.FitnessCenter
                                    "dashboard" -> Icons.Filled.Dashboard
                                    "book" -> Icons.Filled.MenuBook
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
                    BottomBarItem.Insert -> {
                        Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(40.dp)
                            .background(EvoTokens.Divider))
                        Column(
                            Modifier.widthIn(min = 56.dp).clickable { onQuickAdd() }
                                .padding(vertical = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(EvoTokens.Primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                androidx.compose.material3.Icon(
                                    Icons.Filled.Add,
                                    contentDescription = DashboardLogic.INSERT_LABEL,
                                    tint = EvoTokens.OnPrimary,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Text(
                                "Inserisci",
                                color = EvoTokens.Primary,
                                fontSize = navLabelSpec("Inserisci").fontSizeSp.sp,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
