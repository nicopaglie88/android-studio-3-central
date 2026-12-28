package it.evoluzione.evo4.ui.foodchat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import it.evoluzione.evo4.ui.home.fmtDecIT
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Archivio grezzo del database alimenti locale della chat (in app: SharedPreferences). */
interface FoodChatStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

data class FoodChatUiState(
    val catalogSize: Int,
    /** Esito dichiarato della sync storico backend (passo 361); null prima del load. */
    val historySyncText: String?,
    val lines: List<FoodChatLine>,
    val parseStatus: String?,
    val savedMessage: String?,
    val totalsText: String?,
    /** Indice della riga con ricerca web in corso; -1 = nessuna. */
    val webSearchingIndex: Int = -1,
    /** Lista risultati OFF selezionabili per una riga (passo 473). */
    val webResults: List<FoodItemRecord> = emptyList(),
    /** Riga a cui appartiene [webResults]; -1 = nessuna lista aperta. */
    val webResultsIndex: Int = -1,
    /** Esito distinto dell'ultima ricerca OFF (passo 473). */
    val webStatus: OffSearchStatus? = null,
    /** Pasto riconosciuto dal testo o fissato dalla Lista pasti (passo 484); null = da chiedere. */
    val mealType: String? = null,
    val mealMissing: Boolean = false,
    /** Lotto 619 (E4-ter): dichiarazioni «Foto N caricata» delle foto della sessione, in ordine. */
    val photoDeclarations: List<String> = emptyList(),
    /** Lotto 633: foto della sessione come oggetti (numero+tipo), per la gestione in chat (elimina). */
    val chatPhotos: List<ChatPhoto> = emptyList(),
    /** Lotto 767 (E49-b): true quando l'ultimo invio testo e' fallito in un esito Gemini dichiarato: la schermata mostra «Riprova». */
    val geminiRetryAvailable: Boolean = false,
    /** Lotto 816 (E74, T6-21): voci del catalogo personale salvato, per la gestione (rimozione/correzione) nel pannello fonti. */
    val personalCatalog: List<FoodItemRecord> = emptyList(),
)

/**
 * ViewModel Chat alimenti (correzione passo 361 da collaudo reale):
 * - il catalogo integrato nasce dallo STORICO COMPLETO: a ogni load, se il
 *   remoto e' collegato, syncMealsHistory scarica TUTTI i pasti storici
 *   dal backend (la finestra di 7 giorni della sync ordinaria lasciava il
 *   catalogo a 0 pur con 75 voci storiche presenti), poi il catalogo si
 *   costruisce da TUTTI i pasti locali + catalogo barcode + alimenti
 *   salvati dalla chat. Il contatore riflette gli alimenti reali caricati;
 * - un cibo non trovato puo' essere cercato su Open Food Facts
 *   ([webFetcher] iniettato; null = ricerca web non collegata, dichiarato):
 *   la proposta resta IN ATTESA finche' Nicola non conferma; solo i valori
 *   confermati entrano nel pasto e nel database locale.
 * La conferma salva il pasto nel diario via EvoRepository.saveMeal e i
 * nuovi alimenti (a mano o web confermati) nel database locale.
 */
