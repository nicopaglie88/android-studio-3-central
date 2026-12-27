package it.evoluzione.evo4.ui.foodchat

/**
 * INSTRADAMENTO INGRESSI CHAT ALIMENTI (passo 485, correzioni da
 * collaudo 802 di Nicola del 2026-12-24).
 *
 * DIAGNOSI del guasto (verificata nel codice): nella card chat gli
 * ingressi «Fotocamera» e «Foto / screen» NON lanciavano nulla al
 * primo tap — selezionavano solo uno stato (inputSource) e mostravano
 * un secondo testo da toccare (conferma intermedia); quel secondo tap
 * navigava alla schermata OCR generica delle schede allenamento, che
 * non ha nessun intent di cattura fotocamera (solo il selettore
 * galleria) e il cui testo OCR finiva nella revisione esercizi, MAI
 * nella chat alimenti. Risultato sul campo: «mi dice lettura dati in
 * locale ma non si apre» (nessuna fotocamera, nessuna galleria).
 *
 * REGOLA (Nicola): UN TAP = L'AZIONE PARTE. Ogni ingresso mappa su
 * UNA azione immediata, con ZERO passaggi intermedi:
 *  - fotocamera -> cattura foto di sistema;
 *  - foto/screen -> selettore immagini di sistema;
 *  - microfono -> dettatura vocale di sistema (italiano);
 *  - barcode -> scanner codice a barre;
 *  - testo -> nessuna azione (si scrive nel campo).
 * Il testo letto via OCR entra AUTOMATICAMENTE nell'analisi della
 * chat (stesso percorso del testo scritto); il testo dettato va nel
 * campo, modificabile prima di «Analizza». Se uno strumento non e'
 * disponibile sul dispositivo, la chat lo dichiara in modo onesto:
 * mai un pulsante che sembra funzionare e non fa nulla.
 * Nessuna API Android in questo file: logica pura, provata su host.
 */

enum class ChatInputAction {
    CAMERA_CAPTURE,
    PHOTO_PICKER,
    SPEECH_RECOGNITION,
    BARCODE_SCAN,
    NONE,
}

/** Azione immediata per il tap su un ingresso. Mai passaggi intermedi. */
fun chatInputActionFor(source: String): ChatInputAction = when (source.trim().lowercase()) {
    "fotocamera", "camera" -> ChatInputAction.CAMERA_CAPTURE
    "foto", "foto / screen", "foto/screen", "screen", "galleria" -> ChatInputAction.PHOTO_PICKER
    "microfono", "dettatura", "voce" -> ChatInputAction.SPEECH_RECOGNITION
    "barcode", "codice a barre" -> ChatInputAction.BARCODE_SCAN
    else -> ChatInputAction.NONE
}

/** Passaggi intermedi tra il tap e l'apertura dello strumento: sempre 0. */
fun chatInputIntermediateSteps(source: String): Int =
    if (chatInputActionFor(source) == ChatInputAction.NONE) 0 else 0

/**
 * Testo OCR -> testo della chat: i blocchi letti diventano UN testo
 * unico (righe non vuote unite da spazio), pronto per l'analisi
 * pasto/alimenti/quantita'. Blocchi vuoti -> testo vuoto: la chat
 * dichiara «nessun testo letto», non analizza il nulla.
 */
fun ocrBlocksToChatText(blocks: List<String>): String =
    blocks.flatMap { it.split("\n") }.map { it.trim() }.filter { it.isNotEmpty() }
        .joinToString(" ")

/**
 * Esito onesto da mostrare in chat dopo una lettura OCR.
 * Lotto 585: il testo OCR GREZZO non si stampa MAI in chat (Nicola:
 * «parole che non avevano senso») — si dichiara solo che la foto e'
 * stata letta; la proposta pulita arriva dall'analisi.
 */
fun ocrChatStatusText(blocks: List<String>): String {
    val text = ocrBlocksToChatText(blocks)
    return if (text.isBlank()) {
        "Nessun testo letto dalla foto: riprova con una foto piu' nitida o scrivi i cibi."
    } else {
        "Foto letta e analizzata."
    }
}

