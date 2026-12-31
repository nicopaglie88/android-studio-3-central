package it.evoluzione.evo4.ui.impostazioni

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import it.evoluzione.evo4.ui.home.InfoPanelButton
import it.evoluzione.evo4.ui.home.InfoPanelLogic
import it.evoluzione.evo4.ui.home.InfoPanelView
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.theme.SaveActionButton

/**
 * Sezione «Impostazioni» (SPEC-HOME §2.8): obiettivi personali locali
 * (passi, allenamenti/settimana, peso obiettivo) con salvataggio reale
 * persistito. Testi e validazione da ImpostazioniLogic (host-verificata);
 * i campi partono dai valori correnti dello stato.
 */
@Composable
fun ImpostazioniScreen(
    state: ImpostazioniUiState,
    onBack: () -> Unit = {},
    onSave: (stepGoal: String, weeklyWorkouts: String, weightGoal: String) -> Unit = { _, _, _ -> },
    onSaveProfile: (heightCm: String, birthYear: String, sex: String, waistCm: String) -> Unit = { _, _, _, _ -> },
    onSaveMacroGoals: (protein: String, carbs: String, fat: String) -> Unit = { _, _, _ -> },
    // Lotto 657 (LOTTO C): chiave Gemini personale di Nicola per la
    // lettura foto della chat alimenti (secondo livello, dopo il
    // codice a barre). Qui arrivano solo presenza e azioni: il
    // valore salvato non viene mai mostrato in questa schermata.
    geminiKeyPresent: Boolean = false,
    onSaveGeminiKey: (String) -> Boolean = { false },
    onClearGeminiKey: () -> Unit = {},
    groupsState: SettingsGroupsUiState? = null,
    onSetGroupsQuery: (String) -> Unit = {},
    onClearGroupsQuery: () -> Unit = {},
    onSetEntryState: (String, SettingsEntryState) -> Unit = { _, _ -> },
    onRemoveEntryState: (String) -> Unit = {},
    // Lotto 929: riferimento FCmax (campo spostato qui dalla schermata Cardio).
    onSetMeasuredMaxHr: (Int) -> Unit = {},
    onSetEstimatedMaxHr: (Int) -> Unit = {},
    onClearMaxHr: () -> Unit = {},
) {
    // Lotto 554 (guasto campo 2026-12-25): bozza LOCALE nata UNA volta dai
    // valori salvati (draftsFromSettings) e mai piu' riletta dallo stato
    // salvato: una ripubblicazione di state.settings (cambio di focus,
    // ricarica) non cancella piu' il testo non salvato; si applica a «Salva».
    val initialDrafts = remember { draftsFromSettings(state.settings) }
    var stepGoal by remember { mutableStateOf(initialDrafts.stepGoal) }
    var weekly by remember { mutableStateOf(initialDrafts.weeklyWorkouts) }
    var weight by remember { mutableStateOf(initialDrafts.weightGoal) }
    var height by remember { mutableStateOf(initialDrafts.height) }
    var birthYear by remember { mutableStateOf(initialDrafts.birthYear) }
    var sex by remember { mutableStateOf(initialDrafts.sex) }
    var waist by remember { mutableStateOf(initialDrafts.waist) }
    var proteinGoal by remember { mutableStateOf(initialDrafts.proteinGoal) }
    var carbsGoal by remember { mutableStateOf(initialDrafts.carbsGoal) }
    var fatGoal by remember { mutableStateOf(initialDrafts.fatGoal) }
    var fcMeasured by remember { mutableStateOf("") }
    var fcAge by remember { mutableStateOf("") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            // Lotto 966 (E110, ricollaudo 1167 oss. 4a): insets di
            // sistema ESPLICITI prima dello scroll (I-APP-01, pattern
            // della Dashboard che funziona): la viewport di scroll e'
            // insettata, back/titolo restano visibili e le righe
            // scrollate non finiscono sotto la barra di stato. Prima
            // la schermata si affidava al solo padding dello Scaffold
            // (nessuna topBar) e l'intestazione risultava coperta.
            Modifier.padding(padding).statusBarsPadding().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            // Lotto 993 (Coppia C · C2, pattern ℹ): pannello chiuso
            // di default, superficie InfoSurface.IMPOSTAZIONI.
            var showInfo by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Impostazioni", style = MaterialTheme.typography.headlineSmall,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                InfoPanelButton(showInfo) { showInfo = !showInfo }
            }
            if (showInfo) {
                InfoPanelView(InfoPanelLogic.settingsPanelLines(null))
            }
            // Lotto 784 (E56, quadro C.4): la scheda-riepilogo in sola
            // lettura e' stata RIMOSSA (dichiarato R19): ripeteva passi,
            // allenamenti, peso e macro gia' visibili nei campi
            // precompilati qui sotto e spingeva «Salva obiettivi» fuori
            // vista. Resta la sua unica informazione non duplicata.
            Text(state.noteText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                OutlinedTextField(stepGoal, { stepGoal = it.filter { c -> c.isDigit() } },
                    label = { Text("Obiettivo passi giornalieri (1.000–50.000)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(weekly, { weekly = it.filter { c -> c.isDigit() } },
                    label = { Text("Allenamenti a settimana (0–7)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(weight, { weight = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    label = { Text("Obiettivo peso kg (vuoto = non impostato)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                // Lotto 808 (E68, V4-03): corpo da pulsante, non testo-link.
                SaveActionButton("Salva obiettivi") { onSave(stepGoal, weekly, weight) }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Text(state.profileText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                OutlinedTextField(height, { height = it.filter { c -> c.isDigit() } },
                    label = { Text("Altezza cm (100–250)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(birthYear, { birthYear = it.filter { c -> c.isDigit() } },
                    label = { Text("Anno di nascita") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(sex, { sex = it.filter { c -> c.isLetter() }.take(1) },
                    label = { Text("Sesso per il BMR: M o F") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(waist, { waist = it.filter { c -> c.isDigit() } },
                    label = { Text("Vita cm (opzionale, 40–200)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                SaveActionButton("Salva profilo") { onSaveProfile(height, birthYear, sex, waist) }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(proteinGoal, { proteinGoal = it.filter { c -> c.isDigit() } },
                    label = { Text("Obiettivo proteine g (0–1.000)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(carbsGoal, { carbsGoal = it.filter { c -> c.isDigit() } },
                    label = { Text("Obiettivo carboidrati g (0–1.000)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(fatGoal, { fatGoal = it.filter { c -> c.isDigit() } },
                    label = { Text("Obiettivo grassi g (0–1.000)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                SaveActionButton("Salva obiettivi macro") { onSaveMacroGoals(proteinGoal, carbsGoal, fatGoal) }
                val msg = state.savedMessage
                if (msg != null) {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            // Lotto 657: scheda chiave Gemini — davanti perche' e'
            // un'impostazione d'uso (la chat foto la usa da sola a
            // ogni foto che il codice a barre non risolve).
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                var geminiKeyDraft by remember { mutableStateOf("") }
                var geminiMsg by remember { mutableStateOf<String?>(null) }
                Text("Gemini per le foto degli alimenti", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(it.evoluzione.evo4.ui.foodchat.geminiKeyStatusText(geminiKeyPresent),
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Text("Quando la salvi, le foto che il codice a barre non risolve vengono inviate a Google Gemini per leggere prodotto e valori per 100 g. La chiave resta solo su questo telefono.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(geminiKeyDraft, { geminiKeyDraft = it.trim() },
                    label = { Text("Chiave Gemini (Google AI Studio, gratuita)") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    SaveActionButton("Salva chiave", fillWidth = false) {
                        geminiMsg = if (onSaveGeminiKey(geminiKeyDraft)) {
                            geminiKeyDraft = ""
                            "Chiave salvata su questo telefono."
                        } else "Chiave non valida: controlla di averla copiata tutta, senza spazi."
                    }
                    if (geminiKeyPresent) {
                        Text("Rimuovi chiave", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim,
                            modifier = Modifier.clickable {
                                onClearGeminiKey()
                                geminiMsg = "Chiave rimossa: la chat foto torna a codice a barre e lettura sul telefono."
                            })
                    }
                }
                geminiMsg?.let { msg ->
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("FC massima di riferimento", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.fcMaxText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = fcMeasured, onValueChange = { fcMeasured = it },
                            label = { Text("FCmax misurata (120-230)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.weight(1f)) {
                        OutlinedTextField(value = fcAge, onValueChange = { fcAge = it },
                            label = { Text("Eta' per stima Tanaka (10-100)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    }
                }
                Spacer(Modifier.height(AppDensity.CARD_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    SaveActionButton("Salva misurata", fillWidth = false) { onSetMeasuredMaxHr(fcMeasured.trim().toIntOrNull() ?: -1) }
                    SaveActionButton("Usa stima da eta'", fillWidth = false) { onSetEstimatedMaxHr(fcAge.trim().toIntOrNull() ?: -1) }
                    Text("Rimuovi", style = MaterialTheme.typography.labelLarge, color = EvoTokens.SilverDim,
                        modifier = Modifier.clickable { onClearMaxHr() })
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("La stima da eta' e' dichiarata come stima ovunque compaia: non e' una misura. Senza riferimento dichiarato nessuna zona viene calcolata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            if (groupsState != null) {
                // Lotto 627: i gruppi checklist vivono in AREA TECNICA,
                // chiusa di default — davanti restano solo Obiettivi e
                // Profilo, le impostazioni d'uso quotidiano.
                var techOpen by remember { mutableStateOf(false) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .clickable { techOpen = !techOpen }
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Row {
                        Text(SETTINGS_GROUPS_TECH_LABEL, style = MaterialTheme.typography.titleMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text(if (techOpen) "Chiudi ›" else "Apri ›", style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Primary)
                    }
                }
                if (techOpen) {
                    SettingsGroupsSection(groupsState, onSetGroupsQuery, onClearGroupsQuery, onSetEntryState, onRemoveEntryState)
                }
            }
        }
    }
}

/**
 * Sezione «Gruppi Impostazioni» (checklist P1-35): gli otto gruppi
 * con ricerca e stato per voce, dai soli stati DICHIARATI qui e
 * salvati in locale. Questa vista dichiara gli stati e NON applica
 * le impostazioni reali delle singole voci: le loro schermate
 * restano quelle esistenti.
 */
@Composable
private fun SettingsGroupsSection(
    state: SettingsGroupsUiState,
    onSetQuery: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSetEntryState: (String, SettingsEntryState) -> Unit,
    onRemoveEntryState: (String) -> Unit,
) {
    // Lotto 554: stessa regola bozza locale anche per la ricerca gruppi.
    var query by remember { mutableStateOf(state.query) }
    var showOther by remember { mutableStateOf(false) }
    val layout = remember { buildSettingsLayout() }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text("Impostazioni quotidiane", style = MaterialTheme.typography.titleMedium,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(layout.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(
            "Stati solo dichiarati qui, salvati in locale. Le voci senza stato restano non dichiarate.",
            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        state.savedMessage?.let { msg ->
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
        }
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        OutlinedTextField(query, { query = it },
            label = { Text("Ricerca in gruppi e voci (vuota = tutto)") },
            singleLine = true, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
            Text("Cerca", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onSetQuery(query) })
            Text("Mostra tutto", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onClearQuery() })
        }
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(state.search.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
    }
    dailyGroupResults(layout, state.search.groups).forEach { gr ->
        SettingsGroupCard(gr, onSetEntryState, onRemoveEntryState)
    }
    Text(
        if (showOther) "Nascondi ${layout.otherHeaderText}" else layout.otherHeaderText,
        style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clickable { showOther = !showOther })
    if (showOther) {
        otherGroupResults(layout, state.search.groups).forEach { gr ->
            SettingsGroupCard(gr, onSetEntryState, onRemoveEntryState)
        }
    }
}

@Composable
private fun SettingsGroupCard(
    gr: SettingsGroupResult,
    onSetEntryState: (String, SettingsEntryState) -> Unit,
    onRemoveEntryState: (String) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Text("${gr.group.title} (${gr.group.checklistId})", style = MaterialTheme.typography.titleMedium,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
        Text(gr.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        gr.entries.forEach { r ->
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(r.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                SettingsEntryState.entries.forEach { st ->
                    Text(st.label, style = MaterialTheme.typography.labelLarge,
                        color = if (r.state == st) EvoTokens.Gold else EvoTokens.Primary,
                        modifier = Modifier.clickable { onSetEntryState("${gr.group.id}/${r.entry.id}", st) })
                }
                if (r.state != null) {
                    Text("Rimuovi stato", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onRemoveEntryState("${gr.group.id}/${r.entry.id}") })
                }
            }
        }
    }
}
