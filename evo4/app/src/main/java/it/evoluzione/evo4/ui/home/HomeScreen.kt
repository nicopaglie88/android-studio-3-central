package it.evoluzione.evo4.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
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
fun HomeScreen(state: HomeState, onCardClick: (String) -> Unit = {}, onDateChange: (String) -> Unit = {}) {
    var showQuickAdd by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = EvoTokens.Bg,
    ) { padding ->
      Box(Modifier.padding(padding).fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = HomeDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(HomeDensity.CARD_SPACING_DP.dp),
        ) {
            SyncStrip(state.sync) { onCardClick("evoluzione") }
            // Navigazione per data (passo 468): frecce ‹ › e scelta del
            // giorno al tocco sulla data; la dashboard sotto mostra
            // valori e LED del giorno scelto.
            state.dashboard?.let { dash ->
                DateSelector(dash.selectedIso, dash.todayIso, onDateChange)
            }
            HeroCard(state.hero) { onCardClick("allenamento") }
            // Dashboard stile EVO 2.0 (passi 467-468): SOLO sezioni con
            // LED di freschezza (verde/rosso, nessun testo); analisi del mattino e trend NON
            // compaiono piu' in Home come paragrafi (restano nel
            // dettaglio/Evoluzione).
            state.dashboard?.sections?.forEach { section ->
                DashboardSection(section) {
                    onCardClick(
                        when (section.title) {
                            "CORPO" -> "corpo"
                            "ATTIVITÀ" -> "passi"
                            "DIARIO OGGI", "DIARIO" -> "diario"
                            else -> "andamento"
                        },
                    )
                }
            }
            // Distanza finale (passo 469): l'ultima riga scorre fin
            // sopra la barra fluttuante, che resta in sovrapposizione.
            Spacer(Modifier.height(FLOATING_BAR_CONTENT_CLEARANCE_DP.dp))
        }
        // Barra fluttuante stile EVO 2.0 (passo 469): sollevata,
        // arrotondata, sempre visibile mentre la pagina scorre sotto.
        FloatingBottomBar({ showQuickAdd = true }, onCardClick, Modifier.align(Alignment.BottomCenter))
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
private fun LedDot(m: DashMetric) {
    // Regola freschezza FINALE (passo 468, Nicola 2026-12-24 05:40):
    // accanto al dato SOLO un LED piccolino — verde = aggiornato,
    // rosso = non aggiornato/fermo. Nessuna scritta di freschezza e
    // nessun testo colorato: valori e descrizioni restano normali.
    val color = if (m.fresh.ledGreen()) EvoTokens.Primary else EvoTokens.Danger
    Box(Modifier.size(8.dp).clip(CircleShape).background(color))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateSelector(selectedIso: String, todayIso: String, onDateChange: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = { onDateChange(shiftDateIso(selectedIso, -1)) }) {
            Text("‹", style = MaterialTheme.typography.headlineSmall, color = EvoTokens.Silver)
        }
        Text(
            dateLabelIT(selectedIso),
            style = MaterialTheme.typography.titleMedium.copy(fontSize = HomeDensity.BODY_SP.sp),
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable { showPicker = true }.padding(horizontal = 8.dp, vertical = 6.dp),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selectedIso != todayIso) {
                TextButton(onClick = { onDateChange(todayIso) }) {
                    Text("Oggi", color = EvoTokens.PrimarySoft)
                }
            }
            TextButton(
                onClick = { onDateChange(shiftDateIso(selectedIso, 1)) },
                enabled = canGoForward(selectedIso, todayIso),
            ) {
                Text("›", style = MaterialTheme.typography.headlineSmall,
                    color = if (canGoForward(selectedIso, todayIso)) EvoTokens.Silver else EvoTokens.SilverDim)
            }
        }
    }
    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = runCatching {
                java.time.LocalDate.parse(selectedIso).toEpochDay() * 86_400_000L
            }.getOrNull(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    showPicker = false
                    pickerState.selectedDateMillis?.let { millis ->
                        val picked = java.time.LocalDate.ofEpochDay(millis / 86_400_000L).toString()
                        // Mai oltre oggi: un giorno futuro si ferma a oggi.
                        onDateChange(if (canGoForward(picked, todayIso) || picked == todayIso) picked else todayIso)
                    }
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Annulla") } },
        ) { DatePicker(state = pickerState, showModeToggle = false) }
    }
}

@Composable
private fun DashboardSection(section: DashSection, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable { onClick() }
            .padding(vertical = 4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            Text(section.title, style = MaterialTheme.typography.labelLarge.copy(fontSize = HomeDensity.LABEL_SP.sp, letterSpacing = 1.6.sp), color = EvoTokens.Gold, fontWeight = FontWeight.Bold)
            Text(section.sourceLabel, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(6.dp))
        HorizontalDivider(color = EvoTokens.Divider, thickness = 2.dp)
        if (section.big.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                section.big.forEach { m ->
                    Column(Modifier.weight(1f)) {
                        Text(m.valueText, style = MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold, maxLines = 1)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(m.label, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                            LedDot(m)
                        }
                    }
                }
            }
        }
        section.rows.forEach { m ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(m.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(m.valueText, style = MaterialTheme.typography.bodyLarge.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    LedDot(m)
                }
            }
            HorizontalDivider(color = EvoTokens.Divider.copy(alpha = 0.5f), thickness = 1.dp)
        }
        section.progress?.let { p ->
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { p }, color = EvoTokens.Primary, trackColor = EvoTokens.Divider, modifier = Modifier.fillMaxWidth())
        }
        section.note?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
        }
    }
}

@Composable
private fun FloatingBottomBar(onQuickAdd: () -> Unit, onNavigate: (String) -> Unit = {}, modifier: Modifier = Modifier) {
    // Barra inferiore FLUTTUANTE stile EVO 2.0 (passo 469, Nicola
    // 2026-12-24 05:54): sollevata dal bordo inferiore, angoli
    // arrotondati, in sovrapposizione sulla pagina che scorre sotto,
    // scorrevole in orizzontale se le voci non entrano. Sopra la barra
    // di navigazione di sistema: navigationBarsPadding PRIMA del
    // margine inferiore, mai coperta dagli insets.
    val spec = floatingBarSpec(LocalConfiguration.current.screenWidthDp)
    val shape = RoundedCornerShape(spec.cornerRadiusDp.dp)
    Row(
        modifier
            .padding(horizontal = spec.horizontalMarginDp.dp)
            .navigationBarsPadding()
            .padding(bottom = spec.bottomGapDp.dp)
            .shadow(12.dp, shape)
            .clip(shape)
            .background(EvoTokens.Surface)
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
                    val selected = item.destination.route == "oggi"
                    Column(
                        itemModifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { if (!selected) onNavigate(item.destination.route) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("•", color = if (selected) EvoTokens.Primary else EvoTokens.SilverDim)
                        // Passi 389+407: etichetta su UNA riga sola,
                        // parola mai spezzata, dimensione da modello di
                        // larghezza con margine reale (NavLabelLogic).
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
                BottomBarItem.QuickAdd -> Box(itemModifier, contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(HomeDensity.QUICK_ADD_SIZE_DP.dp).offset(y = (-10).dp)
                            .clip(CircleShape).background(EvoTokens.Primary).clickable { onQuickAdd() },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("+", color = EvoTokens.OnPrimary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
