package it.evoluzione.evo4.ui.aggiornamenti

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Sezione «Aggiornamenti» (SPEC-HOME §2.8 + checklist P1-23):
 * versione/build installata reale, OTA differibile, note e
 * istruzioni di rollback. ONESTA': il canale OTA reale NON e'
 * collegato — aggiornamento disponibile, note, versione
 * precedente e istante di riferimento qui sono DICHIARATI in
 * questa schermata e salvati in locale su questo dispositivo:
 * nessun controllo, download o installazione avviene qui e non
 * viene mai presunto un «sei aggiornato».
 */
@Composable
fun AggiornamentiScreen(
    state: OtaUiState,
    onBack: () -> Unit = {},
    onSetReference: (String) -> Unit = {},
    onSetAvailable: (String, String, String, String) -> Unit = { _, _, _, _ -> },
    onClearAvailable: () -> Unit = {},
    onSetPrevious: (String, String) -> Unit = { _, _ -> },
    onDefer: (Long) -> Unit = {},
    onClearDeferral: () -> Unit = {},
) {
    var referenceText by remember { mutableStateOf(state.referenceAt ?: "") }
    var availName by remember { mutableStateOf(state.declaredAvailable?.version?.versionName ?: "") }
    var availCode by remember { mutableStateOf(state.declaredAvailable?.version?.versionCode?.toString() ?: "") }
    var availPublished by remember { mutableStateOf(state.declaredAvailable?.publishedAt ?: "") }
    var availNotes by remember { mutableStateOf(state.declaredAvailable?.notes?.joinToString("\n") ?: "") }
    var prevName by remember { mutableStateOf(state.declaredPrevious?.versionName ?: "") }
    var prevCode by remember { mutableStateOf(state.declaredPrevious?.versionCode?.toString() ?: "") }
    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                modifier = Modifier.clickable { onBack() })
            Text("Aggiornamenti", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text(state.base.versionLabel, style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(state.statusText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Gold)
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text(
                    "Versione disponibile, note, versione precedente e istante di riferimento qui sono DICHIARATI " +
                        "in questa schermata e salvati in locale su questo dispositivo. Il canale OTA reale non e' " +
                        "ancora collegato: nessun controllo, download o installazione avviene da questa schermata.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.savedMessage?.let { msg ->
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(msg, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Gold)
                }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Istante di riferimento dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Serve a giudicare se un rinvio e' attivo o scaduto e come istante di partenza dei nuovi rinvii. Non viene mai sostituito con un adesso presunto.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = referenceText, onValueChange = { referenceText = it },
                    label = { Text("Riferimento (AAAA-MM-GGTHH:MM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetReference(referenceText) }) { Text("Imposta riferimento dichiarato") }
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Aggiornamento dichiarato", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val avail = state.ota.available
                if (avail != null) {
                    Text("Disponibile (dichiarato): ${avail.version.versionName} (build ${avail.version.versionCode})",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    avail.publishedAt?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text("Pubblicata il $it (dichiarato)", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    Text("Note di rilascio", style = MaterialTheme.typography.titleSmall,
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Text(state.ota.notesText, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else if (state.ota.availableRejected) {
                    Text("La versione dichiarata disponibile non e' un aggiornamento (codice non superiore all'installato): mai proposta come aggiornamento.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    Text("Nessuna versione disponibile dichiarata: non significa «sei aggiornato» — il canale OTA non e' collegato e nessun controllo e' avvenuto.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(value = availName, onValueChange = { availName = it },
                    label = { Text("Nome versione disponibile (dichiarata)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availCode, onValueChange = { availCode = it },
                    label = { Text("Codice build disponibile (dichiarato)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availPublished, onValueChange = { availPublished = it },
                    label = { Text("Pubblicata il (AAAA-MM-GGTHH:MM, facoltativo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = availNotes, onValueChange = { availNotes = it },
                    label = { Text("Note di rilascio (una per riga, solo dichiarate)") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    Button(onClick = { onSetAvailable(availName, availCode, availNotes, availPublished) }) { Text("Dichiara disponibile") }
                    Button(onClick = { onClearAvailable() }) { Text("Rimuovi dichiarazione") }
                }
                Text("Un aggiornamento viene proposto solo se il codice build dichiarato e' strettamente maggiore dell'installato; le note mostrate sono solo le righe dichiarate, mai inventate.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Rinvio del promemoria (OTA differibile)", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                val def = state.ota.deferral
                if (def == null) {
                    Text("Nessun rinvio dichiarato", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                } else {
                    val attivo = when (state.ota.deferralActive) {
                        true -> "attivo rispetto al riferimento dichiarato"
                        false -> "scaduto rispetto al riferimento dichiarato: promemoria di nuovo visibile"
                        null -> "stato non calcolabile: riferimento dichiarato non valido, mai presunto"
                    }
                    Text("Promemoria rinviato fino al ${def.deferredUntil} (${def.deferCount} rinvi dichiarati) — $attivo",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    OTA_DEFER_DAYS.forEach { days ->
                        Button(onClick = { onDefer(days) }) { Text("Rinvia $days g") }
                    }
                    Button(onClick = { onClearDeferral() }) { Text("Annulla rinvio") }
                }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Durate dichiarate ammesse: solo 1, 3 o 7 giorni, a partire dall'istante di riferimento dichiarato. Il rinvio sposta solo il promemoria dichiarato: nessun download o installazione viene mai avviato.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Rollback alla versione precedente", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                if (state.ota.rollbackAvailable) {
                    state.ota.rollbackSteps.forEach { step ->
                        Text(step, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                    }
                } else {
                    Text("Rollback non disponibile: nessuna versione precedente valida dichiarata (nome non vuoto e codice strettamente minore dell'installato), mai una versione precedente inventata.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Spacer(Modifier.height(AppDensity.CARD_SPACING_DP.dp))
                OutlinedTextField(value = prevName, onValueChange = { prevName = it },
                    label = { Text("Nome versione precedente (dichiarata)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(value = prevCode, onValueChange = { prevCode = it },
                    label = { Text("Codice build precedente (dichiarato)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Button(onClick = { onSetPrevious(prevName, prevCode) }) { Text("Dichiara versione precedente") }
                Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                Text("Android non installa una build inferiore sopra la corrente: le istruzioni dichiarano la disinstallazione e la perdita dei soli dati locali non sincronizzati; dati e storico su backend si recuperano con nuovo accesso e sync.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Come funziona", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text(state.base.noteText + " Quando il canale OTA reale sara' collegato, la versione disponibile e le sue note arriveranno da quel canale e saranno dichiarate come tali solo dopo verifica reale.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            }
        }
    }
}
