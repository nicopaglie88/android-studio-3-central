package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients
import it.evoluzione.evo4.ui.ocrlabel.isPlausibleNameLine
import it.evoluzione.evo4.ui.ocrlabel.labelEnergyIncoherence
import it.evoluzione.evo4.ui.ocrlabel.parseLabelLines

/**
 * FOTO ETICHETTA NUTRIZIONALE NELLA CHAT ALIMENTI (lotto 585, Nicola
 * 2026-12-25 15:39, dal collaudo reale).
 *
 * GUASTO: il percorso foto appiattiva TUTTO il testo OCR in una
 * stringa, la stampa in chat («Testo letto dalla foto e analizzato:
 * ...») e la passa all'analisi testuale generica: parole senza senso
 * e proposte inutili.
 *
 * REGOLA (dettata da Nicola):
 *  1. la foto si legge PRIMA come TABELLA NUTRIZIONALE riusando
 *     OcrLabelLogic (valori per 100 g): se la tabella c'e', la chat
 *     mostra SOLO la proposta pulita — mai il testo OCR grezzo, mai
 *     l'analisi generica su quel testo;
 *  2. la QUANTITA' arriva a parte («200 grammi di questo») e si lega
 *     alla proposta da etichetta: la voce entra nel Diario SENZA
 *     bisogno del nome (nome provvisorio «Da etichetta»);
 *  3. se Nicola scrive anche il nome, il prodotto (nome + valori)
 *     si salva nel database privato; senza nome la voce entra nel
 *     Diario ma NON nel database (nel percorso chat la regola di
 *     rifiuto senza nome di OcrLabelLogic NON vale);
 *  4. DUE FOTO = UN PRODOTTO: confezione (nome) + tabella (valori)
 *     nella stessa chat si fondono in un unico prodotto;
 *  5. foto SENZA tabella (piatto, testo libero): resta l'analisi
 *     testuale, ma il testo OCR grezzo non si stampa in chat.
 * Logica pura, nessuna API Android.
 */

/** Nome provvisorio di una voce da etichetta senza nome dichiarato. */
const val LABEL_PLACEHOLDER_NAME = "Da etichetta"

/** Proposta pulita da tabella nutrizionale: valori per 100 g + nome se letto/dichiarato. */
data class LabelPhotoProposal(
    val name: String?,
    val nutrients: LabelNutrients,
) {
    val hasRealName: Boolean get() = !name.isNullOrBlank()
    val displayName: String get() = name?.trim()?.takeIf { it.isNotEmpty() } ?: LABEL_PLACEHOLDER_NAME

    /** Valori per 100 g come voce di catalogo (kcal/proteine/carboidrati/grassi/fibre). */
    fun toPer100(): FoodItemRecord = FoodItemRecord(
        foodName = displayName,
        quantity = 100.0, quantityUnit = "g",
        caloriesKcal = nutrients.kcalPer100,
        proteinG = nutrients.proteinG,
        carbohydrateG = nutrients.carbsG,
        fatG = nutrients.fatG,
        fiberG = nutrients.fiberG,
        brand = null,
    )

    /** Testo pulito della proposta: SOLO i valori, mai il testo OCR grezzo. */
    fun proposalText(): String {
        val n = nutrients
        val parts = mutableListOf<String>()
        n.kcalPer100?.let { parts += "${fmtDecIT(it)} kcal" }
        n.proteinG?.let { parts += "P ${fmtDecIT(it)} g" }
        n.carbsG?.let { parts += "C ${fmtDecIT(it)} g" }
        n.fatG?.let { parts += "G ${fmtDecIT(it)} g" }
        n.sugarsG?.let { parts += "zuccheri ${fmtDecIT(it)} g" }
        n.fiberG?.let { parts += "fibre ${fmtDecIT(it)} g" }
        n.saltG?.let { parts += "sale ${fmtDecIT(it)} g" }
        return "Etichetta nutrizionale — $displayName: ${parts.joinToString(" · ")} per 100 g. " +
            "Scrivi la Quantità (es. «200 grammi di questo») per aggiungerla al pasto."
    }
}

enum class PhotoPhotoKind { LABEL, PACKAGING, FREE_TEXT, LABEL_UNREADABLE }

data class PhotoClassification(
    val kind: PhotoPhotoKind,
    /** Proposta da tabella; non null solo per LABEL. */
    val label: LabelPhotoProposal?,
    /** Nome letto da una foto confezione; non null solo per PACKAGING. */
    val packagingName: String?,
    /** Testo unito per l'analisi testuale (solo FREE_TEXT). */
    val joinedText: String,
)

