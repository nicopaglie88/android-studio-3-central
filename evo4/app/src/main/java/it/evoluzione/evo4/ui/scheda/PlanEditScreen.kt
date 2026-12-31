package it.evoluzione.evo4.ui.scheda

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Editor schede: crea una scheda (nome), seleziona una scheda esistente,
 * aggiunge giornate ed esercizi target, rimuove giornate/esercizi, rende
 * attiva la scheda selezionata. Solo rendering + campi locali: validazioni
 * e rinumerazioni sono in PlanEditLogic (verificata su host), la persistenza
 * in PlanEditViewModel -> Room. Token SPEC-HOME, raggi 20dp.
 */
@Composable
fun PlanEditScreen(
    state: PlanEditState,
    onBack: () -> Unit = {},
    onCreate: (String) -> Unit = {},
    onSelect: (String) -> Unit = {},
    onAddDay: (String) -> Unit = {},
    onRemoveDay: (Int) -> Unit = {},
    onAddExercise: (dayPosition: Int, name: String, sets: Int, reps: String?, weightKg: Double?, restSeconds: Int?) -> Unit =
        { _, _, _, _, _, _ -> },
    onRemoveExercise: (dayPosition: Int, exercisePosition: Int) -> Unit = { _, _ -> },
    /** Lotto 994 (scheda n. 39): interruttore singolo/doppio per esercizio. */
    onSetExercisePerSide: (dayPosition: Int, exercisePosition: Int, on: Boolean) -> Unit = { _, _, _ -> },
    onSetActive: () -> Unit = {},
    /** Lotto 973 (scheda n. 31): tap sulla card di una scheda non attiva = attivala. */
    onActivatePlan: (String) -> Unit = {},
    /** Import da PDF (lotto 495): byte del file scelto + nome suggerito. */
    onImportPdf: (ByteArray, String) -> Unit = { _, _ -> },
    /** Eliminazione scheda selezionata (lotto 533). */
    onDeletePlan: () -> Unit = {},
    /** Eliminazione scheda direttamente dalla lista (lotto 540). */
    onDeletePlanById: (String) -> Unit = {},
    /** Rinomina scheda dalla lista (lotto 913, E95). */
    onRenamePlan: (String, String) -> Unit = { _, _ -> },
) {
    val importContext = androidx.compose.ui.platform.LocalContext.current
    val pdfLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val bytes = try {
                importContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } catch (e: Exception) { null }
            // Nome reale del file scelto (lotto 531): DISPLAY_NAME dal
            // provider; se la query fallisce, importedPlanName ripiega
            // su «Scheda importata» — mai un nome inventato.
            val displayName = try {
                importContext.contentResolver.query(
                    uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null, null, null,
                )?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            } catch (e: Exception) { null }
            if (bytes != null) onImportPdf(bytes, importedPlanName(displayName))
        }
    }
    var newPlanName by remember { mutableStateOf("") }
    var newDayLabel by remember { mutableStateOf("") }
    var exName by remember { mutableStateOf("") }
    var exSets by remember { mutableStateOf("") }
    var exReps by remember { mutableStateOf("") }
    var exWeight by remember { mutableStateOf("") }
    var exRest by remember { mutableStateOf("") }
    var exDay by remember { mutableStateOf(0) }

    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Text("‹ Indietro", style = MaterialTheme.typography.labelLarge, color = EvoTokens.Primary,
                fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
            Text("Schede", style = MaterialTheme.typography.headlineSmall,
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)

            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
            ) {
                Text("Nuova scheda", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                OutlinedTextField(newPlanName, { newPlanName = it }, label = { Text("Nome scheda") },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Crea scheda", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { if (newPlanName.isNotBlank()) { onCreate(newPlanName); newPlanName = "" } })
                Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                Text("Importa scheda da PDF", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { pdfLauncher.launch(arrayOf("application/pdf")) })
                Text(" Legge esercizi, serie, ripetizioni e pause dal PDF e crea la scheda.",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                state.importReport?.let {
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                }
            }

            var confirmDeleteId by remember { mutableStateOf<String?>(null) }
            var renamingId by remember { mutableStateOf<String?>(null) }
            var renameText by remember { mutableStateOf("") }
            state.plans.forEach { plan ->
                val isSelected = plan.id == state.selected?.id
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(if (isSelected) EvoTokens.SurfaceAlt else EvoTokens.Surface)
                        // Lotto 973 (scheda n. 31): il tap sulla card
                        // SELEZIONA e, se la scheda non e' l'attiva,
                        // la ATTIVA (unica attiva: activateOnly) —
                        // decisione pura in planTapShouldActivate.
                        .clickable {
                            onSelect(plan.id)
                            if (planTapShouldActivate(plan)) onActivatePlan(plan.id)
                        }.padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text(plan.name + if (plan.isActive) " · attiva" else "",
                        style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    Text(planSummary(plan), style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    // Lotto 913 (E95, scheda n. 17): RINOMINA e MODIFICA
                    // esplicite su ogni scheda in lista (prima la rinomina
                    // esisteva solo nella logica/ViewModel, irraggiungibile).
                    if (renamingId == plan.id) {
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        OutlinedTextField(renameText, { renameText = it }, label = { Text("Nuovo nome") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                            Text("Salva nome", style = MaterialTheme.typography.bodySmall,
                                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    if (renameText.isNotBlank()) onRenamePlan(plan.id, renameText)
                                    renamingId = null
                                })
                            Text("Annulla", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                                modifier = Modifier.clickable { renamingId = null })
                        }
                    } else {
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                            Text("Rinomina", style = MaterialTheme.typography.bodySmall,
                                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { renamingId = plan.id; renameText = plan.name })
                            Text("Modifica", style = MaterialTheme.typography.bodySmall,
                                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onSelect(plan.id) })
                        }
                    }
                    // Lotto 540: elimina scheda anche da qui, in lista,
                    // con conferma in due tocchi (prima era solo nella
                    // sezione della scheda selezionata, poco visibile).
                    if (confirmDeleteId != plan.id) {
                        Text("Elimina scheda", style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { confirmDeleteId = plan.id })
                    } else {
                        Text("Confermi eliminazione di «${plan.name}»?", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                        Text("Elimina definitivamente", style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { confirmDeleteId = null; onDeletePlanById(plan.id) })
                    }
                }
            }

            val selected = state.selected
            if (selected == null) {
                Text("Nessuna scheda su questo telefono: creane una qui sopra.",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
            } else {
                // G2 (lotto 609): «Elimina scheda» esiste UNA sola volta,
                // nella card della scheda in lista qui sopra (lotto 540,
                // con conferma in due tocchi) — il duplicato sotto la
                // lista e' rimosso; onDeletePlan resta cablato in
                // MainActivity per compatibilita' ma non e' piu' reso.
                // Lotto 913 (E95): intestazione esplicita della sezione di
                // modifica — giornate ed esercizi qui sotto sono quelli di
                // QUESTA scheda (scelta con «Modifica» in lista o col tocco).
                // Lotto 983 (E122, scheda n. 38): SWIPE orizzontale sulla
                // sezione di dettaglio (intestazione + giornate) per
                // passare alla scheda adiacente senza tornare all'elenco.
                // Semantica nel manifesto 983: sinistra = successiva,
                // destra = precedente, STOP ai bordi, sola SELEZIONE
                // (mai attivazione), soglia 48 dp. Il rilevatore sta
                // solo qui: niente campi di testo ne' tap prolungati in
                // questa sezione (eliminazioni a due tap), lo scroll
                // verticale resta alla colonna esterna.
                val swipeThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
                Column(
                    Modifier.fillMaxWidth().pointerInput(selected.id, state.plans.map { it.id }) {
                        var totalDx = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { totalDx = 0f },
                            onDragEnd = {
                                val goNext = swipeGoNextForDrag(totalDx, swipeThresholdPx)
                                if (goNext != null) {
                                    val target = swipePlanTargetId(state.plans, selected.id, goNext)
                                    if (target != null) onSelect(target)
                                }
                                totalDx = 0f
                            },
                            onDragCancel = { totalDx = 0f },
                            onHorizontalDrag = { _, dragAmount -> totalDx += dragAmount },
                        )
                    },
                    verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
                ) {
                Text("Modifica «${selected.name}»", style = MaterialTheme.typography.titleMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                if (state.plans.size > 1) {
                    Text("Scorri a sinistra o destra per passare a un'altra scheda",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                }
                if (!selected.isActive) {
                    Text("Rendi attiva «${selected.name}»", style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onSetActive() })
                }
                selected.days.forEach { day ->
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    ) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(day.label, style = MaterialTheme.typography.titleMedium,
                                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                            // Lotto 539: eliminazione giornata ESPLICITA e
                            // con conferma in due tocchi (prima era un
                            // «rimuovi» piccolo, non visibile al collaudo).
                            var confirmDeleteDay by remember(day.position) { mutableStateOf(false) }
                            if (!confirmDeleteDay) {
                                Text("Elimina giornata", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { confirmDeleteDay = true })
                            } else {
                                Text("Confermi? Elimina", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Primary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { confirmDeleteDay = false; onRemoveDay(day.position) })
                            }
                        }
                        Text(daySummary(day), style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                        day.exercises.forEach { ex ->
                            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                                // Lotto 536: riga completa con PAUSA e peso
                                // target (exerciseRowText, logica pura).
                                // G1 (lotto 609): il testo esercizio ha il
                                // peso 1f — «rimuovi» resta intero su una
                                // riga, mai tagliato al bordo ne' a capo
                                // lettera per lettera.
                                Text(exerciseRowText(ex),
                                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver,
                                    modifier = Modifier.weight(1f))
                                Text("rimuovi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                                    maxLines = 1, softWrap = false,
                                    modifier = Modifier.clickable { onRemoveExercise(day.position, ex.position) })
                            }
                            // Lotto 994 (scheda n. 39): interruttore
                            // singolo/doppio per esercizio (riga estratta
                            // in PerSideSwitchRow, lotto 998 — soglie detekt).
                            PerSideSwitchRow(ex, day.position, onSetExercisePerSide)
                            // Lotto 536: storico per esercizio dalle
                            // sedute completate (vuoto = nulla mostrato).
                            historyFor(ex.exerciseName, state.sessions).forEach { entry ->
                                Text("Storico: ${historyLine(entry)}",
                                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                            }
                        }
                    }
                }
                } // fine sezione dettaglio con swipe (lotto 983)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    Text("Aggiungi giornata a «${selected.name}»", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    OutlinedTextField(newDayLabel, { newDayLabel = it }, label = { Text("Etichetta (es. Giorno A)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                    Text("Aggiungi giornata", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { if (newDayLabel.isNotBlank()) { onAddDay(newDayLabel); newDayLabel = "" } })
                }
                if (selected.days.isNotEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
                    ) {
                        Text("Aggiungi esercizio", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Silver)
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        OutlinedTextField(exName, { exName = it }, label = { Text("Esercizio") },
                            singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                            OutlinedTextField(exSets, { exSets = it.filter { c -> c.isDigit() } },
                                label = { Text("Serie") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(exReps, { exReps = it }, label = { Text("Reps") },
                                singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(exWeight, { exWeight = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                                label = { Text("Kg") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(exRest, { exRest = it.filter { c -> c.isDigit() } },
                                label = { Text("Pausa (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Text("Giornata: ${selected.days.getOrNull(exDay)?.label ?: "—"} (tocca per cambiare)",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                            modifier = Modifier.clickable { exDay = (exDay + 1) % selected.days.size })
                        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
                        Text("Aggiungi esercizio", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                            fontWeight = FontWeight.Bold, modifier = Modifier.clickable {
                                val sets = exSets.toIntOrNull()
                                val dayPos = selected.days.getOrNull(exDay)?.position
                                if (exName.isNotBlank() && sets != null && dayPos != null) {
                                    onAddExercise(dayPos, exName, sets, exReps.ifBlank { null },
                                        exWeight.replace(',', '.').toDoubleOrNull(),
                                        exRest.toIntOrNull()?.takeIf { it > 0 })
                                    exName = ""; exSets = ""; exReps = ""; exWeight = ""; exRest = ""
                                }
                            })
                    }
                }
            }
        }
    }
}

/**
 * Lotto 994 (scheda n. 39) — riga dell'interruttore singolo/doppio per
 * esercizio, estratta da PlanEditScreen nel lotto 998 (soglie detekt
 * LongMethod/CyclomaticComplexMethod sulla funzione-schermata):
 * comportamento invariato — ON = peso per lato, volume x2 (manubri,
 * per gamba, cavo singolo); OFF = peso unico x1; descrizione breve su
 * una riga; l'impostazione si salva nella scheda via la stessa callback
 * e resta per le sedute future.
 */
@Composable
private fun PerSideSwitchRow(
    ex: PlanExerciseRecord, dayPosition: Int,
    onSetExercisePerSide: (dayPosition: Int, exercisePosition: Int, on: Boolean) -> Unit,
) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Switch(checked = ex.singleDumbbell,
            onCheckedChange = { onSetExercisePerSide(dayPosition, ex.position, it) })
        Spacer(Modifier.width(AppDensity.INNER_GAP_DP.dp))
        Text(perSideLabel(ex),
            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
    }
}
