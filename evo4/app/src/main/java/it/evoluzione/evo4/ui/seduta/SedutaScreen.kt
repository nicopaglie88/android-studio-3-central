package it.evoluzione.evo4.ui.seduta

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens

/**
 * Seduta palestra (lotto 608, disegno approvato da Nicola il 2026-12-26,
 * mockup 15): testata compatta (giornata, progresso «n/N serie», riga
 * viva battito · tempo · pausa), esercizio CORRENTE in card evidenziata
 * con righe serie compatte su UNA riga (stepper kg ±2,5 e reps ±1,
 * tocco sul valore = inserimento diretto, grande ✓ tondo), esercizi
 * successivi in lista «A SEGUIRE» toccabile, fondo con Chiudi/Annulla
 * e margine sicuro sopra la barra.
 * G4: nome esercizio e contatore serie su righe separate, mai accostati.
 * G5: il fondo pagina (conferme incluse) ha il margine sicuro
 * dichiarato in GymSessionLogic, mai a ridosso della barra.
 */
/**
 * Lotto 905 (E83, disposizione 2026-12-29 11:36): marcatore manubrio
 * discreto (16×10 dp, disegnato: piastre + barra) accanto al nome degli
 * esercizi col flag «peso del singolo manubrio». Sta DENTRO la riga del
 * nome esistente: nessuna riga/colonna nuova, nessun ridimensionamento
 * (vincolo esplicito di Nicola: il layout della scheda non cambia).
 */
@Composable
private fun DumbbellMark() {
    Canvas(Modifier.size(16.dp, 10.dp)) {
        val c = EvoTokens.SilverDim
        val w = size.width; val h = size.height
        drawRect(c, Offset(w * 0.30f, h * 0.40f), Size(w * 0.40f, h * 0.20f))
        drawRect(c, Offset(w * 0.20f, h * 0.20f), Size(w * 0.10f, h * 0.60f))
        drawRect(c, Offset(w * 0.70f, h * 0.20f), Size(w * 0.10f, h * 0.60f))
        drawRect(c, Offset(w * 0.05f, h * 0.32f), Size(w * 0.10f, h * 0.36f))
        drawRect(c, Offset(w * 0.85f, h * 0.32f), Size(w * 0.10f, h * 0.36f))
    }
}

/**
 * Lotto 979 (scheda n. 35, E118, richiesta di Nicola 2026-12-30
 * 07:51): marcatore «una gamba» (16×10 dp, disegnato: coscia,
 * stinco e piede di UNA gamba) accanto al nome degli esercizi il
 * cui peso e' inteso PER GAMBA. Stesso stile/dimensioni di
 * DumbbellMark, stessi 2 punti, DENTRO la riga del nome esistente:
 * layout invariato. Mutuamente esclusivo col marcatore manubrio
 * per costruzione (il bulgaro non ha il flag manubri).
 */
@Composable
private fun LegMark() {
    Canvas(Modifier.size(16.dp, 10.dp)) {
        val c = EvoTokens.SilverDim
        val w = size.width; val h = size.height
        val sw = w * 0.14f
        // Coscia: dall'anca in alto al ginocchio al centro.
        drawLine(c, Offset(w * 0.32f, h * 0.06f), Offset(w * 0.56f, h * 0.50f), strokeWidth = sw)
        // Stinco: dal ginocchio giu' alla caviglia.
        drawLine(c, Offset(w * 0.56f, h * 0.50f), Offset(w * 0.52f, h * 0.88f), strokeWidth = sw)
        // Piede: dalla caviglia in avanti.
        drawLine(c, Offset(w * 0.52f, h * 0.90f), Offset(w * 0.80f, h * 0.90f), strokeWidth = sw)
    }
}