private val NUTRIENT_WORDS = listOf(
    "energia", "energy", "kcal", "proteine", "protein", "carboidrati", "carbohydrate",
    "grassi", "fat", "zuccheri", "sugars", "fibre", "fiber", "sale", "salt", "sodio",
    "sodium", "porzione", "valori nutrizionali", "nutrition",
    // Lotto 612 (E4): tedesco — le etichette di Nicola sono spesso DE/IT.
    "brennwert", "energie", "fett", "gesättigte", "kohlenhydrate", "zucker",
    "eiweiß", "eiweiss", "salz", "ballaststoffe", "natrium", "nährwert",
)

/** Testo onesto quando una foto sembra una tabella ma non si legge (lotto 612). */
const val LABEL_UNREADABLE_TEXT =
    "Tabella nutrizionale non letta: riprova con una foto più dritta e vicina alla tabella. " +
        "Non uso analisi generica su una tabella che non ho letto."

/**
 * Lotto 612: una foto «sembra una tabella» se contiene almeno 2 parole
 * nutriente DISTINTE (IT/EN/DE) e almeno un numero. Serve a dichiarare
 * il fallimento invece di cadere nell'analisi generica silenziosa.
 */
fun looksLikeLabelTable(lines: List<String>): Boolean {
    val joined = lines.joinToString(" ").lowercase()
    if (joined.none { it.isDigit() }) return false
    val distinct = NUTRIENT_WORDS.filter { it != "nährwert" }.count { joined.contains(it) }
    return distinct >= 2 || joined.contains("valori nutrizionali") || joined.contains("nährwert")
}

/** Nome prodotto da una foto confezione: prima riga PLAUSIBILE (lotto 814, T6-19) che non sia una riga nutriente. */
fun packagingNameFromLines(lines: List<String>): String? =
    lines.map { it.trim() }.firstOrNull { line ->
        line.length in 2..60 && isPlausibleNameLine(line) &&
            NUTRIENT_WORDS.none { line.lowercase().contains(it) }
    }

/**
 * Classifica i blocchi OCR di UNA foto: tabella se OcrLabelLogic
 * estrae un candidato con kcal e almeno 3 valori; confezione se non
 * c'e' tabella ma c'e' un nome prodotto; altrimenti testo libero.
 */
fun classifyPhotoBlocks(blocks: List<String>): PhotoClassification {
    val lines = blocks.flatMap { it.split("\n") }.map { it.trim() }.filter { it.isNotEmpty() }
    val parsed = parseLabelLines(lines)
    val candidate = parsed.candidate
    // Lotto 814 (E73, fuga T6-17): tabella letta ma energeticamente
    // incoerente (macro che non riproducono le kcal dichiarate =
    // lettura OCR incerta, es. numero spezzato) -> NON si propone:
    // stop onesto come per la tabella non letta, mai valori
    // silenziosamente sbagliati nel pasto.
    if (candidate != null && labelEnergyIncoherence(candidate.nutrients) != null) {
        return PhotoClassification(PhotoPhotoKind.LABEL_UNREADABLE, null, null, ocrBlocksToChatText(blocks))
    }
    if (candidate != null && candidate.nutrients.kcalPer100 != null &&
        candidate.nutrients.presentCount >= 3
    ) {
        // L'intestazione della tabella («Valori nutrizionali») NON e'
        // un nome prodotto: nome null finche' non arriva da confezione
        // o da Nicola.
        val rawName = candidate.name
        val name = rawName?.takeUnless {
            val l = it.lowercase()
            l.contains("valori nutrizionali") || l.contains("nutrition") ||
                l.contains("dichiarazione")
        }
        return PhotoClassification(
            PhotoPhotoKind.LABEL,
            LabelPhotoProposal(name, candidate.nutrients),
            null,
            ocrBlocksToChatText(blocks),
        )
    }
    // Lotto 612: tabella presente nelle parole ma NON letta dal parser
    // (o letta troppo poco) -> fallimento onesto dichiarato, MAI
    // analisi generica silenziosa sul testo della tabella.
    if (looksLikeLabelTable(lines)) {
        return PhotoClassification(PhotoPhotoKind.LABEL_UNREADABLE, null, null, ocrBlocksToChatText(blocks))
    }
    // Confezione: poche righe, nome breve, NESSUNA quantita' e nessun
    // pasto nel testo (altrimenti e' uno screen/testo libero e resta
    // l'analisi testuale, es. «postworkout 50g farina avena»).
    val joined = ocrBlocksToChatText(blocks)
    val packaging = packagingNameFromLines(lines)
    // Una riga «quantita' + parole» (es. «50g farina avena») e' testo
    // libero; il peso netto da solo su una riga («500 g») resta
    // confezione.
    val qtyWithWords = lines.any { line ->
        val m = Regex("""\d+(?:[.,]\d+)?\s*(kg|grammi|gr|g|ml)\b""").find(line.lowercase())
        m != null && line.removeRange(m.range).split(Regex("""[^A-Za-z]+"""))
            .count { it.length >= 3 } >= 2
    }
    val looksLikeText = qtyWithWords || detectMealInText(joined).mealType != null
    return if (packaging != null && candidate == null && lines.size <= 3 &&
        packaging.trim().split(Regex("""\s+""")).size <= 5 && !looksLikeText
    ) {
        PhotoClassification(PhotoPhotoKind.PACKAGING, null, packaging, joined)
    } else {
        PhotoClassification(PhotoPhotoKind.FREE_TEXT, null, null, joined)
    }
}

