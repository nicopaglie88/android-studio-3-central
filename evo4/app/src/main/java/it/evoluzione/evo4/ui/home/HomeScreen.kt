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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.pageEntryMotion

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
fun HomeScreen(state: HomeState, onCardClick: (String) -> Unit = {}, onDateChange: (String) -> Unit = {}, onRefresh: () -> Unit = {}, refreshStatusText: String? = null) {
    Scaffold(
        containerColor = EvoTokens.Bg,
    ) { padding ->
      Box(Modifier.padding(padding).fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().pageEntryMotion().verticalScroll(rememberScrollState())
                .padding(horizontal = HomeDensity.SCREEN_H_PADDING_DP.dp, vertical = HomeDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(HomeDensity.CARD_SPACING_DP.dp),
        ) {
            // Riga «Aggiorna» (passo 480): al posto della vecchia
            // striscia sync, nella stessa posizione in alto. Tutta la
            // riga e' il tasto di aggiornamento manuale di entrambi i
            // canali; il contorno dice lo stato complessivo.
            HomeRefreshBar(state.dashboard, refreshStatusText, state.refreshLastUpdateText) { onRefresh() }
            // Lotto 990 (Coppia B · B1, pattern ℹ): informazioni
            // tecniche (fonti, allarmi, tempi, cosa non vedi qui)
            // solo dietro il tap su ℹ, pannello chiuso di default.
            var showInfo by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                InfoPanelButton(showInfo) { showInfo = !showInfo }
            }
            if (showInfo) {
                InfoPanelView(InfoPanelLogic.panelLines(state.dashboard, state.refreshLastUpdateText, InfoSurface.OGGI))
            }
            // Navigazione per data (passo 468): frecce ‹ › e scelta del
            // giorno al tocco sulla data; la dashboard sotto mostra
            // valori e LED del giorno scelto.
            state.dashboard?.let { dash ->
                DateSelector(dash.selectedIso, dash.todayIso, onDateChange)
            }
            // Lotto 583 (decisione di Nicola 2026-12-25 15:04): la card
            // «Prossima azione» NON sta piu' in Home/Oggi — vive in
            // Allenamento (NextActionCard). Qui restano Aggiorna, data
            // e le sezioni dashboard.
            // Dashboard stile EVO 2.0 (passi 467-468): SOLO sezioni con
            // LED di freschezza (verde/rosso, nessun testo); analisi del mattino e trend NON
            // compaiono piu' in Home come paragrafi (restano nel
            // dettaglio/Evoluzione).
            // Lotto 900 (E87, scheda n. 6): Oggi e' la LINEA DEL GIORNO,
            // non le sezioni della Dashboard (che resta la vetrina dei
            // numeri nella sua schermata). Ripiego alle sezioni solo per
            // stati costruiti fuori da assembleHome (oggiLinea null).
            if (state.oggiLinea != null) {
                OggiLineaView(state.oggiLinea, onCardClick)
            } else {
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
            }
            // Distanza finale (passo 469): l'ultima riga scorre fin
            // sopra la barra fluttuante, che resta in sovrapposizione.
            Spacer(Modifier.height(FLOATING_BAR_CONTENT_CLEARANCE_DP.dp))
        }
        // Passo 473: la barra fluttuante NON vive piu' qui — sta nel
        // contenitore dell'app (MainActivity) ed e' visibile in ogni
        // schermata; qui resta solo la distanza finale del contenuto.
      }
    }
}
/**
 * Lotto 900 (E87): resa della linea del giorno — filo verticale,
 * un evento per riga (ora vera o nessuna ora, titolo, UN dettaglio),
 * marcatore ADESSO verde prima del Riepilogo serale di oggi.
 */
