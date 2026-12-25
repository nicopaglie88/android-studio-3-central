package it.evoluzione.evo4.ui.seduta

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Dettaglio seduta in corso: esercizi con le serie; tocco su una serie =
 * completata/non completata (persistito subito dal ViewModel in Room);
 * pulsante di chiusura attivo solo con almeno una serie completata.
 * Solo rendering: testi/stati da SedutaLogic (verificata su host), token SPEC.
 * Densita' (passo 217): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194), di Altro (198), Account (202), Dettaglio (205),
 * Sicurezza (208), Storici (211) e Allegati (214).
 */
@Composable
fun SedutaScreen(
    state: SedutaState,
    onBack: () -> Unit = {},
    onToggleSet: (exercisePosition: Int, setPosition: Int) -> Unit = { _, _ -> },
    /** Inserimento rapido peso (lotto 495): passi da 2,5 kg sulla serie. */
    onQuickWeight: (exercisePosition: Int, setPosition: Int, steps: Int) -> Unit = { _, _, _ -> },
    /** Peso diretto numerico (lotto 540): kg gia' interpretati da parseDirectWeight. */
    onSetWeight: (exercisePosition: Int, setPosition: Int, weightKg: Double) -> Unit = { _, _, _ -> },
    /** Eliminazione seduta (lotto 539), dopo conferma in due tocchi. */
    onDeleteSession: () -> Unit = {},
    onClose: () -> Unit = {},
    /** Testo battito live BLE (passo 238): null = riga non mostrata. */
    hrLiveText: String? = null,
) {
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text(state.header, style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.SurfaceAlt).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.progressText, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp), color = EvoTokens.Silver)
                state.volumeText?.let {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                }
                hrLiveText?.let {
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Primary)
                }
            }
            state.exercises.forEach { block ->
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(block.name, style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text(block.progressText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    }
                    block.restText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                    block.previousText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.Primary)
                    }
                    block.sets.forEach { row ->
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Row(
                            Modifier.fillMaxWidth().clickable(enabled = !state.isClosed) {
                                onToggleSet(row.exercisePosition, row.setPosition)
                            },
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(if (row.completed) "✓ ${row.label}" else "○ ${row.label}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                color = if (row.completed) EvoTokens.Primary else EvoTokens.Silver,
                                fontWeight = if (row.completed) FontWeight.Bold else FontWeight.Normal)
                            Text(row.detailText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
                        }
                        if (!state.isClosed) {
                            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                                Text("−2,5 kg", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                    color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onQuickWeight(row.exercisePosition, row.setPosition, -1) })
                                Text("+2,5 kg", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { onQuickWeight(row.exercisePosition, row.setPosition, +1) })
                            }
                            // Lotto 540: inserimento peso DIRETTO numerico —
                            // campo kg per serie, applicato solo se
                            // parseDirectWeight lo interpreta (mai valori
                            // inventati: testo non valido = nessun cambio).
                            var weightText by androidx.compose.runtime.remember(row.exercisePosition, row.setPosition) {
                                androidx.compose.runtime.mutableStateOf("")
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    weightText,
                                    { weightText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                                    label = { Text("Kg") }, singleLine = true,
                                    modifier = Modifier.width(110.dp),
                                )
                                Text("Applica kg", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable {
                                        parseDirectWeight(weightText)?.let { kg ->
                                            onSetWeight(row.exercisePosition, row.setPosition, kg)
                                            weightText = ""
                                        }
                                    })
                            }
                        }
                    }
                    block.volumeText?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                }
            }
            if (state.exercises.isEmpty()) {
                Text("Seduta senza esercizi", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
            // Lotto 597 (S2): a 0 serie il pulsante principale diventa
            // «Annulla seduta» — primo tocco chiede conferma nel
            // pulsante stesso, secondo tocco elimina (stessa via
            // dell'eliminazione seduta qui sotto).
            var confirmCancel by androidx.compose.runtime.remember(state.session.id) {
                androidx.compose.runtime.mutableStateOf(false)
            }
            val closeEnabled = state.closeAction != SedutaCloseAction.NONE
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                    .background(if (state.canClose) EvoTokens.Primary else EvoTokens.Surface)
                    .clickable(enabled = closeEnabled) {
                        when (state.closeAction) {
                            SedutaCloseAction.CLOSE -> onClose()
                            SedutaCloseAction.CANCEL ->
                                if (confirmCancel) onDeleteSession() else confirmCancel = true
                            SedutaCloseAction.NONE -> Unit
                        }
                    }.padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(if (confirmCancel && state.closeAction == SedutaCloseAction.CANCEL)
                        "Confermi annullamento? Tocca ancora per eliminare" else state.closeLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                    color = if (state.canClose) EvoTokens.Bg else EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.closeHint, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                    color = if (state.canClose) EvoTokens.Bg else EvoTokens.SilverDim)
            }
            // Lotto 539: eliminazione seduta con conferma in due tocchi
            // (stesso schema dell'eliminazione scheda del lotto 533).
            var confirmDeleteSession by androidx.compose.runtime.remember(state.session.id) {
                androidx.compose.runtime.mutableStateOf(false)
            }
            if (!confirmDeleteSession) {
                Text("Elimina seduta", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { confirmDeleteSession = true })
            } else {
                Text("Confermi eliminazione di questa seduta? Tocca per eliminare, oppure torna indietro per annullare",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Text("Elimina definitivamente", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { confirmDeleteSession = false; onDeleteSession() })
            }
        }
    }
}