/**
 * Fusione di due foto (lotto 585, punto 4): una e' la tabella,
 * l'altra la confezione — in qualsiasi ordine. Nome dalla confezione
 * (se la tabella non ne ha uno suo), valori dalla tabella. Null se
 * nessuna delle due e' una tabella.
 */
fun mergeTwoPhotos(first: List<String>, second: List<String>): LabelPhotoProposal? {
    val a = classifyPhotoBlocks(first)
    val b = classifyPhotoBlocks(second)
    val label = a.label ?: b.label ?: return null
    val otherName = if (a.label != null) {
        b.packagingName ?: classifyPhotoBlocks(second).label?.name
    } else {
        a.packagingName ?: a.label?.name
    }
    val name = label.name ?: otherName
    return LabelPhotoProposal(name, label.nutrients)
}

/** Riga chat da una proposta etichetta: pronta coi valori per 100 g, quantita' proposta 100 g finche' Nicola non la scrive. */
fun labelChatLine(
    proposal: LabelPhotoProposal,
    quantityG: Double = DEFAULT_PROPOSAL_GRAMS,
    quantityWasProposed: Boolean = true,
): FoodChatLine = FoodChatLine(
    requestedName = proposal.displayName,
    quantityG = quantityG,
    quantityWasProposed = quantityWasProposed,
    matched = null,
    labelPer100 = proposal.toPer100(),
    labelHasRealName = proposal.hasRealName,
)

/** Applica nome e/o quantita' a una riga da etichetta (nome reale -> il prodotto entra anche nel database). */
fun bindLabelLine(line: FoodChatLine, quantityG: Double?, name: String?): FoodChatLine {
    if (line.labelPer100 == null) return line
    var out = line
    if (quantityG != null && !quantityG.isNaN() && quantityG > 0.0) {
        out = out.copy(quantityG = quantityG, quantityWasProposed = false)
    }
    val clean = name?.trim()?.takeIf { it.isNotEmpty() }
    if (clean != null) {
        out = out.copy(
            requestedName = clean,
            labelPer100 = out.labelPer100?.copy(foodName = clean),
            labelHasRealName = true,
        )
    }
    return out
}

data class QuantityBinding(val grams: Double?, val name: String?)

/**
 * Messaggio di legame alla proposta da etichetta: «200 grammi di
 * questo» (solo quantita'), «200 grammi di farina avena» (quantita' +
 * nome), «farina avena» (solo nome). Null se il messaggio non e' un
 * legame (contiene altro testo strutturato o nessuna informazione).
 */