@Composable
private fun OggiLineaView(linea: OggiLineaState, onCardClick: (String) -> Unit) {
    Text(OGGI_LINEA_SUBTITLE, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    linea.emptyNote?.let {
        CardBox(onClick = {}) {
            Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver)
        }
    }
    Column(Modifier.fillMaxWidth().padding(start = 6.dp)) {
        linea.events.forEach { ev ->
            if (linea.showNowMarker && ev.kind == OggiEventoKind.RIEPILOGO) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(linea.nowLabel ?: "ADESSO", style = MaterialTheme.typography.labelLarge.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.weight(1f).height(2.dp).background(EvoTokens.Primary))
                }
            }
            val titleColor = if (ev.future) EvoTokens.SilverDim else EvoTokens.Silver
            val detailColor = if (ev.future) EvoTokens.SilverDim else EvoTokens.SilverDim
            Row(
                Modifier.fillMaxWidth()
                    .then(if (ev.route != null) Modifier.clickable { onCardClick(ev.route) } else Modifier)
                    .padding(vertical = 7.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(Modifier.size(14.dp).clip(CircleShape)
                    .background(if (ev.future) EvoTokens.Divider else EvoTokens.Primary))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    if (ev.timeLabel != null) {
                        Text(ev.timeLabel, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                    Text(ev.title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = HomeDensity.BODY_SP.sp), color = titleColor, fontWeight = FontWeight.SemiBold)
                    Text(ev.detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = HomeDensity.SMALL_SP.sp), color = detailColor)
                }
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
fun HomeRefreshBar(dashboard: HomeDashboard?, statusText: String? = null, lastUpdateText: String? = null, onClick: () -> Unit) {
    // Forma (passo 480, Nicola 2026-12-24 08:07): riga a tutta
    // larghezza, altezza ridotta, tutta cliccabile; «Zepp» da una
    // parte e «Health» dall'altra, separate da una barra verticale
    // corta; contorno verde/giallo/rosso secondo HomeRefreshBarLogic.
    // Icone (passo 488, Nicola 2026-12-24 12:30): le ICONE ORIGINALI
    // delle due app (lette via PackageManager dalle app installate,
    // ripiego su asset incluso), MAI distintivi con lettera.
    val borderColor = when (
        HomeRefreshBarLogic.borderFor(dashboard?.zeppFresh ?: false, dashboard?.healthFresh ?: false)
    ) {
        HomeRefreshBorder.GREEN -> EvoTokens.Primary
        HomeRefreshBorder.YELLOW -> EvoTokens.Gold
        HomeRefreshBorder.RED -> EvoTokens.Danger
    }
    Row(
        Modifier.fillMaxWidth().height(HomeRefreshBarLogic.ROW_HEIGHT_DP.dp)
            .clip(RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt)
            .border(2.dp, borderColor, RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp))
            .clickable { onClick() }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        // Lotto 911 (E99, scheda n. 21): canali spostati a sinistra e
        // orario dell'ultimo aggiornamento a destra; senza orario
        // noto resta la disposizione centrata di prima. Altezza e
        // forma della striscia invariate.
        horizontalArrangement = if (statusText == null &&
            HomeRefreshBarLogic.lastUpdateLabel(lastUpdateText) != null) Arrangement.SpaceBetween else Arrangement.Center,
    ) {
        if (statusText != null) {
            // Lotto 601: stato di attesa VISIBILE nella riga (prima
            // viveva solo in Evoluzione e la riga sembrava ferma).
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = borderColor, strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(10.dp))
            Text(statusText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.SemiBold, maxLines = 1)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChannelChannel(ChannelIconLogic.ZEPP_SPEC)
                Spacer(Modifier.width(18.dp))
                Box(
                    Modifier.width(2.dp)
                        .height((HomeRefreshBarLogic.ROW_HEIGHT_DP * HomeRefreshBarLogic.DIVIDER_HEIGHT_FRACTION).dp)
                        .background(EvoTokens.SilverDim),
                )
                Spacer(Modifier.width(18.dp))
                ChannelChannel(ChannelIconLogic.HEALTH_SPEC)
            }
            // Lotto 911 (E99): orario vero dell'ultimo aggiornamento
            // dati, a destra; assente finche' il canale non lo espone.
            HomeRefreshBarLogic.lastUpdateLabel(lastUpdateText)?.let { label ->
                Text(label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp),
                    color = EvoTokens.SilverDim, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }
    }
}

/**
 * Lotto 990 (Coppia B · B1, pattern ℹ): bottone «ℹ» a scala
 * compatta; il pannello compare solo se aperto col tap.
 */