/**
 * Passo 487 (Nicola, collaudo 806): i tre ingressi della card chat
 * sono ICONE SENZA SCRITTE — fotocamera, immagine/galleria, microfono
 * (icone Material standard). Il nome della funzione resta SOLO come
 * descrizione accessibile (contentDescription); l'area di tocco e'
 * almeno 48dp; il comportamento resta quello del passo 485 (un tap =
 * l'azione parte). «Analizza» NON e' un ingresso: resta una scritta.
 */
data class ChatInputIconSpec(
    val source: String,
    val iconName: String,
    val contentDescription: String,
    val action: ChatInputAction,
    val touchTargetDp: Int,
    val showsTextLabel: Boolean,
)

/** Mappa ingressi -> icone, nell'ordine mostrato nella card. */
val CHAT_INPUT_ICON_SPECS: List<ChatInputIconSpec> = listOf(
    ChatInputIconSpec("fotocamera", "PhotoCamera", "Fotocamera",
        ChatInputAction.CAMERA_CAPTURE, 48, false),
    ChatInputIconSpec("foto / screen", "Image", "Foto / screen",
        ChatInputAction.PHOTO_PICKER, 48, false),
    ChatInputIconSpec("microfono", "Mic", "Microfono",
        ChatInputAction.SPEECH_RECOGNITION, 48, false),
)

/** «Analizza» resta una scritta: e' l'azione di conferma, non un ingresso. */
const val CHAT_ANALYZE_LABEL = "Analizza"

/**
 * Passo 489 (Nicola, collaudo 807 del 2026-12-24: «Il tasto analizza
 * centrale» + «In grassetto»): la scritta «Analizza» sta CENTRATA
 * orizzontalmente nella card e in GRASSETTO; resta un'azione testuale
 * di conferma (non un'icona) e vale per entrambe le chat che
 * condividono la card (opzione 1 e pasto fissato dell'opzione 2).
 */
data class ChatAnalyzeSpec(
    val label: String,
    val centered: Boolean,
    val bold: Boolean,
    val isTextAction: Boolean,
)

val CHAT_ANALYZE_SPEC = ChatAnalyzeSpec(
    label = CHAT_ANALYZE_LABEL,
    centered = true,
    bold = true,
    isTextAction = true,
)

/**
 * Lotto 656 (difetto di campo su 918, screenshot 2026-12-26 18:52):
 * il rifiuto foto compariva ANCORA due volte nel corpo analisi.
 * Causa provata a livello di COMPOSIZIONE (il check 650 modellava
 * il solo binding): il ViewModel pubblicava lo stato con
 * current(parseStatus), che copia lo stesso testo ANCHE in
 * savedMessage, e la schermata rende entrambi i campi -> il testo
 * esce due volte. Qui la composizione che la schermata usa davvero:
 * i testi di stato resi nel corpo sono DISTINTI e nell'ordine —
 * un testo identico compare UNA volta sola, qualunque campo lo
 * porti. Il check di campo (RefusalDedupe656Check) conta le
 * occorrenze su QUESTA composizione col testo esatto dello
 * screenshot, non su un modello del binding.
 */
fun chatRenderedStatusTexts(parseStatus: String?, savedMessage: String?): List<String> =
    listOfNotNull(parseStatus, savedMessage)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()

/** Primo risultato utile della dettatura vocale, o null se vuoto. */
fun speechResultText(results: List<String>): String? =
    results.map { it.trim() }.firstOrNull { it.isNotEmpty() }

/** Dichiarazione onesta quando la dettatura non e' disponibile sul dispositivo. */
const val SPEECH_UNAVAILABLE_TEXT =
    "Dettatura vocale non disponibile su questo dispositivo: scrivi i cibi nel campo."

/** Dichiarazione onesta quando la dettatura non ha riconosciuto parole. */
const val SPEECH_EMPTY_TEXT =
    "Non ho riconosciuto parole dalla dettatura: riprova o scrivi i cibi nel campo."