fun parseQuantityBinding(rawText: String): QuantityBinding? {
    var text = rawText.trim().lowercase()
    if (text.isEmpty()) return null
    // eventuale pasto in testa gestito dal chiamante; qui si lavora sul resto
    val qtyMatch = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|grammi|gr|g|ml)\b""").find(text)
    var grams: Double? = null
    if (qtyMatch != null) {
        val v = qtyMatch.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return null
        grams = if (qtyMatch.groupValues[2] == "kg") v * 1000.0 else v
        text = (text.substring(0, qtyMatch.range.first) + " " + text.substring(qtyMatch.range.last + 1))
            .replace(Regex("""\s+"""), " ").trim()
    }
    val rest = text.removePrefix("di ").removePrefix("de ").trim()
        .trim(',', ';', ':').trim()
    val filler = setOf("questo", "questa", "quello", "quella", "di questo", "di questa", "")
    // Lotto 617 (E4-bis): i mai-nomi (foto/etichetta/questo/tabella…)
    // non diventano MAI un nome prodotto nemmeno nel binding: «200g
    // foto» lega la SOLA quantita' alla proposta da etichetta.
    // Lotto 618 (E4-ter): vale per l'intera FRASE di riferimenti
    // («200 grammi della foto 1» = sola quantita' legata alla Foto 1).
    val onlyNonFood = isNonFoodPhrase(rest)
    val name = if (rest in filler || onlyNonFood) null
        else rest.takeIf { it.length in 2..60 && it.any { c -> c.isLetter() } }
    if (grams == null && name == null) return null
    if (grams == null && rest.split(" ").size > 4) return null
    return QuantityBinding(grams, name)
}

/**
 * Lotto 619 (E4-ter, requisito di Nicola del 2026-12-26 12:28): ogni
 * foto caricata nella chat e' un OGGETTO NUMERATO e dichiarato
 * («Foto 1 caricata», «Foto 2 caricata»…), persistente nella
 * sessione del pannello e richiamabile nei messaggi successivi
 * («200g di questo», «della foto 1»): il messaggio si lega a
 * quell'oggetto e alla sua eventuale proposta etichetta, mai a
 * un'analisi generica del riferimento.
 */
data class ChatPhoto(
    val number: Int,
    val kind: PhotoPhotoKind,
    val label: LabelPhotoProposal? = null,
    val packagingName: String? = null,
) {
    /** Dichiarazione visibile in chat appena la foto e' caricata. */
    fun declarationText(): String = when (kind) {
        PhotoPhotoKind.LABEL ->
            "Foto $number caricata: etichetta nutrizionale letta (${label?.displayName ?: LABEL_PLACEHOLDER_NAME}) — " +
                "scrivi la Quantità (es. «200g di questo» o «200g della foto $number») per legarla al pasto."
        PhotoPhotoKind.PACKAGING ->
            "Foto $number caricata: confezione${packagingName?.let { " — nome «$it»" } ?: ""}, nessuna tabella letta: " +
                "fotografa la tabella nutrizionale o scrivi nome e Quantità del cibo."
        PhotoPhotoKind.LABEL_UNREADABLE ->
            "Foto $number caricata: tabella vista ma NON letta — riprova con una foto piu' dritta e vicina."
        PhotoPhotoKind.FREE_TEXT ->
            "Foto $number caricata: testo letto, nessuna tabella nutrizionale riconosciuta in questa foto."
    }
}

/**
 * Lotto 631 (direttiva di Nicola del 2026-12-26 15:19, sesta prova
 * foto fallita): FOTO SENZA TABELLA = STOP TOTALE. Una foto che non
 * e' un'etichetta leggibile NON cade mai nell'analisi del suo testo
 * grezzo OCR come fosse testo digitato (sul campo: codice a barre e
 * nome storpiato della confezione sono diventati un «alimento» con
 * quantita' pescata dai numeri del codice). L'azione di flusso per
 * tipo di foto e' dichiarata qui e provata su host.
 */
enum class PhotoFlowAction { PROPOSE_LABEL, NAME_ONLY, HONEST_UNREADABLE, STOP_NO_TABLE }

fun photoFlowAction(kind: PhotoPhotoKind): PhotoFlowAction = when (kind) {
    PhotoPhotoKind.LABEL -> PhotoFlowAction.PROPOSE_LABEL
    PhotoPhotoKind.PACKAGING -> PhotoFlowAction.NAME_ONLY
    PhotoPhotoKind.LABEL_UNREADABLE -> PhotoFlowAction.HONEST_UNREADABLE
    PhotoPhotoKind.FREE_TEXT -> PhotoFlowAction.STOP_NO_TABLE
}

const val PHOTO_NO_TABLE_STOP_TEXT: String =
    "Mi fermo qui: in questa foto non c'e' una tabella nutrizionale e il testo letto dalla foto " +
        "NON viene trattato come un alimento. Fotografa la tabella nutrizionale, oppure scrivi i cibi nel testo."

/**
 * Lotto 650 (difetto da collaudo 902, screenshot Nicola 2026-12-26
 * 16:23): il rifiuto per una foto SENZA tabella deve uscire UNA
 * VOLTA SOLA. Dopo «Analizza» su un riferimento a quella foto
 * («200g della foto») uscivano DUE testi di rifiuto: lo STOP della
 * foto (631) + un secondo testo di binding scritto apposta nel
 * ViewModel. Qui il rifiuto canonico per tipo di foto: il ramo di
 * binding lo riusa IDENTICO, cosi' dopo Analizza resta a video lo
 * stesso unico messaggio gia' mostrato al caricamento — nessun
 * secondo rifiuto. Null = la foto ha una tabella (LABEL): il
 * binding procede con la proposta.
 */
fun photoRefusalStatus(photo: ChatPhoto): String? = when (photo.kind) {
    PhotoPhotoKind.LABEL -> null
    PhotoPhotoKind.FREE_TEXT -> PHOTO_NO_TABLE_STOP_TEXT
    PhotoPhotoKind.LABEL_UNREADABLE -> LABEL_UNREADABLE_TEXT
    PhotoPhotoKind.PACKAGING ->
        "Foto ${photo.number} caricata ma senza una tabella letta: non posso legare la quantita' a quella foto. " +
            "Fotografa la tabella nutrizionale oppure scrivi nome e quantita' del cibo."
}

/**
 * Lotto 633 (direttiva di Nicola del 2026-12-26 15:19): la foto
 * caricata si deve poter ELIMINARE dalla chat. Rimozione per numero:
 * la foto sparisce dagli oggetti della sessione (non piu'
 * richiamabile, dichiarazione tolta); foto inesistente = nessun
 * cambiamento, dichiarato dal null di ritorno. I numeri delle altre
 * foto NON cambiano (i riferimenti gia' scritti restano validi).
 */
fun removeChatPhoto(
    existing: List<ChatPhoto>,
    number: Int,
): Pair<List<ChatPhoto>, ChatPhoto?> {
    val removed = existing.firstOrNull { it.number == number } ?: return existing to null
    return existing.filter { it.number != number } to removed
}

/** Registra una foto nella sessione: numero progressivo (max esistente + 1), mai riusato. */
fun registerChatPhoto(
    existing: List<ChatPhoto>,
    kind: PhotoPhotoKind,
    label: LabelPhotoProposal? = null,
    packagingName: String? = null,
): Pair<List<ChatPhoto>, ChatPhoto> {
    val photo = ChatPhoto((existing.maxOfOrNull { it.number } ?: 0) + 1, kind, label, packagingName)
    return (existing + photo) to photo
}

/**
 * Risolve il riferimento a una foto in un messaggio: «foto N» /
 * «della foto N» = quella foto; un riferimento deittico («di questo»,
 * «questa foto», «etichetta») senza numero = l'ULTIMA foto caricata.
 * Nessun riferimento (o foto inesistente) = null.
 */
fun referencedChatPhoto(photos: List<ChatPhoto>, text: String): ChatPhoto? {
    if (photos.isEmpty()) return null
    val normalized = text.lowercase()
    val explicit = Regex("""foto\s*(\d+)""").find(normalized)
    if (explicit != null) {
        return photos.firstOrNull { it.number == explicit.groupValues[1].toIntOrNull() }
    }
    val tokens = normalized.split(Regex("""[^a-z0-9]+""")).filter { it.isNotEmpty() }
    val deictic = tokens.any { it in NON_FOOD_WORDS }
    return if (deictic) photos.last() else null
}

/**
 * Lotto 617 (E4-bis, regola 8 «canale dati, non screenshot»): record
 * diagnostico dell'ultima foto alimenti — classificazione assegnata
 * e righe OCR GREZZE cosi' come ML Kit le ha restituite. Il
 * ViewModel lo scrive nel canale Diagnostica (prefs
 * «evo4_diagnostica», chiave «last_ocr»), leggibile da remoto:
 * mai piu' diagnosi a indovinare su come la foto e' stata letta.
 */
fun ocrDiagnosticText(blocks: List<String>, kind: PhotoPhotoKind, atMillis: Long): String {
    val sb = StringBuilder()
    sb.append("kind=").append(kind.name).append(" at=").append(atMillis)
    sb.append(" blocks=").append(blocks.size).append('\n')
    blocks.forEachIndexed { i, b -> sb.append("--- block ").append(i).append(" ---\n").append(b).append('\n') }
    return sb.toString()
}

/** Testo OCR unito dai blocchi: ricollocato qui da ChatInputLogic (rimossa, lotto 948) — unico consumatore vivo e' classifyPhotoBlocks in questo file. */
fun ocrBlocksToChatText(blocks: List<String>): String =
    blocks.flatMap { it.split("\n") }.map { it.trim() }.filter { it.isNotEmpty() }
        .joinToString(" ")