class FoodChatViewModel(
    private val repository: EvoRepository,
    private val store: FoodChatStore,
    private val localCatalogProvider: () -> List<FoodItemRecord> = { emptyList() },
    private val onMealSaved: () -> Unit = {},
    private val webFetcher: OpenFoodFactsFetcher? = null,
    /** Lotto 655: fetcher OFF per CODICE a barre (API product); null = rotta barcode non collegata. */
    private val productFetcher: OpenFoodFactsProductFetcher? = null,
    /** Lotto 657: fetcher Gemini vision (secondo livello foto); null = livello non collegato. */
    private val geminiFetcher: GeminiVisionFetcher? = null,
    /** Lotto 657: chiave Gemini di Nicola dalle Impostazioni; null/vuota = livello saltato in silenzio. */
    private val geminiKeyProvider: () -> String? = { null },
    /** Lotto 617 (E4-bis): canale Diagnostica dell'ultima foto (righe OCR grezze + classificazione). */
    private val photoDiagnosticHook: ((String) -> Unit)? = null,
    /** Lotto 767 (E49-b): canale Diagnostica dell'ultimo esito Gemini (solo metadati, mai chiave/contenuto). */
    private val geminiDiagnosticHook: ((String) -> Unit)? = null,
) : ViewModel() {

    /** Lotto 767: ultimo invio testo fallito, per il pulsante «Riprova». */
    private var lastGeminiText: String? = null
    private var lastGeminiMeal: String? = null
    private var geminiRetryAvailable: Boolean = false

    private fun recordGemini(d: GeminiDiagnostic) {
        try {
            geminiDiagnosticHook?.invoke(geminiDiagnosticRecord(d))
        } catch (_: Exception) { /* la diagnostica non deve mai rompere la chat */ }
    }

    /** Lotto 767 (E49-b): ripete l'ultimo invio testo fallito, stessa rotta Gemini. */
    fun retryLastGeminiText() {
        val text = lastGeminiText ?: return
        if (!geminiRetryAvailable) return
        geminiRetryAvailable = false
        analyze(text, lastGeminiMeal)
    }

    private val _state = MutableStateFlow<FoodChatUiState?>(null)
    val state: StateFlow<FoodChatUiState?> = _state

    private var catalog: List<FoodItemRecord> = emptyList()
    private var chatFoods: List<FoodItemRecord> = emptyList()
    private var lines: List<FoodChatLine> = emptyList()
    private var parseStatus: String? = null
    private var historySyncText: String? = null
    private var webSearchingIndex: Int = -1
    private var webResults: List<FoodItemRecord> = emptyList()
    private var webResultsIndex: Int = -1
    private var webStatus: OffSearchStatus? = null
    private var mealType: String? = null
    private var mealMissing: Boolean = false
    // Lotto 585: proposta da etichetta fotografata in attesa di
    // quantita'/nome, e nome letto da una foto confezione in attesa
    // della tabella (due foto = un prodotto).
    private var pendingLabel: LabelPhotoProposal? = null
    private var pendingPackagingName: String? = null
    // Lotto 617 (E4-bis): esito foto «tabella non letta» APPICCICATO:
    // l'analisi del testo successivo NON lo cancella (guasto campo
    // 09:36 sulla 888: «200g foto» sovrascriveva lines/parseStatus e
    // a video restava solo l'analisi generica). Si azzera solo con
    // una nuova foto o con un salvataggio riuscito.
    private var stickyUnreadable: Boolean = false
    // Lotto 619 (E4-ter): foto della sessione come oggetti numerati,
    // dichiarati in chat e richiamabili («foto 1», «di questo»).
    private var photos: List<ChatPhoto> = emptyList()

    private fun current(saved: String? = null): FoodChatUiState = FoodChatUiState(
        catalogSize = catalog.size,
        historySyncText = historySyncText,
        lines = lines,
        parseStatus = parseStatus,
        savedMessage = saved,
        totalsText = if (lines.isEmpty()) null else chatTotalsText(lines),
        webSearchingIndex = webSearchingIndex,
        webResults = webResults,
        webResultsIndex = webResultsIndex,
        webStatus = webStatus,
        mealType = mealType,
        mealMissing = mealMissing,
        photoDeclarations = photos.map { it.declarationText() },
        chatPhotos = photos,
        geminiRetryAvailable = geminiRetryAvailable,
        personalCatalog = chatFoods,
    )

    private suspend fun rebuildCatalog() {
        val history = repository.allLocalMeals()
        catalog = buildIntegratedCatalog(history, localCatalogProvider() + chatFoods)
    }

    fun load() {
        viewModelScope.launch {
            chatFoods = parseChatFoods(store.readRaw())
            // CORREZIONE PASSO 483: lo stato INIZIALE si pubblica SUBITO,
            // costruito dai soli dati gia' sul telefono (chatFoods salvati,
            // pasti locali, catalogo locale), PRIMA di avviare la sync
            // storica: la card chat nel Diario compare SEMPRE all'apertura
            // e non resta mai invisibile in attesa della rete.
            rebuildCatalog()
            lines = emptyList()
            parseStatus = null
            historySyncText = FoodChatLoadLogic.initialSyncText(catalog.size)
            _state.value = current()
            if (!repository.isRemoteConnected()) {
                historySyncText = FoodChatLoadLogic.notConnectedText(catalog.size)
                _state.value = current()
                return@launch
            }
            // Sync storico PAGINATA (passo 365) in parallelo: mai piu'
            // tutto-o-niente — le pagine arrivate restano sul telefono e
            // il catalogo nasce anche da uno scarico parziale. Al termine
            // la card si AGGIORNA (testo di sync, dimensione catalogo),
            // mai nascosta o azzerata; un errore di sync lascia lo stato
            // pubblicato, con dichiarazione onesta (passo 483).
            historySyncText = try {
                val result = repository.syncMealsHistoryPaged()
                rebuildCatalog()
                val meals = repository.mealCount()
                it.evoluzione.evo4.data.sync.PagedHistoryStatusText.forChat(result, meals, catalog.size)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                FoodChatLoadLogic.syncFailedText(catalog.size)
            }
            _state.value = current()
        }
    }

    /**
     * Foto dalla chat (lotto 585): PRIMA tentativo etichetta via
     * OcrLabelLogic. Tabella -> SOLO proposta pulita coi valori per
     * 100 g (mai testo grezzo, mai analisi generica). Confezione ->
     * nome conservato in attesa della tabella. Altro (nessuna
     * tabella) -> STOP totale (lotto 631): il testo grezzo della
     * foto non viene mai analizzato come testo digitato.
     */
    /**
     * Lotto 655: ingresso foto con ROTTA BARCODE PRIMA. Se la
     * scansione dedicata (o, in ripiego, le cifre nei blocchi OCR)
     * danno un EAN valido e Open Food Facts ha il prodotto coi
     * valori, la proposta nasce dal CODICE — la tabella OCR non
     * serve. Niente barcode valido, prodotto assente/senza valori
     * o fetcher non collegato -> percorso OCR attuale invariato
     * ([analyzePhotoOcr]).
     */
    fun analyzePhoto(blocks: List<String>, fixedMealType: String? = null, barcodeEan: String? = null,
                     imageBase64: String? = null, imageMimeType: String? = null) {
        val ean = barcodeEan?.let { raw -> it.evoluzione.evo4.ui.barcode.parseBarcode(raw).gtin }
            ?: extractBarcodeFromBlocks(blocks)
        val fetcher = productFetcher
        if (ean == null || fetcher == null) {
            tryGeminiOrOcr(blocks, fixedMealType, imageBase64, imageMimeType)
            return
        }
        viewModelScope.launch {
            val json = try { fetcher.productJson(ean) } catch (e: Exception) { null }
            val result = parseOpenFoodFactsProduct(json, ean)
            if (result.status != BarcodeProductStatus.FOUND || result.proposal == null) {
                // Prodotto assente/senza valori o rete muta: secondo
                // livello Gemini (lotto 657), poi OCR attuale.
                tryGeminiOrOcr(blocks, fixedMealType, imageBase64, imageMimeType)
                return@launch
            }
            val proposal = result.proposal
            try {
                // Diagnostica onesta: la classificazione registrata
                // resta quella OCR reale dei blocchi; la proposta
                // qui nasce dal codice a barre, dichiarato nello stato.
                photoDiagnosticHook?.invoke(
                    ocrDiagnosticText(blocks, classifyPhotoBlocks(blocks).kind, System.currentTimeMillis()))
            } catch (_: Exception) { /* la diagnostica non deve mai rompere la chat */ }
            val registered = registerChatPhoto(photos, PhotoPhotoKind.LABEL, proposal, null)
            photos = registered.first
            stickyUnreadable = false
            pendingLabel = proposal
            pendingPackagingName = null
            if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
            lines = listOf(labelChatLine(proposal))
            parseStatus = result.statusText
            webResults = emptyList(); webResultsIndex = -1; webStatus = null
            _state.value = current()
        }
    }

    /**
     * Lotto 657 (LOTTO C): SECONDO LIVELLO foto — se la rotta
     * barcode non ha prodotto una proposta, e se Nicola ha salvato
     * la sua chiave Gemini nelle Impostazioni e l'immagine e'
     * disponibile, Gemini legge la foto (uscita strutturata per
     * 100 g, proposta «letta da Gemini» come le altre fonti).
     * Chiave assente, fetcher non collegato, immagine assente,
     * rete muta, rifiuto o valori inutilizzabili: si scende
     * all'OCR integrato SENZA blocchi (analyzePhotoOcr invariato).
     */
    private fun tryGeminiOrOcr(blocks: List<String>, fixedMealType: String?,
                               imageBase64: String?, imageMimeType: String?) {
        val fetcher = geminiFetcher
        val key = normalizeGeminiKey(geminiKeyProvider())
        val requestJson = buildGeminiRequestJson(imageBase64, imageMimeType)
        if (fetcher == null || key == null || requestJson == null) {
            analyzePhotoOcr(blocks, fixedMealType)
            return
        }
        viewModelScope.launch {
            val startedMs = System.currentTimeMillis()
            val outcome = try { fetcher.generateJson(key, requestJson, GEMINI_VISION_MODEL) }
                catch (e: Exception) { GeminiHttpOutcome(null, null, false) }
            val result = parseGeminiResponse(outcome.body)
            recordGemini(GeminiDiagnostic("vision", result.status.name, outcome.httpCode,
                System.currentTimeMillis() - startedMs, GEMINI_VISION_MODEL, 1))
            if (result.status != GeminiVisionStatus.FOUND || result.proposal == null) {
                analyzePhotoOcr(blocks, fixedMealType)
                return@launch
            }
            val proposal = result.proposal
            try {
                photoDiagnosticHook?.invoke(
                    ocrDiagnosticText(blocks, classifyPhotoBlocks(blocks).kind, System.currentTimeMillis()))
            } catch (_: Exception) { /* la diagnostica non deve mai rompere la chat */ }
            val registered = registerChatPhoto(photos, PhotoPhotoKind.LABEL, proposal, null)
            photos = registered.first
            stickyUnreadable = false
            pendingLabel = proposal
            pendingPackagingName = null
            if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
            lines = listOf(labelChatLine(proposal))
            parseStatus = result.statusText
            webResults = emptyList(); webResultsIndex = -1; webStatus = null
            _state.value = current()
        }
    }

    private fun analyzePhotoOcr(blocks: List<String>, fixedMealType: String? = null) {
        val cls = classifyPhotoBlocks(blocks)
        // Lotto 617 (E4-bis): canale dati Diagnostica — righe grezze
        // e classificazione di OGNI foto, prima di qualsiasi esito.
        try {
            photoDiagnosticHook?.invoke(ocrDiagnosticText(blocks, cls.kind, System.currentTimeMillis()))
        } catch (_: Exception) { /* la diagnostica non deve mai rompere la chat */ }
        // Lotto 619 (E4-ter): la foto diventa un oggetto numerato e
        // DICHIARATO in chat («Foto N caricata: …»), richiamabile
        // dai messaggi successivi per numero o per riferimento.
        val registered = registerChatPhoto(photos, cls.kind, cls.label, cls.packagingName)
        photos = registered.first
        if (cls.kind != PhotoPhotoKind.LABEL_UNREADABLE) stickyUnreadable = false
        when (cls.kind) {
            PhotoPhotoKind.LABEL -> {
                val base = cls.label!!
                val merged = LabelPhotoProposal(base.name ?: pendingPackagingName, base.nutrients)
                pendingLabel = merged
                pendingPackagingName = null
                if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                lines = listOf(labelChatLine(merged))
                parseStatus = merged.proposalText()
                webResults = emptyList(); webResultsIndex = -1; webStatus = null
                _state.value = current()
            }
            PhotoPhotoKind.PACKAGING -> {
                val name = cls.packagingName!!
                val pending = pendingLabel
                if (pending != null) {
                    // seconda foto = confezione: nome fuso nella proposta gia' aperta
                    val merged = LabelPhotoProposal(name, pending.nutrients)
                    pendingLabel = merged
                    lines = lines.map { if (it.labelPer100 != null) bindLabelLine(it, null, name) else it }
                    parseStatus = merged.proposalText()
                    _state.value = current()
                } else {
                    pendingPackagingName = name
                    parseStatus = "Nome letto dalla confezione: «$name». Ora fotografa la tabella nutrizionale."
                    _state.value = current()
                }
            }
            PhotoPhotoKind.LABEL_UNREADABLE -> {
                // Lotto 612 (E4): tabella intuita ma non letta ->
                // dichiarazione onesta, nessuna analisi generica.
                // Lotto 617: esito appiccicato, non cancellabile dal testo.
                stickyUnreadable = true
                if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                parseStatus = LABEL_UNREADABLE_TEXT
                _state.value = current()
            }
            PhotoPhotoKind.FREE_TEXT -> {
                // Lotto 631 (direttiva Nicola 2026-12-26 15:19):
                // foto senza tabella = STOP TOTALE — il testo grezzo
                // OCR non viene MAI analizzato come testo digitato
                // (sul campo il codice a barre e' diventato un
                // «alimento» con quantita' dai suoi numeri).
                if (cls.joinedText.isBlank()) {
                    parseStatus = "Nessun testo letto dalla foto: riprova con una foto piu' nitida o scrivi i cibi."
                } else {
                    parseStatus = PHOTO_NO_TABLE_STOP_TEXT
                }
                _state.value = current()
            }
        }
        // Lotto 650: la dichiarazione «Foto N caricata» NON si
        // antepone piu' allo stato: la schermata la rende gia' dagli
        // oggetti foto dello stato (chatPhotos/photoDeclarations,
        // lotti 619/633) — anteporla la stampava DUE volte (riga foto
        // + testa dello stato). Lo stato resta l'esito del solo ramo.
        _state.value = current()
    }

    fun analyze(text: String, fixedMealType: String? = null) {
        // Lotto 614 (E16, SPEC-06): «come ieri» — la copia del pasto di
        // ieri vince su ogni altra analisi: pasto dal testo o fissato
        // dalla Lista pasti; senza pasto, lo si chiede (mai indovinato);
        // ieri vuoto = dichiarato dalla logica pura, mai inventato.
        val comeIeri = detectComeIeri(text)
        if (comeIeri.isRequest) {
            val targetMeal = fixedMealType ?: comeIeri.mealType
            if (targetMeal == null) {
                mealType = null
                mealMissing = true
                lines = emptyList()
                parseStatus = "«Come ieri» per quale pasto? Dimmelo nel messaggio (es. «pranzo come ieri») o sceglilo prima: non lo indovino"
                _state.value = current()
                return
            }
            pendingLabel = null
            pendingPackagingName = null
            viewModelScope.launch {
                val yesterdayIso = LocalDate.now().minusDays(1).toString()
                val result = buildComeIeriLines(repository.diary(yesterdayIso).meals, targetMeal)
                mealType = targetMeal
                mealMissing = false
                lines = result.lines
                parseStatus = result.statusText
                webResults = emptyList()
                webResultsIndex = -1
                webStatus = null
                _state.value = current()
            }
            return
        }
        // Lotto 617 (E4-bis): se l'ultima foto era una tabella NON
        // letta, il testo successivo non cancella quell'esito: resta
        // la dichiarazione onesta finche' non arriva una nuova foto.
        if (stickyUnreadable) {
            if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
            parseStatus = LABEL_UNREADABLE_TEXT
            _state.value = current()
            return
        }
        // Lotto 619 (E4-ter): messaggio che richiama una FOTO della
        // sessione («200g della foto 1», «200g di questo» senza una
        // proposta aperta): si lega all'oggetto foto richiamato.
        // Se quella foto NON ha una tabella letta, dichiarazione
        // onesta e NESSUNA analisi generica del riferimento (terza
        // prova reale 891: «di questo» era diventato un alimento).
        if (pendingLabel == null) {
            val refDetection = detectMealInText(text)
            val refBinding = parseQuantityBinding(refDetection.cleanedText)
            val refPhoto = referencedChatPhoto(photos, text)
            if (refBinding != null && refBinding.name == null && refBinding.grams != null) {
                if (refPhoto != null && refPhoto.label != null) {
                    val proposal = refPhoto.label
                    pendingLabel = proposal
                    if (refDetection.mealType != null) { mealType = refDetection.mealType; mealMissing = false }
                    if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                    lines = listOf(bindLabelLine(labelChatLine(proposal), refBinding.grams, null))
                    parseStatus = "Quantità legata alla Foto ${refPhoto.number}: ${proposal.displayName} · " +
                        "${fmtDecIT(refBinding.grams)} g — salva il pasto quando vuoi."
                    _state.value = current()
                    return
                }
                if (refPhoto != null) {
                    if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                    // Lotto 650: rifiuto canonico UNICO (photoRefusalStatus):
                    // per una foto senza tabella resta lo stesso testo di
                    // stop gia' mostrato al caricamento, mai un secondo
                    // messaggio di binding (duplicazione vista sul campo
                    // 902, screenshot 16:23).
                    parseStatus = photoRefusalStatus(refPhoto) ?: parseStatus
                    _state.value = current()
                    return
                }
                if (photos.isEmpty()) {
                    parseStatus = "Hai scritto solo una quantita' con un riferimento («di questo») ma non c'e' nessuna foto caricata a cui legarla: " +
                        "carica prima la foto dell'etichetta oppure scrivi il nome del cibo."
                    _state.value = current()
                    return
                }
            }
        }
        // Lotto 585: con una proposta da etichetta aperta, un messaggio
        // di quantita' («200 grammi di questo») o quantita'+nome si LEGA
        // alla proposta invece di passare dall'analisi generica.
        val pending = pendingLabel
        if (pending != null && lines.any { it.labelPer100 != null }) {
            val detection = detectMealInText(text)
            val binding = parseQuantityBinding(detection.cleanedText)
            if (binding != null) {
                if (detection.mealType != null) { mealType = detection.mealType; mealMissing = false }
                if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                lines = lines.map { if (it.labelPer100 != null) bindLabelLine(it, binding.grams, binding.name) else it }
                val line = lines.first { it.labelPer100 != null }
                pendingLabel = LabelPhotoProposal(
                    if (line.labelHasRealName) line.requestedName else pending.name, pending.nutrients)
                parseStatus = "Quantità legata all'etichetta: ${line.requestedName} · " +
                    "${fmtDecIT(line.quantityG)} g — salva il pasto quando vuoi."
                _state.value = current()
                return
            }
            // Lotto 617 (E4-bis): proposta aperta ma messaggio non
            // legabile: la proposta NON viene cancellata dall'analisi
            // generica; si dichiara cosa serve per legarla.
            parseStatus = "Proposta etichetta ancora aperta: dimmi la quantita' (es. «200 grammi di questo») " +
                "o quantita' e nome del prodotto. La proposta resta qui, non la cancello."
            _state.value = current()
            return
        }
        // Lotto 667 (richiesta di Nicola 2026-12-27: Gemini anche
        // sulla chat TESTO): con chiave presente il testo libero va
        // a Gemini per l'interpretazione (lotto 666).
        // Lotto 747 (E48, direttiva di Nicola 2026-12-27 17:23
        // «solo Gemini»): senza Gemini NON si scende piu'
        // all'analisi locale come analisi visibile: stato onesto
        // pubblicato sempre (mai invio muto, lezione E27).
        if (tryGeminiText(text, fixedMealType)) return
        if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
        lines = emptyList()
        webResults = emptyList()
        webResultsIndex = -1
        webStatus = null
        parseStatus = geminiUnavailableText()
        _state.value = current()
    }

    /**
     * Lotto 667: tentativo Gemini sul testo. Ritorna true se la
     * chiamata e' partita (l'esito arriva in coroutine: voci
     * trovate -> proposta ancorata al catalogo; qualsiasi altro
     * esito -> stato onesto geminiFailedText, lotto 747/E48).
     * Chiave assente/non valida, fetcher non collegato o testo
     * vuoto: false subito, e analyze() pubblica lo stato onesto
     * «Gemini non disponibile» (nessuna analisi locale visibile).
     */
    private fun tryGeminiText(text: String, fixedMealType: String?): Boolean {
        val fetcher = geminiFetcher
        val key = normalizeGeminiKey(geminiKeyProvider())
        val requestJson = buildGeminiTextRequestJson(text)
        if (fetcher == null || key == null || requestJson == null) return false
        // Lotto 685 (E27, «Inserito e non preso» sulla 938): lo
        // stato di ATTESA si pubblica SUBITO, prima della rete.
        parseStatus = geminiAnalyzingText()
        _state.value = current()
        viewModelScope.launch {
            try {
                // Lotto 766+767 (E49): modello lite fissato; UN retry
                // automatico solo su esiti ritentabili (timeout/rete/
                // 5xx, mai 4xx — policy geminiRetryable); ogni esito
                // viene registrato in Diagnostica (solo metadati).
                val startedMs = System.currentTimeMillis()
                var attempts = 0
                var outcome: GeminiHttpOutcome
                while (true) {
                    attempts++
                    outcome = try { fetcher.generateJson(key, requestJson, GEMINI_TEXT_MODEL) }
                        catch (e: Exception) { GeminiHttpOutcome(null, null, false) }
                    if (attempts >= GEMINI_MAX_ATTEMPTS ||
                        !geminiRetryable(outcome.httpCode, outcome.timedOut, outcome.body == null)) break
                }
                val result = parseGeminiTextResponse(outcome.body, outcome.httpCode, outcome.timedOut)
                recordGemini(GeminiDiagnostic("text", result.status.name, outcome.httpCode,
                    System.currentTimeMillis() - startedMs, GEMINI_TEXT_MODEL, attempts))
                if (result.status != GeminiTextStatus.FOUND) {
                    // Lotto 747 (E48) + 767 (E49-b): nessun ripiego
                    // locale visibile; stato DISTINTO per causa,
                    // NO_ITEMS col suo testo, «Riprova» disponibile.
                    if (fixedMealType != null) { mealType = fixedMealType; mealMissing = false }
                    lastGeminiText = text; lastGeminiMeal = fixedMealType
                    geminiRetryAvailable = result.status != GeminiTextStatus.NO_ITEMS
                    parseStatus = if (result.status == GeminiTextStatus.NO_ITEMS) geminiNoItemsText()
                        else geminiFailureText(result.status)
                    _state.value = current()
                    return@launch
                }
                geminiRetryAvailable = false
                val applied = applyGeminiTextItems(result.items, catalog)
                val detected = fixedMealType ?: detectMealInText(text).mealType
                mealType = detected
                mealMissing = detected == null
                lines = applied.lines
                parseStatus = applied.statusText + when {
                    fixedMealType != null -> " · pasto: " + mealTypeLabel(fixedMealType)
                    detected != null -> " · pasto riconosciuto: " + mealTypeLabel(detected)
                    else -> " · per quale pasto e'? Dimmelo nel messaggio (es. «pranzo …») o sceglilo prima di salvare: non lo indovino"
                }
                webResults = emptyList()
                webResultsIndex = -1
                webStatus = null
                _state.value = current()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Lotto 747 (E48): stato onesto, mai invio perso.
                lastGeminiText = text; lastGeminiMeal = fixedMealType
                geminiRetryAvailable = true
                parseStatus = geminiFailedText()
                _state.value = current()
            }
        }
        return true
    }

    private fun analyzeLocal(text: String, fixedMealType: String?) {
        // Passo 484: il pasto si riconosce dal testo («postworkout 50g
        // farina avena») o e' fissato dalla Lista pasti; se manca, va
        // chiesto esplicitamente, mai indovinato.
        val mealParse = parseFoodChatWithMeal(text, catalog, fixedMealType)
        val parse = mealParse.parse
        mealType = mealParse.mealType
        mealMissing = mealParse.mealMissing
        lines = parse.lines
        parseStatus = mealParse.statusText
        webResults = emptyList()
        webResultsIndex = -1
        webStatus = null
        _state.value = current(parse.statusText)
        // Passo 473: un cibo NON nel database integrato/storico fa
        // partire SUBITO la ricerca su Open Food Facts (prima era un
        // pulsante secondario poco visibile, percepito come «ricerca
        // non attiva»): la prima riga non trovata parte in automatico,
        // le altre col tocco evidente nella riga.
        val firstMissing = lines.indexOfFirst { !it.found && !it.ready }
        if (firstMissing >= 0) searchWeb(firstMissing)
    }

    /**
     * Lotto 633 (direttiva di Nicola del 2026-12-26 15:19): elimina
     * una foto dalla chat. Se era la foto della proposta etichetta
     * aperta (e nessun'altra foto la sostiene), la proposta e le sue
     * righe si chiudono; se era la confezione in attesa, il nome in
     * attesa si azzera; se era l'ultima tabella non letta, l'esito
     * appiccicato si libera. Le altre foto restano, numeri invariati.
     */
    fun removePhoto(number: Int) {
        val (rest, removed) = removeChatPhoto(photos, number)
        if (removed == null) return
        photos = rest
        if (removed.kind == PhotoPhotoKind.LABEL && pendingLabel != null &&
            photos.none { it.label?.nutrients == removed.label?.nutrients }
        ) {
            pendingLabel = null
            lines = lines.filter { it.labelPer100 == null }
        }
        if (removed.kind == PhotoPhotoKind.PACKAGING &&
            pendingPackagingName == removed.packagingName &&
            photos.none { it.packagingName == removed.packagingName }
        ) {
            pendingPackagingName = null
        }
        if (removed.kind == PhotoPhotoKind.LABEL_UNREADABLE &&
            photos.none { it.kind == PhotoPhotoKind.LABEL_UNREADABLE }
        ) {
            stickyUnreadable = false
        }
        parseStatus = "Foto ${removed.number} eliminata dalla chat."
        _state.value = current()
    }

    fun setQuantity(index: Int, quantityG: Double?) {
        if (index !in lines.indices) return
        lines = lines.mapIndexed { i, l -> if (i == index) withQuantity(l, quantityG) else l }
        _state.value = current()
    }

    fun setManualValues(index: Int, kcal: Double?, protein: Double?, carbs: Double?, fat: Double?) {
        if (index !in lines.indices) return
        val line = lines[index]
        val per = manualPer100Food(line.requestedName, kcal, protein, carbs, fat)
        if (per == null) {
            _state.value = current("Valori non validi per «${line.requestedName}»: servono almeno le kcal per 100 g (>= 0)")
            return
        }
        // Lotto 810 (E71 + T6-16): su una riga con proposta Gemini i
        // valori corretti a mano SOSTITUISCONO la stima e la
        // provenienza diventa MANUALE («inserito a mano») — prima
        // restavano etichettati «stima Gemini» (provenienza falsa).
        if (line.geminiPer100 != null && line.matched == null) {
            lines = lines.mapIndexed { i, l ->
                if (i == index) withManualValues(l.copy(geminiPer100 = null), per) else l }
            _state.value = current("Valori corretti da te per «${line.requestedName}»: sono tuoi, non una stima Gemini")
            return
        }
        lines = lines.mapIndexed { i, l -> if (i == index) withManualValues(l, per) else l }
        _state.value = current("Valori salvati per «${line.requestedName}»: entrera' nel pasto e nel database alimenti")
    }

    /**
     * Lotto 810 (E71, direttiva di Nicola 2026-12-28 06:24): TAP su
     * una riga della lista = la riga entra SUBITO nel pasto (stesso
     * percorso di salvataggio di [confirm], limitato a quella riga:
     * id deterministico, newFoods con la spunta database della riga).
     * Riga senza valori o pasto non valido = messaggio esplicito,
     * nessun salvataggio silenzioso. Le altre righe restano proposte.
     */
    fun confirmLine(index: Int, mealType: String) {
        if (index !in lines.indices) return
        val line = lines[index]
        val today = LocalDate.now().toString()
        val single = listOf(line)
        val result = buildChatMeal(chatMealCommitId(today, mealType, single), today, mealType, single)
        if (result.meal == null) {
            parseStatus = result.statusText
            _state.value = current()
            return
        }
        viewModelScope.launch {
            try {
                repository.saveMeal(result.meal)
                if (result.newFoods.isNotEmpty()) {
                    chatFoods = mergeChatFoods(chatFoods, result.newFoods)
                    store.writeRaw(serializeChatFoods(chatFoods))
                    rebuildCatalog()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                parseStatus = commitSaveFailureText(e.message ?: e.javaClass.simpleName)
                _state.value = current()
                return@launch
            }
            lines = lines.filterIndexed { i, _ -> i != index }
            parseStatus = null
            _state.value = current("«${line.requestedName}» inserito nel pasto · ${result.statusText}")
            onMealSaved()
        }
    }

    /** Residuo E64: la spunta di conferma NON e' piu' resa in facciata (lotto 810/E71); funzione conservata per il cablaggio esistente. */
    fun toggleGeminiConfirm(index: Int) {
        if (index !in lines.indices) return
        lines = lines.mapIndexed { i, l -> if (i == index) l.copy(geminiConfirmed = !l.geminiConfirmed) else l }
        _state.value = current()
    }

    fun removeLine(index: Int) {
        if (index !in lines.indices) return
        lines = lines.filterIndexed { i, _ -> i != index }
        _state.value = current()
    }

    /** Lotto 816 (E74, T6-21): rimuove una voce dal catalogo personale e persiste subito. */
    fun removePersonalFood(name: String) {
        val updated = removeChatFood(chatFoods, name)
        if (updated == chatFoods) return
        chatFoods = updated
        store.writeRaw(serializeChatFoods(chatFoods))
        viewModelScope.launch { rebuildCatalog(); _state.value = current("«$name» rimosso dal tuo catalogo") }
    }

    /** Lotto 816 (E74, T6-21): corregge i valori per 100 g di una voce del catalogo personale e persiste subito. */
    fun updatePersonalFood(name: String, kcal: Double?, proteinG: Double?, carbohydrateG: Double?, fatG: Double?) {
        if (kcal == null || kcal < 0.0) return
        val corrected = FoodItemRecord(name, 100.0, "g", kcal, proteinG, carbohydrateG, fatG, null, null)
        val updated = updateChatFood(chatFoods, name, corrected)
        if (updated == chatFoods) return
        chatFoods = updated
        store.writeRaw(serializeChatFoods(chatFoods))
        viewModelScope.launch { rebuildCatalog(); _state.value = current("Valori di «$name» corretti nel tuo catalogo") }
    }

    /** Lotto 748 (E48-b): spunta «salva nel database» sulla riga. */
    fun toggleSaveToDb(index: Int) {
        if (index !in lines.indices) return
        lines = lines.mapIndexed { i, l -> if (i == index) l.copy(saveToDb = !l.saveToDb) else l }
        _state.value = current()
    }

    /**
     * Ricerca di riserva in rete per una riga non trovata: la prima
     * proposta Open Food Facts diventa proposta IN ATTESA di conferma
     * (mai applicata da sola). Fetcher assente o rete muta = dichiarato,
     * resta l'inserimento a mano.
     */
    fun searchWeb(index: Int) {
        if (index !in lines.indices || webSearchingIndex >= 0) return
        val line = lines[index]
        if (line.found || line.ready) return
        val fetcher = webFetcher
        if (fetcher == null) {
            _state.value = current("Ricerca in rete non collegata in questa build: inserisci i valori a mano per «${line.requestedName}»")
            return
        }
        webSearchingIndex = index
        _state.value = current()
        viewModelScope.launch {
            val json = try { fetcher.searchJson(line.requestedName) } catch (e: Exception) { null }
            val result = parseOpenFoodFacts(json, line.requestedName)
            webSearchingIndex = -1
            webStatus = result.status
            if (result.proposals.isEmpty()) {
                webResults = emptyList()
                webResultsIndex = -1
                _state.value = current(result.statusText)
            } else {
                // Passo 473: LISTA di risultati reali selezionabili
                // (nome/marca, kcal e macro per 100 g), ordinati per
                // completezza+pertinenza dal parser; Nicola sceglie
                // quale applicare alla quantita' gia' scritta.
                webResults = result.proposals
                webResultsIndex = index
                _state.value = current(result.statusText +
                    " · ${result.proposals.size} risultati sotto la riga: tocca quello giusto per applicarlo")
            }
        }
    }

    /** Scelta di un risultato dalla lista OFF: diventa proposta in attesa di conferma sulla riga. */
    fun selectWebProposal(lineIndex: Int, proposalIndex: Int) {
        if (lineIndex !in lines.indices || proposalIndex !in webResults.indices) return
        if (webResultsIndex != lineIndex) return
        val proposal = webResults[proposalIndex]
        lines = lines.mapIndexed { i, l -> if (i == lineIndex) withWebProposal(l, proposal) else l }
        webResults = emptyList()
        webResultsIndex = -1
        _state.value = current("Scelto «${proposal.foodName}» per la riga: confermala per usarla con la quantita' gia' scritta")
    }

    /** Conferma esplicita della proposta web: da qui il cibo entra in pasto e database locale. */
    fun confirmWeb(index: Int) {
        if (index !in lines.indices) return
        val name = lines[index].requestedName
        lines = lines.mapIndexed { i, l -> if (i == index) confirmWebProposal(l) else l }
        _state.value = current("Valori Open Food Facts confermati per «$name»: entrera' nel pasto e nel database alimenti")
    }

    fun rejectWeb(index: Int) {
        if (index !in lines.indices) return
        val name = lines[index].requestedName
        lines = lines.mapIndexed { i, l -> if (i == index) rejectWebProposal(l) else l }
        _state.value = current("Proposta Open Food Facts rifiutata per «$name»: nessun valore usato")
    }

    /** Conferma: salva il pasto nel diario di oggi e i nuovi alimenti nel database locale. */
    fun confirm(mealType: String) {
        // Lotto 669 (RILIEVO SESSIONE 1, 2026-12-27, build 927: «Salva»
        // senza effetto e senza messaggi): OGNI esito del commit e'
        // visibile in chat. (a) id DETERMINISTICO dal contenuto
        // (chatMealCommitId): la persistenza e' un upsert, un nuovo
        // «Salva» dopo un fallimento a meta' strada riscrive lo stesso
        // pasto invece di duplicarlo. (b) il fallimento del commit va
        // in parseStatus — PRIMO messaggio della conversazione — non
        // piu' solo nella coda savedMessage (composizione 656).
        // (c) la persistenza sta dentro try/catch: prima un'eccezione
        // di saveMeal/writeRaw/onMealSaved uccideva la coroutine
        // PRIMA dell'aggiornamento di stato — nessun salvataggio,
        // nessun messaggio, proposta invariata: la firma del rilievo.
        val today = LocalDate.now().toString()
        val result = buildChatMeal(chatMealCommitId(today, mealType, lines), today, mealType, lines)
        if (result.meal == null) {
            parseStatus = result.statusText
            _state.value = current()
            return
        }
        viewModelScope.launch {
            try {
                repository.saveMeal(result.meal)
                if (result.newFoods.isNotEmpty()) {
                    chatFoods = mergeChatFoods(chatFoods, result.newFoods)
                    store.writeRaw(serializeChatFoods(chatFoods))
                    rebuildCatalog()
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // Proposta e righe restano intatte: Nicola vede il
                // fallimento e puo' riprovare dallo stesso stato.
                parseStatus = commitSaveFailureText(e.message ?: e.javaClass.simpleName)
                _state.value = current()
                return@launch
            }
            lines = emptyList()
            parseStatus = null
            pendingLabel = null
            pendingPackagingName = null
            stickyUnreadable = false
            photos = emptyList()
            _state.value = current(result.statusText)
            onMealSaved()
        }
    }
}
