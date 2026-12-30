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
            // Lotto 955 (C2, scheda n. 26): «Tutti gli allenamenti»
            // per data — Pesi + Cardio/Camminata del giorno insieme,
            // frecce tra le date CON allenamenti.
            if (state.workoutDays.isNotEmpty()) {
                TuttiAllenamentiSection(state, onOpenSession)
            }
            // Lotto 835 (E77): Storici DIVISI PER DATA — gruppi per
            // giorno (intestazione = data, righe con etichetta breve);
            // a storico vuoto restano i testi vuoti delle sezioni.
            if (state.dateGroups.isNotEmpty()) {
                state.dateGroups.forEach { group ->
                    StoriciDateGroupSection(group, onOpenSession) { pendingDelete = it }
                }
            } else {
                state.sections.forEach { section ->
                    Text(section.emptyText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
                }
            }
        }
    }
}

/**
 * Lotto 955 (C2, scheda n. 26): sezione «Tutti gli allenamenti» —
 * UN giorno per volta (apre sul piu' recente con allenamenti), frecce
 * ‹ › verso le date precedente/successiva CON allenamenti (disabilitate
 * agli estremi, mai date vuote). Tap riga Pesi = dettaglio esistente;
 * tap riga Cardio/Camminata = analisi esistente via stato
 * (onOpenActivity). Composable privato dedicato (schema lotto 824).
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun TuttiAllenamentiSection(state: StoriciUiState, onOpenSession: (String) -> Unit) {
    val days = state.workoutDays
    var selectedIso by remember { mutableStateOf<String?>(null) }
    // Lotto 976 (scheda n. 30, E113): conferma di cancellazione di una
    // seduta ATTIVITA' registrata (pressione lunga sulle righe merged,
    // stesso schema del lotto 811 per le sedute Pesi; dialogo nel
    // composable dedicato DeleteMergedDialog, la sezione non cresce).
    var pendingDeleteMerged by remember { mutableStateOf<it.evoluzione.evo4.ui.sessioni.MergedSession?>(null) }
    pendingDeleteMerged?.let { merged ->
        DeleteMergedDialog(
            onConfirm = { pendingDeleteMerged = null; state.onDeleteActivity?.invoke(merged) },
            onDismiss = { pendingDeleteMerged = null })
    }
    val current = workoutDayFor(days, selectedIso ?: "") ?: days.first()
    val older = olderWorkoutDate(days, current.dateIso)
    val newer = newerWorkoutDate(days, current.dateIso)
    Text("TUTTI GLI ALLENAMENTI", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.SilverDim)
    Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("‹", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            color = if (older != null) EvoTokens.Primary else EvoTokens.SilverDim,
            modifier = Modifier.then(if (older != null) Modifier.clickable { selectedIso = older } else Modifier)
                .padding(horizontal = 12.dp, vertical = 6.dp))
        Text(current.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.weight(1f))
        Text("›", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold,
            color = if (newer != null) EvoTokens.Primary else EvoTokens.SilverDim,
            modifier = Modifier.then(if (newer != null) Modifier.clickable { selectedIso = newer } else Modifier)
                .padding(horizontal = 12.dp, vertical = 6.dp))
    }
    current.rows.forEach { row ->
        val sessionId = row.sessionId
        val merged = row.merged
        val mergedInteraction = remember(row.startSec, row.title) {
            androidx.compose.foundation.interaction.MutableInteractionSource() }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                .then(when {
                    sessionId != null -> Modifier.clickable { onOpenSession(sessionId) }
                    // Lotto 976 (scheda n. 30): tap = analisi (invariato);
                    // pressione lunga con feedback = chiedi cancellazione.
                    merged != null -> Modifier.combinedClickable(
                        interactionSource = mergedInteraction,
                        indication = androidx.compose.foundation.LocalIndication.current,
                        onClick = { state.onOpenActivity?.invoke(merged) },
                        onLongClick = { pendingDeleteMerged = merged })
                    else -> Modifier
                })
                .padding(AppDensity.CARD_PADDING_DP.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(row.title, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                Text(row.kindLabel, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(row.detailText, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
        }
    }
}

/**
 * Lotto 835 (E77): resa di un gruppo per data — intestazione con la
 * data e righe con l'etichetta breve (groupLabel: la data non si
 * ripete su ogni riga). Le righe passano dalla stessa StoriciRowCard:
 * tap=dettaglio e pressione lunga=cancellazione invariati. Composable
 * privato dedicato (classe detekt 824): StoriciScreen non cresce.
 */
@Composable
private fun StoriciDateGroupSection(group: StoriciDateGroup, onOpenSession: (String) -> Unit,
    onRequestDelete: (StoriciRow) -> Unit) {
    Text(group.title.uppercase(), style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.SilverDim)
    group.rows.forEach { row ->
        StoriciRowCard(row.copy(label = row.groupLabel ?: row.label), onOpenSession, onRequestDelete)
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

/**
 * Lotto 976 (scheda n. 30, E113): dialogo di conferma della
 * cancellazione di una seduta attività registrata — composable
 * privato dedicato (schema lotto 824), testi come il dialogo sedute
 * Pesi del lotto 811.
 */
@Composable
private fun DeleteMergedDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cancellare questa seduta?") },
        text = { Text("La cancellazione è definitiva.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Cancella") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } })
}