@Composable
fun SedutaScreen(
    state: SedutaState,
    onBack: () -> Unit = {},
    onToggleSet: (exercisePosition: Int, setPosition: Int) -> Unit = { _, _ -> },
    /** Lotto 822 (E75): CANCELLA l'esercizio dalla seduta in corso (conferma in due tocchi in card). */
    onRemoveExercise: (exercisePosition: Int) -> Unit = {},
    /** Inserimento rapido peso (lotto 495): passi da 2,5 kg sulla serie. */
    onQuickWeight: (exercisePosition: Int, setPosition: Int, steps: Int) -> Unit = { _, _, _ -> },
    /** Peso diretto numerico (lotto 540): kg gia' interpretati da parseDirectWeight. */
    onSetWeight: (exercisePosition: Int, setPosition: Int, weightKg: Double) -> Unit = { _, _, _ -> },
    /** Stepper reps (lotto 608): passi da 1 rep sulla serie. */
    onQuickReps: (exercisePosition: Int, setPosition: Int, steps: Int) -> Unit = { _, _, _ -> },
    /** Reps dirette numeriche (lotto 608). */
    onSetReps: (exercisePosition: Int, setPosition: Int, reps: Int) -> Unit = { _, _, _ -> },
    /** Eliminazione seduta, dopo conferma in due tocchi nel piede. */
    onDeleteSession: () -> Unit = {},
    onClose: () -> Unit = {},
    /** Testo battito live BLE: null = riga viva senza battito. */
    hrLiveText: String? = null,
    /** Scadenza pausa (epoch ms) dal ViewModel; null = pausa non attiva. */
    restEndsAtMs: Long? = null,
    onRestAdd30: () -> Unit = {},
    onRestSkip: () -> Unit = {},
    /**
     * Solo per i test visivi (Categoria A, lotto 645): istante iniziale
     * congelato dell'orologio di testata. Se valorizzato, il ticker da
     * 1 s non parte e il tempo seduta resta quello della fixture —
     * senza, l'oro Roborazzi della Seduta cambia a ogni run CI perche'
     * mostra il tempo reale trascorso dall'inizio seduta. In
     * produzione resta null: comportamento invariato.
     */
    initialNowMs: Long? = null,
) {
    // Orologio locale (1 s): tempo seduta e conto alla rovescia pausa.
    // Lotto 965 (E109/T6-43): il ticker gira SOLO a seduta non conclusa —
    // a seduta conclusa la vista e' sola lettura e il «⏱» mostra la
    // durata finale ferma (sessionElapsedSec), niente orologio vivo.
    var nowMs by remember { mutableStateOf(initialNowMs ?: System.currentTimeMillis()) }
    androidx.compose.runtime.LaunchedEffect(state.session.id, state.isClosed) {
        if (initialNowMs == null && !state.isClosed) {
            while (true) {
                nowMs = System.currentTimeMillis()
                kotlinx.coroutines.delay(1000)
            }
        }
    }
    var selectedPos by remember(state.session.id) { mutableStateOf<Int?>(null) }
    // Lotto 895 (scheda n. 11): la selezione fissata da Salta/lista
    // scade da sola quando l'esercizio selezionato viene completato —
    // l'avanzamento automatico riprende (effectiveSelectedPosition).
    androidx.compose.runtime.LaunchedEffect(state.session, selectedPos) {
        if (selectedPos != null &&
            GymSessionLogic.effectiveSelectedPosition(state.session, selectedPos) == null) selectedPos = null
    }
    val currentPos = GymSessionLogic.effectiveSelectedPosition(state.session, selectedPos)
        ?: GymSessionLogic.currentExercisePosition(state.session)
    var editSet by remember { mutableStateOf<SetRow?>(null) }
    var editIsKg by remember { mutableStateOf(true) }

    Scaffold(containerColor = EvoTokens.Bg) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState())
                .padding(horizontal = AppDensity.SCREEN_H_PADDING_DP.dp, vertical = AppDensity.SCREEN_V_PADDING_DP.dp),
            verticalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("‹ Allenamento", style = MaterialTheme.typography.labelLarge.copy(fontSize = AppDensity.BACK_LABEL_SP.sp), color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onBack() })
                Column(horizontalAlignment = androidx.compose.ui.Alignment.End) {
                    Text("Seduta di oggi", style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    Text(GymSessionLogic.fmtDateIT(state.session.sessionDate),
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                }
            }
            Text(state.session.planDayLabel ?: "Seduta libera",
                style = MaterialTheme.typography.headlineSmall.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            // Progresso: barra + «n/N serie».
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { GymSessionLogic.progressFraction(state.session) },
                    modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                    color = EvoTokens.Primary, trackColor = EvoTokens.SurfaceAlt)
                Text("${state.session.completedSets}/${state.session.totalSets} serie",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            }
            // Riga viva: battito · tempo seduta · pausa (quando attiva).
            // G8 (rilievo a vista 2026-12-26 13:09): con battito+tempo+pausa
            // sulla stessa riga il «+30s» finiva schiacciato in una colonna
            // strettissima (testo impilato un carattere per riga). Ora la
            // pausa ha la sua riga dedicata sotto, con azioni a chip larghe
            // e testi mai a capo.
            val restRemaining = restEndsAtMs?.let { ((it - nowMs) / 1000).coerceAtLeast(0) }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.HeroBg)
                    .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(hrLiveText ?: "♥ — bpm", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    GymSessionLogic.sessionElapsedSec(state.session, nowMs)?.let {
                        Text("⏱ ${GymSessionLogic.elapsedText(it)}",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.SilverDim)
                    }
                    Spacer(Modifier.weight(1f))
                    if (restRemaining != null && restRemaining > 0) {
                        Text(GymSessionLogic.restText(restRemaining),
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                            color = EvoTokens.Primary, fontWeight = FontWeight.Bold, softWrap = false)
                    }
                }
                if (restRemaining != null && restRemaining > 0) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                    ) {
                        Text("+30s", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                            color = EvoTokens.Primary, fontWeight = FontWeight.Bold, softWrap = false,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(EvoTokens.SurfaceAlt)
                                .clickable { onRestAdd30() }
                                .padding(horizontal = 14.dp, vertical = 6.dp))
                        Text("Salta", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold, softWrap = false,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(EvoTokens.SurfaceAlt)
                                .clickable { onRestSkip() }
                                .padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
            }
            // Esercizio CORRENTE in card evidenziata.
            val current = state.exercises.firstOrNull { it.position == currentPos }
            if (current != null) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .border(1.5.dp, EvoTokens.Primary, RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                ) {
                    // G4: nome su riga propria, contatore serie SOTTO.
                    // Lotto 822 (E75): esercizio ESEGUITO = nome VERDE.
                    // Lotto 905: marcatore manubrio sulla STESSA riga
                    // del nome, solo col flag attivo (layout invariato).
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(current.name, style = MaterialTheme.typography.titleLarge.copy(fontSize = AppDensity.SCREEN_TITLE_SP.sp),
                            color = if (current.done) EvoTokens.Primary else EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        if (dumbbellMarkVisible(current)) DumbbellMark()
                        if (legMarkVisible(current)) LegMark()
                    }
                    Text(if (current.done) "${current.progressText} · ✓ completato" else current.progressText,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp),
                        color = if (current.done) EvoTokens.Primary else EvoTokens.SilverDim)
                    current.targetText?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    }
                    current.lastTimeText?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                    current.sets.forEach { row ->
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        SetRowCompact(
                            row = row,
                            enabled = !state.isClosed,
                            onToggle = { onToggleSet(row.exercisePosition, row.setPosition) },
                            onQuickWeight = { steps -> onQuickWeight(row.exercisePosition, row.setPosition, steps) },
                            onQuickReps = { steps -> onQuickReps(row.exercisePosition, row.setPosition, steps) },
                            onEditKg = { editSet = row; editIsKg = true },
                            onEditReps = { editSet = row; editIsKg = false },
                        )
                    }
                    current.volumeText?.let {
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
                    }
                    // Lotto 822 (E75, spec. Nicola 07:59): DURANTE la
                    // seduta, SALTA o CANCELLA l'esercizio corrente
                    // senza chiudere la seduta. Salta = selezione al
                    // prossimo esercizio aperto; Cancella = rimozione
                    // vera con conferma in due tocchi (come Annulla).
                    if (!state.isClosed) {
                        var confirmRemove by remember(state.session.id, current.position) { mutableStateOf(false) }
                        Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                            val nextPos = GymSessionLogic.nextExercisePosition(state.session, current.position)
                            if (nextPos != null) {
                                Text("Salta esercizio", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                    color = EvoTokens.Primary, fontWeight = FontWeight.Bold, softWrap = false,
                                    modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(EvoTokens.SurfaceAlt)
                                        .clickable { selectedPos = nextPos }
                                        .padding(horizontal = 14.dp, vertical = 6.dp))
                            }
                            Text(if (confirmRemove) "Confermi? Cancella esercizio" else "Cancella esercizio",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                color = EvoTokens.Danger, fontWeight = FontWeight.Bold, softWrap = false,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(EvoTokens.SurfaceAlt)
                                    .clickable {
                                        if (confirmRemove) { confirmRemove = false; selectedPos = null; onRemoveExercise(current.position) }
                                        else confirmRemove = true
                                    }
                                    .padding(horizontal = 14.dp, vertical = 6.dp))
                        }
                    }
                }
            }
            // A SEGUIRE: gli altri esercizi, compatti, tocco = diventa corrente.
            val others = state.exercises.filter { it.position != currentPos }
            if (others.isNotEmpty()) {
                Text("A SEGUIRE", style = MaterialTheme.typography.labelMedium, color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface),
                ) {
                    others.forEachIndexed { idx, block ->
                        if (idx > 0) Divider(color = EvoTokens.Divider)
                        Row(
                            Modifier.fillMaxWidth().clickable { selectedPos = block.position }
                                .padding(horizontal = AppDensity.CARD_PADDING_DP.dp, vertical = 11.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                        ) {
                            // Lotto 926 (A7/T6-41): il nome CEDE spazio
                            // (weight + ellissi), il target si misura
                            // SEMPRE per intero — sul campo veniva
                            // troncato a destra («pausa 1!»).
                            Row(Modifier.weight(1f), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (block.done) "✓ ${block.name}" else block.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                                    color = if (block.done) EvoTokens.Primary else EvoTokens.Silver, fontWeight = FontWeight.Bold,
                                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                if (dumbbellMarkVisible(block)) DumbbellMark()
                                if (legMarkVisible(block)) LegMark()
                            }
                            Text(GymSessionLogic.upcomingTargetText(block),
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim,
                                maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
            if (state.exercises.isEmpty()) {
                Text("Seduta senza esercizi", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
            }
            state.volumeText?.let {
                Text(it, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            }
            // Lotto 823 (E75, spec. Nicola 07:59 + 08:03): a seduta
            // chiusa questa schermata E' il dettaglio dallo Storico e
            // il riepilogo di fine sessione: card «Riepilogo e analisi»
            // con i soli dati veri + via ESPLICITA di cancellazione
            // (T6-26: oltre al tap prolungato, un'azione visibile).
            if (state.isClosed) {
                var confirmDeleteClosed by remember(state.session.id) { mutableStateOf(false) }
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                        .padding(AppDensity.CARD_PADDING_DP.dp),
                    verticalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                ) {
                    Text("Riepilogo e analisi", style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                    sessionAnalysisLines(state.session, state.bodyWeightKg).forEach { line ->
                        Text(line, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp), color = EvoTokens.Silver)
                    }
                    Text(if (confirmDeleteClosed) "Confermi? Tocca ancora per cancellare" else "Cancella seduta",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                        color = EvoTokens.Danger, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(EvoTokens.SurfaceAlt)
                            .clickable {
                                if (confirmDeleteClosed) onDeleteSession() else confirmDeleteClosed = true
                            }
                            .padding(horizontal = 14.dp, vertical = 6.dp))
                }
            }
            // Fondo pagina: Chiudi seduta + Annulla affiancati (mockup 15).
            var confirmCancel by remember(state.session.id) { mutableStateOf(false) }
            var confirmDelete by remember(state.session.id) { mutableStateOf(false) }
            val closeEnabled = state.closeAction != SedutaCloseAction.NONE
            Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp)) {
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                        .background(if (state.canClose) EvoTokens.Primary else EvoTokens.Surface)
                        .clickable(enabled = closeEnabled) {
                            when (state.closeAction) {
                                SedutaCloseAction.CLOSE -> onClose()
                                SedutaCloseAction.CANCEL ->
                                    if (confirmCancel) onDeleteSession() else confirmCancel = true
                                SedutaCloseAction.NONE -> Unit
                            }
                        }.padding(AppDensity.CARD_PADDING_DP.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                ) {
                    Text(if (confirmCancel && state.closeAction == SedutaCloseAction.CANCEL)
                            "Confermi? Tocca ancora" else state.closeLabel,
                        style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                        color = if (state.canClose) EvoTokens.Bg else EvoTokens.Silver, fontWeight = FontWeight.Bold,
                        maxLines = 1, softWrap = false)
                }
                if (state.closeAction == SedutaCloseAction.CLOSE) {
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp)).background(EvoTokens.Surface)
                            .border(1.5.dp, EvoTokens.Danger, RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
                            .clickable {
                                if (confirmDelete) onDeleteSession() else confirmDelete = true
                            }.padding(AppDensity.CARD_PADDING_DP.dp),
                        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    ) {
                        Text(if (confirmDelete) "Confermi? Elimina" else "Annulla",
                            style = MaterialTheme.typography.titleMedium.copy(fontSize = AppDensity.ENTRY_TITLE_SP.sp),
                            color = EvoTokens.Danger, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                }
            }
            Text(state.closeHint, style = MaterialTheme.typography.bodySmall.copy(fontSize = AppDensity.SMALL_SP.sp), color = EvoTokens.SilverDim)
            // G5: margine sicuro a fondo pagina — il piede (conferme
            // incluse) non finisce mai sotto la barra dell'app.
            Spacer(Modifier.height(GymSessionLogic.FOOTER_SAFE_PADDING_DP.dp))
        }
    }
    // Inserimento diretto: tocco sul valore kg o reps della serie.
    editSet?.let { row ->
        var text by remember(row.exercisePosition, row.setPosition, editIsKg) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editSet = null },
            title = { Text(if (editIsKg) "Peso della serie (kg)" else "Ripetizioni della serie") },
            text = {
                OutlinedTextField(text, { text = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                    singleLine = true, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    if (editIsKg) {
                        parseDirectWeight(text)?.let { onSetWeight(row.exercisePosition, row.setPosition, it) }
                    } else {
                        text.trim().toIntOrNull()?.takeIf { it in 0..999 }
                            ?.let { onSetReps(row.exercisePosition, row.setPosition, it) }
                    }
                    editSet = null
                }) { Text("Applica") }
            },
            dismissButton = { TextButton(onClick = { editSet = null }) { Text("Annulla") } },
        )
    }
}

