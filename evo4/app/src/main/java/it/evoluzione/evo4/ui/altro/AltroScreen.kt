package it.evoluzione.evo4.ui.altro

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.home.InfoPanelButton
import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoPanelView
import it.evoluzione.evo4.ui.pageEntryMotion

/**
 * Sezione «Altro» (SPEC-HOME §2.8): menu delle sezioni secondarie.
 * Passo 407 (raggruppamento chiesto da Nicola): in primo piano solo
 * Evoluzione, Storici, Impostazioni, Account; tutte le altre voci sono
 * sotto l'unica voce contenitore «Strumenti e diagnostica» (lotto 626,
 * area tecnica), apribile al tocco — nessuna voce eliminata. Solo rendering: voci e raggruppamento da
 * AltroLogic (verificata su host).
 * Densita' (passo 198): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194).
 */
@Composable
fun AltroScreen(state: AltroUiState, onBack: () -> Unit = {}, onOpen: (String) -> Unit = {}) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).pageEntryMotion().verticalScroll(rememberScrollState())
                // Lotto 971: padding inferiore maggiorato di
                // altroBottomPaddingDp (base + fascia «+» 72dp), cosi'
                // l'ultima card scorre e si posa interamente sopra la
                // zona del «+» fluttuante, «Apri ›» mai coperto. Il
                // padding sta DOPO verticalScroll: fa parte del
                // contenuto scorrevole e ne estende la corsa.
                .padding(start = AppDensity.SCREEN_H_PADDING_DP.dp, end = AppDensity.SCREEN_H_PADDING_DP.dp,
                    top = AppDensity.SCREEN_V_PADDING_DP.dp,
                    bottom = altroBottomPaddingDp(AppDensity.SCREEN_V_PADDING_DP).dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            // Lotto 992 (Coppia C · C1, pattern ℹ): pannello chiuso
            // di default, superficie InfoSurface.ALTRO.
            var showInfo by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Altro", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                InfoPanelButton(showInfo) { showInfo = !showInfo }
            }
            if (showInfo) {
                InfoPanelView(InfoPanelLogic.altroPanelLines(null))
            }
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
            // Lotto 961 (D4): tre famiglie compatte — intestazione +
            // righe a una riga; a contenitore chiuso la pagina sta in
            // una schermata senza scorrimento (chiude V4-10).
            state.families.forEach { family ->
                Text(family.name.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.SMALL_SP.sp),
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
                family.entries.forEach { entry -> AltroFamilyRow(entry) { routeFor(entry)?.let(onOpen) } }
            }
            var groupOpen by remember { mutableStateOf(false) }
            AltroGroupCard(groupedCount = state.groupedEntries.size, open = groupOpen) { groupOpen = !groupOpen }
            if (groupOpen) {
                state.groupedEntries.forEach { entry -> AltroEntryCard(entry) { routeFor(entry)?.let(onOpen) } }
            }
        }
    }
}

/**
 * Lotto 670 (RILIEVO SESSIONE 2, 2026-12-27, build 927: il contenitore
 * «Strumenti e diagnostica» non reagiva ai tocchi mentre le card voce
 * si'): contenitore come composable CONTROLLATO, provabile da test
 * visivo negli stati chiuso e aperto (AltroScreenshotTest) e da
 * flusso Maestro 06. Struttura del clickable SUPERATA dal lotto 966
 * (E110, ricollaudo 1167 oss. 5: sul dispositivo rispondeva solo il
 * corpo card, non la zona «Apri ›»): ora il clickable e' il PRIMO
 * modifier della card, area di tocco = intera superficie.
 */
@Composable
fun AltroGroupCard(groupedCount: Int, open: Boolean, onToggle: () -> Unit) {
    Column(
        // Lotto 966 (E110, ricollaudo 1167 oss. 5): clickable PRIMO
        // modifier, a larghezza piena e prima di clip/background/
        // padding — l'area di tocco e' per costruzione l'INTERA card,
        // zona «Apri ›» e fascia di padding incluse. Prima il
        // clickable stava in coda alla catena (.then dopo
        // clip/background, ritocco del lotto 670) e sul dispositivo
        // rispondeva solo il corpo card, non la zona «Apri ›».
        Modifier.fillMaxWidth().clickable { onToggle() }
            .clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = ALTRO_GROUP_V_PADDING_DP.dp),
    ) {
        Row {
            Text(ALTRO_GROUP_LABEL, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(if (open) "Chiudi ›" else "Apri ›", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                color = EvoTokens.Primary)
        }
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text("$groupedCount sezioni", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    }
}

/** Lotto 961 (D4): riga compatta di famiglia — UNA riga sola
 *  (etichetta + stato), stessa struttura cliccabile delle card voce. */
@Composable
fun AltroFamilyRow(entry: AltroEntry, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .then(if (entry.available) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = ALTRO_FAMILY_ROW_V_PADDING_DP.dp),
    ) {
        Text(entry.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(entry.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
            color = if (entry.available) EvoTokens.Primary else EvoTokens.SilverDim)
    }
}

@Composable
fun AltroEntryCard(entry: AltroEntry, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .then(if (entry.available) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = ALTRO_ENTRY_V_PADDING_DP.dp),
    ) {
        Row {
            Text(entry.label, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            Text(entry.statusText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                color = if (entry.available) EvoTokens.Primary else EvoTokens.SilverDim)
        }
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(entry.description, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
    }
}