/**
 * Lotto 664 (correzioni di Nicola sulla 926, 2026-12-26 23:23):
 * il blocco «Database e fonti» sta CHIUSO di default e FUORI dal
 * percorso di inserimento: nel pannello/chat non compaiono ne' il
 * muro di spiegazioni ne' la riga tecnica di sincronizzazione.
 * Le righe esistono SOLO se Nicola apre apposta la sua voce, e la
 * voce sta in fondo alla card, dopo il percorso di inserimento.
 */
const val SOURCES_PANEL_DEFAULT_OPEN = false

/** Righe del pannello fonti: vuote finche' la voce non e' aperta apposta. */
fun sourcesPanelLines(expanded: Boolean, historySyncText: String?): List<String> =
    if (!expanded) emptyList()
    else CHAT_SOURCES_PANEL_LINES + listOfNotNull(historySyncText?.takeIf { it.isNotBlank() })

/** Un messaggio della conversazione chat: di Nicola o dell'assistente. */
data class ChatConversationMessage(val fromUser: Boolean, val text: String)

/**
 * Lotto 665 (correzioni di Nicola sulla 926, 2026-12-26 23:23):
 * CHAT ALIMENTI RIPRISTINATA — la superficie di inserimento torna
 * conversazionale com'era prima della 924: le foto caricate sono
 * messaggi DI NICOLA, gli esiti dell'analisi sono messaggi
 * dell'ASSISTENTE, nell'ordine della conversazione. Le proposte
 * (righe alimento) e il salvataggio stanno in mezzo, resi dalla
 * schermata come messaggi dell'assistente; il messaggio di
 * salvataggio (secondo testo di stato distinto) chiude la
 * conversazione. Il campo di scrittura sta IN FONDO, come in una
 * chat: si scrive dopo aver letto la conversazione.
 */
fun chatConversationMessages(
    photoDeclarations: List<String>,
    statusTexts: List<String>,
): List<ChatConversationMessage> =
    photoDeclarations.map { ChatConversationMessage(fromUser = true, text = it) } +
        listOfNotNull(statusTexts.firstOrNull()).map {
            ChatConversationMessage(fromUser = false, text = it)
        }

/** Messaggio di salvataggio in coda alla conversazione, se distinto dall'esito analisi. */
fun chatSavedMessage(statusTexts: List<String>): String? = statusTexts.getOrNull(1)

// ---- Lotto 672 (E21, Nicola 2026-12-27 05:20): RIQUADRO DI SCRITTURA
// STILE Muse — pillola con «+», campo che cresce, microfono, freccia
// di invio; «Analizza» ASSORBITO dall'invio (dichiarato in consegna).

/** Il riquadro cresce con le righe fino a questo massimo; oltre, il
 *  testo scorre DENTRO il riquadro (mai crescita infinita). */
const val CHAT_INPUT_MAX_LINES = 5

/** Segnaposto del campo (lotto 787, E59/quadro C.10): CORTO, su una riga
 *  sola — quello lungo («Cibi, es. 200g yogurt») andava a capo e gonfiava
 *  la pillola vuota (~194 px a vista, chat 4). */
const val CHAT_INPUT_PLACEHOLDER = "Scrivi i cibi…"

/** La freccia di invio si attiva (e si colora) SOLO con contenuto:
 *  testo non vuoto oppure almeno una foto in anteprima. */
fun chatSendEnabled(text: String, pendingPhotoCount: Int): Boolean =
    text.isNotBlank() || pendingPhotoCount > 0

/** Voci sotto il «+»: i tre ingressi conservati (fotocamera, galleria,
 *  codice a barre) — si spostano, non spariscono. */
val CHAT_PLUS_MENU: List<Pair<String, ChatInputAction>> = listOf(
    "Fotocamera" to ChatInputAction.CAMERA_CAPTURE,
    "Galleria" to ChatInputAction.PHOTO_PICKER,
    "Codice a barre" to ChatInputAction.BARCODE_SCAN,
)

/** Etichetta dell'anteprima rimovibile di una foto in attesa di invio. */
fun pendingPhotoLabel(index: Int): String = "Foto ${index + 1} in attesa"

/** Rimozione di un'anteprima: indice fuori range = nessuna rimozione. */
fun removePendingPhoto(photos: List<String>, index: Int): List<String> =
    if (index in photos.indices) photos.filterIndexed { i, _ -> i != index } else photos