/** Riga serie compatta su UNA riga (mockup 15): n° · stepper kg · × · stepper reps · ✓. */
@Composable
private fun SetRowCompact(
    row: SetRow,
    enabled: Boolean,
    onToggle: () -> Unit,
    onQuickWeight: (Int) -> Unit,
    onQuickReps: (Int) -> Unit,
    onEditKg: () -> Unit,
    onEditReps: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text("${row.setPosition + 1}", style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
            color = EvoTokens.SilverDim, fontWeight = FontWeight.Bold, modifier = Modifier.width(16.dp))
        if (!enabled) {
            // Lotto 921 (A3/T6-36): seduta conclusa = SOLA LETTURA —
            // i valori della serie sono TESTO statico, nessuno stepper
            // (prima gli stepper disabilitati sembravano attivi).
            Text(
                "${row.weightKg?.let { kg -> "${fmtDecIT(kg, if (kg % 1.0 == 0.0) 0 else 1)} kg" } ?: "— kg"}" +
                    " × ${row.reps?.let { "$it reps" } ?: "— reps"}",
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
                color = EvoTokens.Silver, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.size(GymSessionLogic.SET_OK_BUTTON_DP.dp).clip(CircleShape)
                    .background(if (row.completed) EvoTokens.Primary else EvoTokens.SurfaceAlt),
                contentAlignment = androidx.compose.ui.Alignment.Center,
            ) {
                Text("✓", style = MaterialTheme.typography.titleMedium,
                    color = if (row.completed) EvoTokens.Bg else EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
            }
            return
        }
        Stepper(
            valueText = row.weightKg?.let { kg -> "${fmtDecIT(kg, if (kg % 1.0 == 0.0) 0 else 1)} kg" } ?: "— kg",
            enabled = enabled,
            actions = StepperActions(
                onMinus = { onQuickWeight(-1) },
                onPlus = { onQuickWeight(+1) },
                onValue = onEditKg,
            ),
            // Lotto 890 (scheda n. 10): peso riproposto in ROSSO finche' non confermato.
            valueColor = if (row.weightProposed) EvoTokens.Danger else EvoTokens.Silver,
        )
        Text("×", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.SilverDim)
        Stepper(
            valueText = row.reps?.let { "$it reps" } ?: "— reps",
            enabled = enabled,
            actions = StepperActions(
                onMinus = { onQuickReps(-1) },
                onPlus = { onQuickReps(+1) },
                onValue = onEditReps,
            ),
        )
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(GymSessionLogic.SET_OK_BUTTON_DP.dp).clip(CircleShape)
                .background(if (row.completed) EvoTokens.Primary else EvoTokens.SurfaceAlt)
                .clickable(enabled = enabled) { onToggle() },
            contentAlignment = androidx.compose.ui.Alignment.Center,
        ) {
            Text("✓", style = MaterialTheme.typography.titleMedium,
                color = if (row.completed) EvoTokens.Bg else EvoTokens.SilverDim, fontWeight = FontWeight.Bold)
        }
    }
}

/** Callback dello Stepper raggruppate (lotto 891: firma sotto la soglia detekt LongParameterList). */
private data class StepperActions(
    val onMinus: () -> Unit,
    val onPlus: () -> Unit,
    val onValue: () -> Unit,
)

/** Stepper compatto: − valore + in un contenitore unico; tocco sul valore = inserimento diretto. */
@Composable
private fun Stepper(
    valueText: String,
    enabled: Boolean,
    actions: StepperActions,
    valueColor: androidx.compose.ui.graphics.Color = EvoTokens.Silver,
) {
    Row(
        Modifier.clip(RoundedCornerShape(11.dp)).background(EvoTokens.SurfaceAlt),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
    ) {
        Text("−", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(enabled = enabled) { actions.onMinus() }
                .padding(horizontal = 10.dp, vertical = 8.dp))
        Text(valueText, style = MaterialTheme.typography.bodyMedium.copy(fontSize = AppDensity.BODY_SP.sp),
            color = valueColor, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
            modifier = Modifier.clickable(enabled = enabled) { actions.onValue() })
        Text("+", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickable(enabled = enabled) { actions.onPlus() }
                .padding(horizontal = 10.dp, vertical = 8.dp))
    }
}
