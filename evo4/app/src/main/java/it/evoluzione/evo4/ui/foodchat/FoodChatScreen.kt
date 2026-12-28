package it.evoluzione.evo4.ui.foodchat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import it.evoluzione.evo4.data.ocr.MlKitOcrEngine
import java.io.File
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.home.fmtIntIT
import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTokens
import it.evoluzione.evo4.ui.theme.SaveActionButton

/**
 * Card CHAT ALIMENTI dentro il Diario: testo libero (scritto o dettato con
 * la tastiera), analisi contro il database integrato (storico backend
 * completo, passo 361), proposta con quantita' modificabili, ricerca in
 * rete di riserva su Open Food Facts per i cibi non trovati (valori
 * proposti, mai usati senza conferma), valori a mano in alternativa,
 * conferma che salva il pasto nel diario e i nuovi alimenti nel database
 * locale. Logica pura in FoodChatLogic/OpenFoodFactsLogic (host).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FoodChatCard(
    state: FoodChatUiState,
    onAnalyze: (String) -> Unit = {},
    // Lotto 585: le foto passano dai BLOCCHI OCR (il ViewModel prova
    // prima la lettura come etichetta nutrizionale); ripiego storico
    // = testo unito analizzato come testo scritto.
    onAnalyzePhoto: (List<String>) -> Unit = { blocks -> onAnalyze(ocrBlocksToChatText(blocks)) },
    onSetQuantity: (Int, Double?) -> Unit = { _, _ -> },
    onSetManual: (Int, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
    onRemoveLine: (Int) -> Unit = {},
    onConfirm: (String) -> Unit = {},
    onSearchWeb: (Int) -> Unit = {},
    // Lotto 748 (E48-b): spunta «salva nel database» sulla riga.
    onToggleSaveToDb: (Int) -> Unit = {},
    // Lotto 796 (E64): spunta obbligatoria sulla proposta Gemini —
    // RIMOSSA dalla facciata nel lotto 810 (E71); parametro conservato
    // per il cablaggio esistente, non piu' reso.
    onToggleGeminiConfirm: (Int) -> Unit = {},
    // Lotto 810 (E71): TAP sulla scheda di una riga pronta = la riga
    // entra subito nel pasto (pasto noto dalla card).
    onInsertLine: (Int) -> Unit = {},
    // Lotto 767 (E49-b): «Riprova» dell'ultimo invio Gemini fallito.
    onRetryGemini: () -> Unit = {},
    onConfirmWeb: (Int) -> Unit = {},
    onRejectWeb: (Int) -> Unit = {},
    onSelectWebProposal: (Int, Int) -> Unit = { _, _ -> },
    onRemovePhoto: (Int) -> Unit = {},
    // Lotto 655: foto + EAN dalla scansione barcode dedicata sulla
    // stessa immagine (rotta barcode prima dell'OCR nel ViewModel).
    onAnalyzePhotoWithBarcode: (List<String>, String?) -> Unit = { blocks, _ -> onAnalyzePhoto(blocks) },
    // Lotto 657: foto completa per il secondo livello Gemini
    // (blocchi, EAN, immagine base64, mime) — usata solo se la
    // rotta barcode non risolve e Nicola ha salvato la sua chiave.
    onAnalyzePhotoFull: (List<String>, String?, String?, String?) -> Unit =
        { blocks, ean, _, _ -> onAnalyzePhotoWithBarcode(blocks, ean) },
    fixedMealType: String? = null,
    // Lotto 658 (Diario Pratico 22:34): pannello UNICO — icona codice a
    // barre sulla stessa riga del campo testo (apre lo scanner).
    // Lotto 682 (E26, Nicola 2026-12-27): chip «Come ieri» RIMOSSA su
    // sua richiesta — resta solo la forma scritta in chat
    // («<pasto> come ieri», percorso testuale invariato nel ViewModel).
    onBarcode: () -> Unit = {},
    // Lotto 661 (correzioni di Nicola sulla 924, 23:02): il pasto del
    // pannello si cambia dall'ELENCO A SCOMPARSA nella card stessa —
    // il chiamante aggiorna il pasto fissato, analisi e «Salva»
    // seguono il nuovo pasto.
    onFixedMealChange: (String) -> Unit = {},
    // Lotto 816 (E74, T6-21): gestione del catalogo personale dal
    // pannello «Database e fonti» (rimozione/correzione voci).
    onRemovePersonalFood: (String) -> Unit = {},
    onUpdatePersonalFood: (String, Double?, Double?, Double?, Double?) -> Unit = { _, _, _, _, _ -> },
) {
    var text by remember { mutableStateOf("") }
    var mealType by remember { mutableStateOf("lunch") }
    // Lotto 664: fonti CHIUSE di default (SOURCES_PANEL_DEFAULT_OPEN)
    // e ri-chiuse a ogni cambio pasto del pannello: si aprono solo
    // con un tocco apposta sulla loro voce, in fondo alla card.
    var showSources by remember(fixedMealType) { mutableStateOf(SOURCES_PANEL_DEFAULT_OPEN) }
    var inputStatus by remember { mutableStateOf<String?>(null) }
    fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()

    // Passo 485 — UN TAP = L'AZIONE PARTE (correzione collaudo 802):
    // i launcher stanno QUI nella card, nessun passaggio intermedio,
    // nessuna navigazione a schermate generiche. Foto/screen =
    // selettore immagini di sistema; il testo OCR entra da solo
    // nell'analisi della chat. (Lotto 658: riga unica del pannello.)
    val context = LocalContext.current
    // Lotto 662: URI della foto scattata con la fotocamera diretta.
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    // Lotto 657: bytes dell'immagine per l'eventuale livello
    // Gemini (letti una volta sola, solo in memoria; oltre ~10 MB
    // si rinuncia e resta l'OCR sul telefono, dichiarato dal
    // percorso a valle che non riceve l'immagine).
    fun readImageForGemini(uri: Uri): Pair<String?, String?> = try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || bytes.size > 10_000_000) null to null
        else android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP) to
            (context.contentResolver.getType(uri) ?: "image/jpeg")
    } catch (e: Exception) { null to null }
    fun handleOcrImage(uri: Uri) {
        // Lotto 655 (esito Diagnostica 918): PRIMA la scansione
        // CODICE A BARRE dedicata sulla foto — se da' un EAN, la
        // proposta puo' nascere da Open Food Facts senza la tabella
        // OCR. Poi l'OCR testo: i ritagli 2x (lotto 652) si fanno
        // solo se non c'e' un EAN (con un codice valido la tabella
        // non serve e il giro ritagli e' tempo perso).
        it.evoluzione.evo4.data.ocr.MlKitBarcodeEngine.scan(context, uri) { ean ->
            MlKitOcrEngine.recognizeWithZoomRetry(context, uri,
                needsRetry = { blocks -> ean == null && classifyPhotoBlocks(blocks).kind != PhotoPhotoKind.LABEL },
            ) { blocks, error, meta ->
                if (blocks != null) {
                    // Lotto 585: mai testo OCR grezzo in chat e mai nel
                    // campo: la foto va ai blocchi, la proposta pulita
                    // (etichetta o analisi) arriva dallo stato.
                    inputStatus = ocrChatStatusText(blocks)
                    if (ocrBlocksToChatText(blocks).isNotBlank() || ean != null) {
                        val (b64, mime) = readImageForGemini(uri)
                        onAnalyzePhotoFull(blocks, ean, b64, mime)
                    }
                } else if (ean != null) {
                    // OCR fallito ma codice letto: la rotta barcode
                    // prova comunque (blocchi vuoti dichiarati).
                    onAnalyzePhotoWithBarcode(emptyList(), ean)
                } else {
                    inputStatus = "Lettura della foto non riuscita (${error ?: "errore OCR"}): scrivi i cibi nel campo."
                }
            }
        }
    }
    // Lotto 662 (correzioni di Nicola sulla 924, 23:02): fotocamera
    // diretta e microfono RIPRISTINATI nel pannello — il 658 li aveva
    // tolti dalla riga quotidiana e Nicola li rivuole. Fotocamera =
    // scatto in app (TakePicture su file temporaneo via FileProvider),
    // la foto entra nello STESSO percorso di analisi della galleria
    // (barcode → Gemini → OCR). Microfono = dettatura di sistema in
    // italiano, il testo va nel campo, modificabile prima di
    // «Analizza»; se il riconoscimento non e' disponibile, dichiarato.
    // Lotto 672 (E21): le foto scelte NON partono subito — diventano
    // ANTEPRIME rimovibili nel riquadro; l'analisi parte all'INVIO e
    // la foto entra allora in chat come messaggio (come oggi).
    var pendingPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var plusOpen by remember { mutableStateOf(false) }
    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingCameraUri
        if (ok && uri != null) pendingPhotos = pendingPhotos + uri
        else if (!ok) inputStatus = "Foto non scattata: nessun testo letto."
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingPhotos = pendingPhotos + uri
    }
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = if (result.resultCode == Activity.RESULT_OK) {
            speechResultText(
                result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS) ?: emptyList())
        } else null
        if (spoken != null) {
            text = if (text.isBlank()) spoken else "$text $spoken"
            inputStatus = null
        } else if (result.resultCode == Activity.RESULT_OK) {
            inputStatus = SPEECH_EMPTY_TEXT
        }
    }
    fun launchCamera() {
        val dir = File(context.cacheDir, "chat_foto").apply { mkdirs() }
        val file = File(dir, "chat_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }
    fun launchSpeech() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            inputStatus = SPEECH_UNAVAILABLE_TEXT
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "it-IT")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Di' i cibi e le quantita'")
        }
        speechLauncher.launch(intent)
    }

    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(AppDensity.CARD_RADIUS_DP.dp))
            .background(EvoTokens.Surface).padding(AppDensity.CARD_PADDING_DP.dp),
    ) {
        // Passo 484 + lotto 664 (correzioni sulla 926, 23:23): in
        // testa alla chat SOLO il titolo. Il blocco «Database e
        // fonti» NON sta piu' qui: la sua voce e' in FONDO alla card,
        // fuori dal percorso di inserimento, chiusa di default —
        // ne' il muro di spiegazioni ne' la riga tecnica di
        // sincronizzazione compaiono nel percorso (lotto 651 resta:
        // la riga sync sta solo dentro quel pannello, se aperto).
        Text(if (fixedMealType != null) "Inserisci in ${it.evoluzione.evo4.ui.diario.mealTypeLabel(fixedMealType)}" else "Chat alimenti",
            style = MaterialTheme.typography.titleMedium,
            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
        // Lotto 612 (E4): il pasto fissato si vede in TESTA alla chat,
        // prima di scrivere o fotografare — mai richiesto di nuovo.
        // Lotto 672 (E21, Nicola 2026-12-27 05:20): l'ELENCO A
        // SCOMPARSA «Pasto fissato» (661) NON sta piu' qui — la scelta
        // del pasto e' la riga del RIEPILOGO PASTI in Diario (lotto
        // 671), evidenziata; qui resta solo il titolo col pasto scelto.
        // (onFixedMealChange resta nella firma per il cablaggio.)
        // Lotto 665 (correzioni sulla 926, 23:23): CONVERSAZIONE.
        // La chat torna conversazionale com'era prima della 924:
        // messaggi di Nicola (foto caricate, bolle a destra) e
        // messaggi dell'assistente (esiti analisi, bolle a sinistra),
        // nell'ordine dato da chatConversationMessages. Le proposte
        // (righe alimento, sotto) sono messaggi dell'assistente.
        // Lotto 656: i testi di stato passano dalla composizione
        // chatRenderedStatusTexts — lo stesso testo portato da piu'
        // campi (parseStatus E savedMessage) si rende UNA volta sola.
        val renderedStatusTexts = chatRenderedStatusTexts(state.parseStatus, state.savedMessage)
        val photoTexts = if (state.chatPhotos.isNotEmpty()) {
            state.chatPhotos.map { it.declarationText() }
        } else state.photoDeclarations
        chatConversationMessages(photoTexts, renderedStatusTexts).forEach { message ->
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Row(Modifier.fillMaxWidth(),
                horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start) {
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (message.fromUser) EvoTokens.Primary else EvoTokens.SurfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(message.text, style = MaterialTheme.typography.bodySmall,
                        color = if (message.fromUser) EvoTokens.Bg else EvoTokens.Silver)
                    // Lotto 619+633: la foto dichiarata resta
                    // richiamabile ed eliminabile dalla sua bolla.
                    if (message.fromUser) {
                        state.chatPhotos.firstOrNull { it.declarationText() == message.text }?.let { photo ->
                            Text("elimina", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Bg,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { onRemovePhoto(photo.number) })
                        }
                    }
                }
            }
        }
        // Lotto 767 (E49-b): pulsante «Riprova» visibile solo quando
        // l'ultimo invio testo e' fallito con esito Gemini distinto.
        if (state.geminiRetryAvailable) {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text("Riprova", style = MaterialTheme.typography.bodyMedium,
                color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable { onRetryGemini() })
        }
        // Lotto 665: ogni proposta e' un MESSAGGIO dell'assistente
        // (bolla a sinistra): nome, valori, quantita' e conferme
        // restano dentro la bolla, come prima della 924.
        val insertMealType = fixedMealType ?: state.mealType
        state.lines.forEachIndexed { index, line ->
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(EvoTokens.SurfaceAlt)
                    .then(
                        if (line.ready && insertMealType != null)
                            Modifier.clickable { onInsertLine(index) }
                        else Modifier)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(line.requestedName, style = MaterialTheme.typography.bodyMedium,
                    color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                Text("rimuovi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim,
                    modifier = Modifier.clickable { onRemoveLine(index) })
            }
            Text(line.statusText, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            line.caloriesKcal?.let {
                Text("${fmtIntIT(it)} kcal · P ${fmtIntIT(line.proteinG ?: 0.0)}g · " +
                    "C ${fmtIntIT(line.carbohydrateG ?: 0.0)}g · G ${fmtIntIT(line.fatG ?: 0.0)}g",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
            }
            if (line.geminiPer100 != null && line.matched == null && line.manualPer100 == null) {
                // Lotto 810 (E71, direttiva di Nicola 2026-12-28
                // 06:24): proposta Gemini in scheda SENZA spunta di
                // conferma — valori per 100 g dichiarati «stima»,
                // correggibili coi campi manuali sotto; il TAP sulla
                // scheda inserisce la riga nel pasto.
                val g = line.geminiPer100
                Text("Stima Gemini per 100 g: ${fmtIntIT(g.caloriesKcal ?: 0.0)} kcal · " +
                    "P ${fmtIntIT(g.proteinG ?: 0.0)}g · C ${fmtIntIT(g.carbohydrateG ?: 0.0)}g · " +
                    "G ${fmtIntIT(g.fatG ?: 0.0)}g · tocca la scheda per inserire",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
            }
            if (line.ready && line.matched == null) {
                // Lotto 810 (E71, decisione di Nicola 2026-12-28
                // 06:25): la SOLA spunta residua e' questa, per il
                // DATABASE, ed e' PRE-ATTIVA — Nicola la toglie solo
                // se non vuole salvare l'alimento. Valori database
                // sempre per 100 g: la quantita' non si chiede.
                Text(
                    if (line.saveToDb) "☑ Inserisci nel database (valori per 100 g)" else "☐ Inserisci nel database (valori per 100 g)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (line.saveToDb) EvoTokens.Primary else EvoTokens.SilverDim,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { onToggleSaveToDb(index) })
            }
            var qtyText by remember(line.quantityG, index) { mutableStateOf(line.quantityG.toString().replace('.', ',')) }
            var editingQty by remember(index) { mutableStateOf(false) }
            if (!line.quantityWasProposed && !editingQty) {
                // Passo 484: quantita' gia' scritta nel messaggio — NON si
                // richiede una seconda volta; si cambia solo con «correggi».
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Text("Quantità dal messaggio: ${fmtIntIT(line.quantityG)} g",
                        style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                    Text("correggi", style = MaterialTheme.typography.bodySmall, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { editingQty = true })
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                    OutlinedTextField(qtyText, { qtyText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text("Quantità g") }, singleLine = true, modifier = Modifier.weight(1f))
                    Text("Applica", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                        modifier = Modifier.clickable { onSetQuantity(index, num(qtyText)); editingQty = false })
                }
            }
            // Lotto 747 (E48, direttiva di Nicola 2026-12-27 17:23):
            // il pulsante «CERCA SU OPEN FOOD FACTS» e' RIMOSSO dalla
            // facciata del Diario (dichiarato R19): la riga non trovata
            // resta dichiarata tale; Open Food Facts resta dietro la
            // rotta codice a barre (I-DAT-06), non come ricerca a mano.
            if (state.webResultsIndex == index && state.webResults.isNotEmpty()) {
                // Lista risultati reali selezionabili (passo 473):
                // nome ed eventuale marca, kcal e macro per 100 g.
                state.webResults.forEachIndexed { pIndex, proposal ->
                    Column(
                        Modifier.fillMaxWidth().clickable { onSelectWebProposal(index, pIndex) }
                            .padding(vertical = 6.dp),
                    ) {
                        Text(
                            proposal.foodName + (proposal.brand?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodyMedium,
                            color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
                        Text("${fmtIntIT(proposal.caloriesKcal ?: 0.0)} kcal/100g · " +
                            "P ${fmtIntIT(proposal.proteinG ?: 0.0)}g · C ${fmtIntIT(proposal.carbohydrateG ?: 0.0)}g · " +
                            "G ${fmtIntIT(proposal.fatG ?: 0.0)}g — tocca per usare",
                            style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    }
                }
            }
            line.webProposal?.let { proposal ->
                Text("Proposta Open Food Facts: ${proposal.foodName} · " +
                    "${fmtIntIT(proposal.caloriesKcal ?: 0.0)} kcal/100g · " +
                    "P ${fmtIntIT(proposal.proteinG ?: 0.0)}g · C ${fmtIntIT(proposal.carbohydrateG ?: 0.0)}g · " +
                    "G ${fmtIntIT(proposal.fatG ?: 0.0)}g",
                    style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver)
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    Text("Conferma valori", style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.Primary, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onConfirmWeb(index) })
                    Text("Rifiuta", style = MaterialTheme.typography.bodyMedium,
                        color = EvoTokens.SilverDim,
                        modifier = Modifier.clickable { onRejectWeb(index) })
                }
            }
            if (!line.ready) {
                // Lotto 741 (E40 giro 2, feedback campo di Nicola sulla
                // 971, 2026-12-27 17:05): i campi manuali NON stanno
                // piu' sempre aperti — nello stato senza valori la
                // scheda proposta occupava quasi tutto lo schermo e le
                // etichette «kcal/100g» si spezzavano su tre righe.
                // Ora: una voce «Inserisci i valori a mano ›»; aperti,
                // intestazione unica «Valori per 100 g» e 4 campi con
                // etichette corte (kcal · P · C · G). Funzione
                // conservata, spostata dietro un tocco (dichiarato).
                var manualOpen by remember(index) { mutableStateOf(false) }
                Text(if (manualOpen) "Inserisci i valori a mano ‹" else "Inserisci i valori a mano ›",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.clickable { manualOpen = !manualOpen })
                if (manualOpen) {
                    var mKcal by remember(index) { mutableStateOf("") }
                    var mP by remember(index) { mutableStateOf("") }
                    var mC by remember(index) { mutableStateOf("") }
                    var mF by remember(index) { mutableStateOf("") }
                    Text("Valori per 100 g", style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.SCREEN_V_PADDING_DP.dp)) {
                        OutlinedTextField(mKcal, { mKcal = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("kcal") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(mP, { mP = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("P") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(mC, { mC = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("C") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(mF, { mF = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                            label = { Text("G") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    // Lotto 808 (E68, V4-03): corpo da pulsante, non testo-link.
                    SaveActionButton("Salva valori") {
                        onSetManual(index, num(mKcal), num(mP), num(mC), num(mF))
                    }
                }
            }
            }
        }
        state.totalsText?.let {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            Text(it, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
        }
        if (state.lines.isNotEmpty()) {
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            val effectiveMeal = fixedMealType ?: state.mealType
            if (effectiveMeal != null) {
                Text("Pasto: ${it.evoluzione.evo4.ui.diario.mealTypeLabel(effectiveMeal)}",
                    style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver, fontWeight = FontWeight.Bold)
            } else {
                if (state.mealMissing) {
                    Text("Per quale pasto e'? Sceglilo qui — non lo indovino.",
                        style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.CARD_SPACING_DP.dp)) {
                    MEAL_TYPES.forEach { (code, label) ->
                        Text(label, style = MaterialTheme.typography.bodyMedium,
                            color = if (code == mealType) EvoTokens.Primary else EvoTokens.SilverDim,
                            fontWeight = if (code == mealType) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.clickable { mealType = code })
                    }
                }
            }
            Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
            // Lotto 658: UN solo tasto di salvataggio, «Salva».
            // Lotto 808 (E68, V4-03): corpo da pulsante pieno.
            SaveActionButton("Salva") { onConfirm(effectiveMeal ?: mealType) }
        }
        // Lotto 656+665: il salvataggio e' l'ultimo MESSAGGIO
        // dell'assistente nella conversazione — si rende solo se
        // NON e' gia' uscito come stato analisi (chatSavedMessage
        // sulla stessa composizione chatRenderedStatusTexts).
        chatSavedMessage(renderedStatusTexts)?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Silver,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp))
                        .background(EvoTokens.SurfaceAlt)
                        .padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        // Lotto 665: CAMPO DI SCRITTURA IN FONDO, come in una chat —
        // si legge la conversazione e poi si scrive. Riga unica
        // (lotti 658+662 invariati): campo testo + FOTOCAMERA
        // diretta, galleria, MICROFONO e codice a barre;
        // «Analizza» e' l'unico invio del testo, sotto la riga.
        // Lotto 682: nessun chip sopra la riga (rimosso, vedi sopra).
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        // Lotto 672 (E21): RIQUADRO DI SCRITTURA STILE Muse —
        // pillola arrotondata: «+» a sinistra (fotocamera/galleria/
        // barcode sotto il «+», ingressi conservati), campo testo che
        // cresce fino a CHAT_INPUT_MAX_LINES righe e poi scorre
        // dentro, microfono (dettatura nel campo), freccia di INVIO
        // colorata solo con contenuto (chatSendEnabled). «Analizza»
        // sparisce assorbito dall'invio. Le foto scelte stanno in
        // ANTEPRIMA rimovibile (✕) dentro il riquadro finche' non si
        // invia; all'invio entrano in chat come messaggi (handleOcrImage).
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                .background(EvoTokens.SurfaceAlt)
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            if (plusOpen) {
                CHAT_PLUS_MENU.forEach { (label, action) ->
                    Row(
                        Modifier.fillMaxWidth().clickable {
                            plusOpen = false
                            when (action) {
                                ChatInputAction.CAMERA_CAPTURE -> launchCamera()
                                ChatInputAction.PHOTO_PICKER -> photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                ChatInputAction.BARCODE_SCAN -> onBarcode()
                                else -> {}
                            }
                        }.padding(horizontal = 8.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                    ) {
                        Icon(
                            when (action) {
                                ChatInputAction.CAMERA_CAPTURE -> Icons.Filled.PhotoCamera
                                ChatInputAction.PHOTO_PICKER -> Icons.Filled.Image
                                else -> Icons.Filled.QrCodeScanner
                            },
                            contentDescription = label, tint = EvoTokens.Primary)
                        Text(label, style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Silver)
                    }
                }
            }
            pendingPhotos.forEachIndexed { index, uri ->
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    val thumb = remember(uri) {
                        try {
                            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = 16 }
                            context.contentResolver.openInputStream(uri)?.use {
                                android.graphics.BitmapFactory.decodeStream(it, null, opts)
                            }?.asImageBitmap()
                        } catch (e: Exception) { null }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(AppDensity.INNER_GAP_DP.dp),
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        if (thumb != null) {
                            androidx.compose.foundation.Image(thumb, contentDescription = pendingPhotoLabel(index),
                                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)),
                                contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                        } else {
                            Icon(Icons.Filled.Image, contentDescription = pendingPhotoLabel(index),
                                tint = EvoTokens.Primary)
                        }
                        Text(pendingPhotoLabel(index), style = MaterialTheme.typography.bodySmall,
                            color = EvoTokens.Silver)
                    }
                    Text("✕", style = MaterialTheme.typography.titleMedium, color = EvoTokens.Primary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable {
                            pendingPhotos = removePendingPhoto(pendingPhotos.map { it.toString() }, index)
                                .map { Uri.parse(it) }
                        })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
                IconButton(onClick = { plusOpen = !plusOpen }) {
                    Icon(Icons.Filled.Add, contentDescription = "Aggiungi foto o codice a barre",
                        tint = EvoTokens.Primary)
                }
                TextField(text, { text = it },
                    placeholder = { Text(CHAT_INPUT_PLACEHOLDER) },
                    singleLine = false, minLines = 1, maxLines = CHAT_INPUT_MAX_LINES,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = EvoTokens.SurfaceAlt,
                        unfocusedContainerColor = EvoTokens.SurfaceAlt,
                        focusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent,
                        unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent),
                    modifier = Modifier.weight(1f))
                IconButton(onClick = { launchSpeech() }) {
                    Icon(Icons.Filled.Mic, contentDescription = "Microfono",
                        tint = EvoTokens.Primary)
                }
                val sendEnabled = chatSendEnabled(text, pendingPhotos.size)
                IconButton(
                    enabled = sendEnabled,
                    onClick = {
                        val toSend = text
                        val photos = pendingPhotos
                        text = ""; pendingPhotos = emptyList()
                        if (toSend.isNotBlank()) onAnalyze(toSend)
                        photos.forEach { handleOcrImage(it) }
                    }) {
                    Icon(Icons.Filled.ArrowUpward, contentDescription = "Invia",
                        tint = if (sendEnabled) EvoTokens.Primary else EvoTokens.SilverDim)
                }
            }
        }
        inputStatus?.let {
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        // Lotto 664: la voce «Database e fonti ›» sta SOLO qui, in
        // fondo alla card e fuori dal percorso di inserimento,
        // CHIUSA di default: le sue righe (spiegazioni + riga
        // tecnica di sincronizzazione, lotto 651) compaiono solo
        // se Nicola la apre apposta, via sourcesPanelLines.
        Spacer(Modifier.height(AppDensity.SCREEN_V_PADDING_DP.dp))
        Text("Database e fonti ›", style = MaterialTheme.typography.bodyMedium, color = EvoTokens.Primary,
            fontWeight = FontWeight.Bold, modifier = Modifier.clickable { showSources = !showSources })
        sourcesPanelLines(showSources, state.historySyncText).forEach { line ->
            Text(line, style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
        }
        // Lotto 816 (E74, T6-21): gestione del catalogo personale —
        // SOLO dentro il pannello fonti aperto (I-DIA-05), mai nel
        // percorso di inserimento. Tap su una voce = dialogo con
        // valori per 100 g correggibili e rimozione della voce.
        if (showSources && state.personalCatalog.isNotEmpty()) {
            var editingFood by remember { mutableStateOf<it.evoluzione.evo4.data.model.FoodItemRecord?>(null) }
            Spacer(Modifier.height(AppDensity.INNER_GAP_DP.dp))
            Text("I tuoi alimenti salvati (${state.personalCatalog.size}) — tocca una voce per correggerla o rimuoverla",
                style = MaterialTheme.typography.bodySmall, color = EvoTokens.SilverDim)
            personalCatalogLines(state.personalCatalog).forEachIndexed { idx, line ->
                Text(line, style = MaterialTheme.typography.bodySmall, color = EvoTokens.Primary,
                    modifier = Modifier.clickable { editingFood = state.personalCatalog[idx] })
            }
            editingFood?.let { food ->
                var kcalText by remember(food) { mutableStateOf(food.caloriesKcal?.toString()?.replace('.', ',') ?: "") }
                var proteinText by remember(food) { mutableStateOf(food.proteinG?.toString()?.replace('.', ',') ?: "") }
                var carbsText by remember(food) { mutableStateOf(food.carbohydrateG?.toString()?.replace('.', ',') ?: "") }
                var fatText by remember(food) { mutableStateOf(food.fatG?.toString()?.replace('.', ',') ?: "") }
                AlertDialog(
                    onDismissRequest = { editingFood = null },
                    title = { Text(food.foodName) },
                    text = {
                        Column {
                            Text("Valori per 100 g", style = MaterialTheme.typography.bodySmall)
                            OutlinedTextField(value = kcalText, onValueChange = { kcalText = it },
                                label = { Text("kcal") }, singleLine = true)
                            OutlinedTextField(value = proteinText, onValueChange = { proteinText = it },
                                label = { Text("Proteine (g)") }, singleLine = true)
                            OutlinedTextField(value = carbsText, onValueChange = { carbsText = it },
                                label = { Text("Carboidrati (g)") }, singleLine = true)
                            OutlinedTextField(value = fatText, onValueChange = { fatText = it },
                                label = { Text("Grassi (g)") }, singleLine = true)
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            onUpdatePersonalFood(food.foodName, num(kcalText), num(proteinText), num(carbsText), num(fatText))
                            editingFood = null
                        }) { Text("Salva correzione") }
                    },
                    dismissButton = {
                        TextButton(onClick = {
                            onRemovePersonalFood(food.foodName)
                            editingFood = null
                        }) { Text("Rimuovi voce") }
                    })
            }
        }
    }
}