@Composable
fun InfoPanelButton(open: Boolean, onToggle: () -> Unit) {
    TextButton(onClick = onToggle) {
        Text(InfoPanelLogic.INFO_BUTTON_TEXT,
            style = MaterialTheme.typography.titleMedium.copy(fontSize = 18.sp),
            color = if (open) EvoTokens.Primary else EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
    }
}

/** Pannello ℹ a scala compatta (testi da InfoPanelLogic, verificati su host). */
@Composable
fun InfoPanelView(lines: List<String>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .border(1.dp, EvoTokens.Divider, RoundedCornerShape(HomeDensity.CARD_RADIUS_DP.dp))
            .padding(HomeDensity.CARD_PADDING_DP.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(InfoPanelLogic.PANEL_TITLE,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = InfoPanelLogic.TITLE_SP.sp),
            color = EvoTokens.Gold, fontWeight = FontWeight.Bold)
        lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall.copy(fontSize = InfoPanelLogic.BODY_SP.sp), color = EvoTokens.Silver)
        }
    }
}

@Composable
private fun ChannelChannel(spec: ChannelIconSpec) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ChannelAppIcon(spec)
        Spacer(Modifier.width(8.dp))
        Text(spec.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = HomeDensity.BODY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * Icona originale dell'app del canale (passo 488): prova i pacchetti
 * candidati via PackageManager e disegna l'icona vera dell'app
 * installata; se nessuna candidata e' installata, usa l'asset incluso
 * che riproduce l'icona originale. Dimensione = quella dei vecchi
 * distintivi (24dp da ChannelIconSpec).
 */
@Composable
private fun ChannelAppIcon(spec: ChannelIconSpec) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val sizeDp = spec.iconSizeDp.dp
    val appIcon = remember(spec.label) {
        val pm = context.packageManager
        val pkg = ChannelIconLogic.installedPackageFor(
            spec,
            spec.candidatePackages.filter { candidate ->
                runCatching { pm.getApplicationInfo(candidate, 0) }.isSuccess
            }.toSet(),
        )
        pkg?.let { runCatching { pm.getApplicationIcon(it) }.getOrNull() }
    }
    if (appIcon != null) {
        val bitmap = remember(appIcon) {
            val bmp = android.graphics.Bitmap.createBitmap(
                appIcon.intrinsicWidth.coerceAtLeast(1),
                appIcon.intrinsicHeight.coerceAtLeast(1),
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(bmp)
            appIcon.setBounds(0, 0, canvas.width, canvas.height)
            appIcon.draw(canvas)
            bmp.asImageBitmap()
        }
        androidx.compose.foundation.Image(
            bitmap = bitmap,
            contentDescription = spec.label,
            modifier = Modifier.size(sizeDp).clip(RoundedCornerShape(6.dp)),
        )
    } else {
        val fallbackId = when (spec.fallbackAssetName) {
            "ic_channel_zepp" -> it.evoluzione.evo4.R.drawable.ic_channel_zepp
            else -> it.evoluzione.evo4.R.drawable.ic_channel_health
        }
        androidx.compose.foundation.Image(
            painter = androidx.compose.ui.res.painterResource(fallbackId),
            contentDescription = spec.label,
            modifier = Modifier.size(sizeDp).clip(RoundedCornerShape(6.dp)),
        )
    }
}

@Composable
private fun LedDot(m: DashMetric) {
    // Regola freschezza FINALE (passo 468, Nicola 2026-12-24 05:40):
    // accanto al dato SOLO un LED piccolino — verde = aggiornato,
    // rosso = non aggiornato/fermo. Nessuna scritta di freschezza e
    // nessun testo colorato: valori e descrizioni restano normali.
    // Eccezione CORPO (lotto 493, Nicola 2026-12-24 16:55): banda a
    // tre colori — verde oggi, GIALLO 1-7 giorni, rosso oltre.
    val color = when (m.ledBand) {
        LedBand.GREEN -> EvoTokens.Primary
        LedBand.YELLOW -> EvoTokens.Gold
        LedBand.RED -> EvoTokens.Danger
    }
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
            if (showBackToToday(selectedIso, todayIso)) {
                // Lotto 562: pulsante vero con azione inequivocabile,
                // mai la scritta «Oggi» che si leggeva come etichetta
                // del giorno in vista (foto dal campo 2026-12-25 13:30).
                OutlinedButton(onClick = { onDateChange(todayIso) }) {
                    Text(BACK_TO_TODAY_LABEL, color = EvoTokens.PrimarySoft)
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
                        onDateChange(clampPickedToToday(picked, todayIso))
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
            // Lotto 990 (B1): l'etichetta fonte della sezione NON
            // sta più in facciata — vive solo nel pannello ℹ
            // («Fonti delle sezioni»), spostamento dichiarato nel
            // manifesto 990; il dato sourceLabel resta invariato.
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
