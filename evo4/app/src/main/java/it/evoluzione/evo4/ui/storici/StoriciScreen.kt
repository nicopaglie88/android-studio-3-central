package it.evoluzione.evo4.ui.storici

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/**
 * Sezione «Storici» (SPEC-HOME §2.8): misure, pasti e allenamenti completati
 * dai dati locali. Solo rendering: testi e righe da StoriciLogic (host-verificata).
 * Densita' (passo 211): spaziature e testi da AppDensity, stessa griglia
 * della Home (passo 194), di Altro (198), Account (202), Dettaglio (205)
 * e Sicurezza (208).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun StoriciScreen(state: StoriciUiState, onBack: () -> Unit = {},
    // Lotto 811 (E72, specifica di Nicola 2026-12-28 06:25):
    // cancellazione seduta con TAP PROLUNGATO + conferma.
    onDeleteSession: (String) -> Unit = {},
    // Lotto 823 (E75, specifica di Nicola 2026-12-28 08:03):
    // TAP sulla seduta = DETTAGLIO con riepilogo e analisi.
    onOpenSession: (String) -> Unit = {}) {
    var pendingDelete by remember { mutableStateOf<StoriciRow?>(null) }
    pendingDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Cancellare questa seduta?") },
            text = { Text("${row.label} · ${row.value}. La cancellazione è definitiva.") },
            confirmButton = {
                TextButton(onClick = {
                    row.id?.let { onDeleteSession(it) }
                    pendingDelete = null
                }) { Text("Cancella") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Annulla") }
            })
    }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Storici", style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Text(state.headerText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
            state.sections.forEach { section ->
                Text(section.title.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.SilverDim)
                if (section.rows.isEmpty()) {
                    Text(section.emptyText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
                } else {
                    section.rows.forEach { row ->
                        StoriciRowCard(row, onOpenSession) { pendingDelete = it }
                    }
                }
            }
        }
    }
}

/**
 * Lotto 824 (riparazione CI 1041, detekt LongMethod 62/60 su
 * StoriciScreen): la resa della singola riga vive qui, composable
 * privato dedicato — StoriciScreen torna sotto soglia senza voce di
 * baseline nuova. Comportamento invariato.
 * Lotto 823 (E75/T6-26): sulle righe seduta il TAP apre il dettaglio
 * e la pressione lunga chiede la cancellazione, con indication di
 * feedback durante la pressione (il gesto fragile senza feedback
 * era la fuga T6-26).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun StoriciRowCard(row: StoriciRow, onOpenSession: (String) -> Unit,
    onRequestDelete: (StoriciRow) -> Unit) {
    val rowInteraction = remember(row.id, row.label) { androidx.compose.foundation.interaction.MutableInteractionSource() }
    // Lotto 824: id in val locale — lo smart cast sulla proprieta'
    // non sopravvive dentro la lambda onClick (rischio compile che
    // la CI 1041, ferma a detekt, non ha mai raggiunto).
    val sessionId = row.id
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
            .then(
                if (row.deletable && sessionId != null)
                    Modifier.combinedClickable(
                        interactionSource = rowInteraction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = { onOpenSession(sessionId) },
                        onLongClick = { onRequestDelete(row) })
                else Modifier)
            .padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(row.label, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            Text(row.value, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        }
        row.note?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
        }
    }
}
