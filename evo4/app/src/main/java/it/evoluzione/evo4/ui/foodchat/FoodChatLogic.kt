package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.diario.MEAL_TYPES
import it.evoluzione.evo4.ui.diario.addItem
import it.evoluzione.evo4.ui.diario.createMeal
import it.evoluzione.evo4.ui.diario.mealTypeLabel
import it.evoluzione.evo4.ui.foodsearch.normalizeFoodText
import it.evoluzione.evo4.ui.foodsearch.searchFoods
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Logica pura della CHAT ALIMENTI nel Diario (obiettivo serale 2026-12-23,
 * punto 3). Nicola scrive (o detta, via tastiera) i cibi in testo libero;
 * l'app li cerca PRIMA nel database alimenti integrato:
 *  1. alimenti storici del backend (voci dei pasti gia' in locale, ridotte
 *     a valori PER 100 g dalle quantita' reali dichiarate);
 *  2. catalogo locale (barcode + alimenti nuovi salvati dalla chat).
 * Correzione passo 361 (collaudo reale 2026-12-23): il catalogo nasce dallo
 * STORICO COMPLETO scaricato dal backend dopo l'accesso (non dai soli pasti
 * locali recenti: restava 0 pur con 75 voci storiche presenti). Un cibo
 * assente e' dichiarato NON TROVATO: puo' essere cercato in rete su Open
 * Food Facts (riserva, solo su richiesta) e i valori proposti valgono SOLO
 * dopo la conferma esplicita di Nicola; in alternativa inserimento a mano
 * con valori per 100 g. Confermato (rete o mano), il cibo entra nel
 * database alimenti locale e la volta dopo si trova senza rete.
 *
 * Regole:
 * - catalogo per-100g: solo voci con quantita' in g/ml > 0 e almeno la kcal
 *   nota producono valori per 100 g (scalati); dedup per nome normalizzato,
 *   vince la voce con piu' macro note, a parita' la prima;
 * - parsing del testo: segmenti separati da virgola, " e ", "+" o a capo;
 *   quantita' all'inizio o alla fine del segmento («200 g riso», «riso 200g»,
 *   «riso 200»); kg convertiti in g; senza quantita' si propone 100 g
 *   dichiarato come proposta, mai come dato; piu' cibi separati dal solo
 *   spazio si segmentano sui blocchi quantita'+nome (correzione 362:
 *   «200g pollo 100g riso», «riso 200g pollo 150g»);
 * - proposta trovata: valori scalati quantita'/100 dai valori per 100 g del
 *   catalogo; proposta non trovata: valori null (N/D) finche' Nicola non
 *   inserisce i valori a mano — nessun valore inventato;
 * - pasto da chat: creato con le regole del Diario (createMeal) e source
 *   «chat» (fonte reale dei pasti storici da chat del backend); le voci
 *   entrano solo se complete (nome + quantita' + kcal note): una proposta
 *   senza valori NON entra nel pasto, resta dichiarata fuori;
 * - alimenti nuovi da salvare: solo proposte non trovate a cui Nicola ha
 *   dato valori per 100 g validi (kcal obbligatoria >= 0, macro >= 0).
 * Nessuna rete, nessun Android API in questo file.
 */

const val DEFAULT_PROPOSAL_GRAMS: Double = 100.0

/** Parole che non sono mai un alimento (lotto 612, E4). */
val NON_FOOD_WORDS: Set<String> = setOf(
    "foto", "etichetta", "questo", "questa", "quello", "quella",
    "photo", "label", "immagine", "tabella",
)

/** Preposizioni/articoli che possono precedere un riferimento, mai un alimento da soli. */
val PHRASE_FILLER_WORDS: Set<String> = setOf(
    "di", "de", "da", "del", "della", "dello", "delle", "degli", "dei",
    "il", "lo", "la", "le", "gli", "un", "una", "uno",
)

/**
 * Lotto 618 (E4-ter, terza prova reale fallita sulla 891 il 2026-12-26
 * 11:35): una FRASE di soli riferimenti («di questo», «della foto 1»,
 * «di questa etichetta») non e' MAI un alimento. Il filtro del lotto
 * 612 copriva solo la parola singola: «200g di questo» produceva la
 * riga «di questo — NON trovato nel database» e partiva persino la
 * ricerca in rete per un cibo inesistente. True se ogni parola e'
 * un mai-nome, una preposizione/articolo o un numero (numero foto).
 */
fun isNonFoodPhrase(name: String): Boolean {
    val tokens = normalizeFoodText(name).split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return false
    if (tokens.none { it in NON_FOOD_WORDS }) return false
    return tokens.all {
        it in NON_FOOD_WORDS || it in PHRASE_FILLER_WORDS || it.all { c -> c.isDigit() }
    }
}

private fun per100(value: Double?, quantity: Double): Double? =
    value?.let { it * 100.0 / quantity }

private fun macroScore(item: FoodItemRecord): Int =
    listOf(item.proteinG, item.carbohydrateG, item.fatG, item.fiberG).count { it != null }

/** Riduce una voce storica a valori per 100 g; null se non riducibile onestamente. */
fun toPer100(item: FoodItemRecord): FoodItemRecord? {
    val q = item.quantity ?: return null
    if (q <= 0.0 || q.isNaN()) return null
    val unit = item.quantityUnit?.trim()?.lowercase()
    if (unit != null && unit.isNotEmpty() && unit != "g" && unit != "ml" && unit != "grammi") return null
    if (item.caloriesKcal == null) return null
    return FoodItemRecord(
        foodName = item.foodName.trim(),
        quantity = 100.0, quantityUnit = "g",
        caloriesKcal = per100(item.caloriesKcal, q),
        proteinG = per100(item.proteinG, q),
        carbohydrateG = per100(item.carbohydrateG, q),
        fatG = per100(item.fatG, q),
        fiberG = per100(item.fiberG, q),
        brand = item.brand,
        origin = item.origin,
    )
}

/** Origini del catalogo proposte (lotto 802, E67). */
const val CATALOG_ORIGIN_DATABASE: String = "database"
const val CATALOG_ORIGIN_LOCAL: String = "locale"
const val CATALOG_ORIGIN_HISTORY: String = "storico"

private fun originRank(origin: String?): Int = when (origin) {
    CATALOG_ORIGIN_DATABASE -> 0
    CATALOG_ORIGIN_LOCAL -> 1
    CATALOG_ORIGIN_HISTORY -> 2
    else -> 3
}


/**
 * Catalogo per-100g integrato (lotto 802, E67 — correzione della
 * provenienza disonesta rilevata dalla chat 5, Q2): le voci dello
 * STORICO pasti sono valori di pasti passati, spesso STIME (es.
 * yogurt greco 59 kcal da stima ChatGPT 2026-12-05), e NON devono
 * vincere sul database verificato ne' dichiararsi «database».
 * Priorita' per nome normalizzato: database verificato
 * ([verifiedDb]) > catalogo locale (barcode/salvati) > storico;
 * la priorita' di provenienza batte la completezza dei macro;
 * dentro la stessa provenienza vince la voce con piu' macro note.
 * Ogni voce porta [FoodItemRecord.origin] dichiarata.
 */
fun buildIntegratedCatalog(
    historyMeals: List<FoodMealRecord>,
    localCatalog: List<FoodItemRecord>,
    verifiedDb: List<FoodItemRecord> = emptyList(),
): List<FoodItemRecord> {
    val byKey = linkedMapOf<String, FoodItemRecord>()
    fun offer(raw: FoodItemRecord, origin: String) {
        val per = toPer100(raw.copy(origin = origin)) ?: return
        if (per.foodName.isEmpty()) return
        val key = normalizeFoodText(per.foodName)
        if (key.isEmpty()) return
        val existing = byKey[key]
        val wins = when {
            existing == null -> true
            originRank(per.origin) != originRank(existing.origin) ->
                originRank(per.origin) < originRank(existing.origin)
            else -> macroScore(per) > macroScore(existing)
        }
        if (wins) byKey[key] = per
    }
    for (meal in historyMeals) for (item in meal.items) offer(item, CATALOG_ORIGIN_HISTORY)
    for (item in localCatalog) offer(item, CATALOG_ORIGIN_LOCAL)
    for (item in verifiedDb) offer(item, CATALOG_ORIGIN_DATABASE)
    return byKey.values.toList()
}

/** Una riga della proposta chat: cibo riconosciuto o dichiarato non trovato. */
data class FoodChatLine(
    val requestedName: String,
    val quantityG: Double,
    val quantityWasProposed: Boolean,
    /** Voce di catalogo per-100g abbinata; null = non trovato, dichiarato. */
    val matched: FoodItemRecord?,
    /** Valori per 100 g inseriti a mano per un cibo non trovato; null finche' assenti. */
    val manualPer100: FoodItemRecord? = null,
    /**
     * Proposta dalla rete (Open Food Facts) IN ATTESA di conferma: non
     * rende MAI la riga pronta e non entra in nessun totale finche' Nicola
     * non conferma (passo 361).
     */
    val webProposal: FoodItemRecord? = null,
    /** Valori per 100 g dalla rete CONFERMATI da Nicola: valgono come inseriti a mano. */
    val webPer100: FoodItemRecord? = null,
    /**
     * Valori per 100 g da ETICHETTA NUTRIZIONALE fotografata (lotto 585):
     * la riga e' pronta coi valori della tabella; il nome puo' essere
     * provvisorio («Da etichetta») e in quel caso la voce entra nel
     * Diario ma NON nel database privato.
     */
    val labelPer100: FoodItemRecord? = null,
    /** True se la riga da etichetta ha un nome reale (letto o scritto da Nicola). */
    val labelHasRealName: Boolean = false,
    /**
     * Spunta «inserisci nel database» sulla scheda del prodotto
     * riconosciuto e NON in catalogo. Lotto 748 (E48-b): default OFF.
     * SUPERATO da Nicola il 2026-12-28 06:25 (E71): la spunta e'
     * PRE-ATTIVA — Nicola la toglie solo se NON vuole salvare
     * l'alimento; i valori nel database sono sempre per 100 g.
     */
    val saveToDb: Boolean = true,
    /**
     * Lotto 796 (E64): valori per 100 g STIMATI da Gemini per una
     * voce non trovata nel database, PROPOSTA dichiarata «stima».
     * Lotto 810 (E71, direttiva di Nicola 2026-12-28 06:24 «non
     * chiedere mille conferme»): la spunta obbligatoria di conferma
     * e' RIMOSSA — la riga e' pronta coi valori stimati dichiarati;
     * l'azione di Nicola e' il TAP di inserimento (o «Salva»).
     */
    val geminiPer100: FoodItemRecord? = null,
    /** Residuo del modello E64 (lotto 796): non e' piu' un cancello; resta per compatibilita' dei test storici. */
    val geminiConfirmed: Boolean = false,
) {
    val found: Boolean get() = matched != null
    val per100: FoodItemRecord? get() = matched ?: labelPer100 ?: webPer100 ?: manualPer100
        ?: geminiPer100
    val ready: Boolean get() = per100 != null
    private fun scaled(v: Double?): Double? = per100?.let { p -> v?.let { it * quantityG / 100.0 } }
    val caloriesKcal: Double? get() = scaled(per100?.caloriesKcal)
    val proteinG: Double? get() = scaled(per100?.proteinG)
    val carbohydrateG: Double? get() = scaled(per100?.carbohydrateG)
    val fatG: Double? get() = scaled(per100?.fatG)
    val statusText: String get() = when {
        labelPer100 != null -> "da etichetta nutrizionale · ${fmtDecIT(quantityG)} g" +
            (if (quantityWasProposed) " (quantita' proposta: scrivi la quantita' per legarla)" else "") +
            (if (!labelHasRealName) " · nome non indicato: entra nel diario, non nel database" else "")
        matched != null -> when (matched.origin) {
            CATALOG_ORIGIN_HISTORY -> "dallo storico pasti (valori di un pasto passato, possibile stima) · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
            CATALOG_ORIGIN_DATABASE -> "trovato nel database verificato · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
            else -> "trovato nel database · ${fmtDecIT(quantityG)} g" +
                (if (quantityWasProposed) " (quantita' proposta)" else "")
        }
        webPer100 != null -> "valori da Open Food Facts confermati da te · ${fmtDecIT(quantityG)} g"
        manualPer100 != null -> "inserito a mano · ${fmtDecIT(quantityG)} g"
        geminiPer100 != null -> "stima Gemini · valori per 100 g in scheda · ${fmtDecIT(quantityG)} g"
        webProposal != null -> "trovato in rete (Open Food Facts): valori PROPOSTI, confermali o rifiutali — senza conferma non entrano nel pasto"
        else -> "NON trovato nel database: cerca in rete (Open Food Facts) o inserisci i valori a mano"
    }
}

data class FoodChatParse(
    val lines: List<FoodChatLine>,
    /** Segmenti vuoti o senza nome, contati e dichiarati. */
    val rejectedSegments: Int,
    val statusText: String,
)

private val QTY_REGEX = Regex("""(\d+(?:[.,]\d+)?)\s*(kg|g|gr|ml)?""")

private data class SegmentParts(val name: String, val quantityG: Double?, val proposed: Boolean)

private fun parseSegment(raw: String): SegmentParts? {
    var text = raw.trim()
    if (text.isEmpty()) return null
    var qty: Double? = null
    // quantita' in testa: «200 g riso» / «200g riso» / «0,2 kg riso»
    val head = QTY_REGEX.find(text)
    if (head != null && head.range.first == 0) {
        val v = head.groupValues[1].replace(',', '.').toDoubleOrNull()
        val unit = head.groupValues[2]
        if (v != null && v > 0.0 && (unit.isNotEmpty() || text.length > head.range.last + 1)) {
            qty = if (unit == "kg") v * 1000.0 else v
            text = text.substring(head.range.last + 1).trim()
        }
    }
    if (qty == null) {
        // quantita' in coda: «riso 200 g» / «riso 200g» / «riso 200»
        val tail = QTY_REGEX.findAll(text).lastOrNull()
        if (tail != null && tail.range.last == text.length - 1 && tail.range.first > 0) {
            val v = tail.groupValues[1].replace(',', '.').toDoubleOrNull()
            if (v != null && v > 0.0) {
                qty = if (tail.groupValues[2] == "kg") v * 1000.0 else v
                text = text.substring(0, tail.range.first).trim()
            }
        }
    }
    val name = text.trim().trim(',', ';').trim()
    if (name.isEmpty()) return null
    return SegmentParts(name, qty, qty == null)
}

private val QTY_TOKEN = Regex("""\d+(?:[.,]\d+)?(kg|g|gr|ml)?""", RegexOption.IGNORE_CASE)
private val UNIT_TOKEN = Regex("""kg|g|gr|ml""", RegexOption.IGNORE_CASE)

/**
 * Correzione 362 (Nicola, collaudo reale 2026-12-23 15:11): piu' cibi di
 * seguito separati SOLO da uno spazio, segmentati sui blocchi
 * quantita'+nome. «200g pollo 100g riso» = [200g pollo][100g riso];
 * «riso 200g pollo 150g» = [riso 200g][pollo 150g] (quantita' in coda
 * chiude il blocco); «200 g riso 150 g pollo» = unita' staccata gestita.
 * Un blocco senza quantita' resta un blocco solo (proposta 100 g).
 */
fun splitQuantityBlocks(segment: String): List<String> {
    val tokens = segment.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptyList()
    val blocks = mutableListOf<MutableList<String>>()
    var current = mutableListOf<String>()
    var hasQty = false
    var hasName = false
    fun flush() {
        if (current.isNotEmpty()) blocks += current
        current = mutableListOf(); hasQty = false; hasName = false
    }
    for (token in tokens) {
        when {
            QTY_TOKEN.matches(token) -> {
                if (hasQty && hasName) { flush(); current += token; hasQty = true }
                else if (!hasQty && hasName) { current += token; hasQty = true; flush() }
                else if (hasQty) { flush(); current += token; hasQty = true }
                else { current += token; hasQty = true }
            }
            UNIT_TOKEN.matches(token) && hasQty -> current += token
            UNIT_TOKEN.matches(token) && current.isEmpty() && blocks.isNotEmpty() &&
                blocks.last().lastOrNull()?.let { QTY_TOKEN.matches(it) } == true ->
                blocks.last() += token
            else -> { current += token; hasName = true }
        }
    }
    flush()
    return blocks.map { it.joinToString(" ") }
}

private val NUTRIENT_WORDS =
    "proteine|proteina|carboidrati|carboidrato|grassi|grasso|zuccheri|zucchero|fibre|fibra"

/**
 * Lotto 686 (E27, rilievo di Nicola sulla 938): i DESCRITTORI
 * NUTRIZIONALI non sono alimenti. Nella frase vera «Skyr lidl
 * 25g proteine 200g post workout» la segmentazione a blocchi
 * produceva due righe sbagliate («skyr lidl» 25 g e «proteine»
 * 200 g): la quantita' del descrittore chiudeva il blocco del
 * prodotto e i 200 g veri finivano sulla riga «proteine».
 * Qui le coppie quantita'+nutriente («25g proteine», «25 g di
 * proteine») e nutriente+quantita' («proteine 25g») si tolgono
 * PRIMA della segmentazione: resta il prodotto con la sua
 * quantita' propria. Solo i nutrienti elencati, mai nomi di
 * alimenti; «proteine in polvere 25g» (prodotto vero) non viene
 * toccato perche' dopo il nutriente non c'e' subito un numero.
 */
fun stripNutrientDescriptors(text: String): String {
    // Nutriente TRA due quantita' («skyr 25g proteine 200g» e
    // «skyr 200g proteine 25g»): le due forme sono speculari e
    // localmente ambigue — decide la semantica: il contenuto di
    // un nutriente non supera il peso del prodotto, quindi la
    // quantita' MINORE e' il descrittore e la MAGGIORE resta la
    // quantita' del prodotto.
    val bothSides = Regex(
        """(\d+(?:[.,]\d+)?)\s*(kg|grammi|gr|g|mg)?\s+(?:$NUTRIENT_WORDS)\s+(\d+(?:[.,]\d+)?)\s*(kg|grammi|gr|g|mg)?\b""",
        RegexOption.IGNORE_CASE)
    val step1 = text.replace(bothSides) { m ->
        val v1 = m.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 0.0
        val v2 = m.groupValues[3].replace(',', '.').toDoubleOrNull() ?: 0.0
        val g1 = if (m.groupValues[2].equals("kg", true)) v1 * 1000.0 else v1
        val g2 = if (m.groupValues[4].equals("kg", true)) v2 * 1000.0 else v2
        if (g1 >= g2) m.groupValues[1] + (m.groupValues[2].takeIf { it.isNotEmpty() }?.let { " $it" } ?: "")
        else m.groupValues[3] + (m.groupValues[4].takeIf { it.isNotEmpty() }?.let { " $it" } ?: "")
    }
    val qtyFirst = Regex(
        """\d+(?:[.,]\d+)?\s*(?:kg|grammi|gr|g|mg)?\s+(?:di\s+)?(?:$NUTRIENT_WORDS)\b""",
        RegexOption.IGNORE_CASE)
    val nutrientFirst = Regex(
        """\b(?:$NUTRIENT_WORDS)\s+(?:di\s+)?\d+(?:[.,]\d+)?\s*(?:kg|grammi|gr|g|mg)?\b""",
        RegexOption.IGNORE_CASE)
    return step1.replace(qtyFirst, " ").replace(nutrientFirst, " ")
        .replace(Regex("""\s+"""), " ").trim()
}

/** Analizza il testo libero della chat contro il catalogo integrato. */
fun parseFoodChat(text: String, catalog: List<FoodItemRecord>): FoodChatParse {
    if (text.isBlank()) {
        return FoodChatParse(emptyList(), 0, "Testo vuoto: scrivi i cibi, es. «200g pollo 100g riso» (anche senza virgola)")
    }
    // virgole decimali italiane («0,1 kg») protette prima di spezzare sui separatori
    // Lotto 686 (E27): via i descrittori nutrizionali («25g proteine»)
    // prima di ogni segmentazione — non sono alimenti.
    val protectedText = stripNutrientDescriptors(
        text.replace(Regex("""(\d),(\d)"""), "$1.$2"))
    // Lotto 618 (E4-ter): l'INTERO messaggio e' solo quantita' +
    // riferimento («200 grammi della foto 1»): va intercettato PRIMA
    // della segmentazione, che altrimenti spezza il numero foto in
    // un segmento a se' e lo propone come cibo.
    val wholeNoQty = protectedText.replace(
        Regex("""\d+(?:[.,]\d+)?\s*(kg|grammi|gr|g|ml)?""", RegexOption.IGNORE_CASE), " ",
    ).replace(Regex("""\s+"""), " ").trim()
    if (wholeNoQty.isNotEmpty() && isNonFoodPhrase(wholeNoQty)) {
        return FoodChatParse(emptyList(), 1, "Nessun cibo riconosciuto nel testo: 1 segmenti senza nome")
    }
    val segments = protectedText.split(',', '\n', '+', ';')
        .flatMap { it.split(Regex("""\s+e\s+""")) }
        .flatMap { splitQuantityBlocks(it) }
    val lines = mutableListOf<FoodChatLine>()
    var rejected = 0
    for (seg in segments) {
        if (seg.isBlank()) continue
        // Lotto 618 (E4-ter): segmento di SOLA quantita' + riferimento
        // («200 grammi della foto 1») — la segmentazione sui blocchi
        // quantita' lo spezzerebbe in nomi assurdi («rammi della
        // foto», «1»): tolta la quantita', se resta solo una frase di
        // riferimenti il segmento e' rifiutato e dichiarato.
        val segNoQty = seg.replace(
            Regex("""\d+(?:[.,]\d+)?\s*(kg|grammi|gr|g|ml)?""", RegexOption.IGNORE_CASE), " ",
        ).replace(Regex("""\s+"""), " ").trim()
        if (segNoQty.isNotEmpty() && isNonFoodPhrase(segNoQty)) { rejected++; continue }
        val parts = parseSegment(seg)
        if (parts == null) { rejected++; continue }
        // Un segmento di sole cifre non e' un cibo (es. il numero di
        // una foto rimasto da solo dopo la segmentazione).
        if (parts.name.none { it.isLetter() }) { rejected++; continue }
        // Lotto 612 (E4): «foto», «etichetta», «questo» e simili NON sono
        // mai nomi di cibo (collaudo 2026-12-26: «colazione 200g foto»
        // aveva proposto l'alimento «foto» dal database).
        if (normalizeFoodText(parts.name) in NON_FOOD_WORDS || isNonFoodPhrase(parts.name)) { rejected++; continue }
        val match = searchFoods(catalog, parts.name).results.firstOrNull()
        lines += FoodChatLine(
            requestedName = parts.name,
            quantityG = parts.quantityG ?: DEFAULT_PROPOSAL_GRAMS,
            quantityWasProposed = parts.proposed,
            matched = match,
        )
    }
    val found = lines.count { it.found }
    // Lotto 815 (E74, T6-20): accordo singolare/plurale nei conteggi
    // («1 cibi» sul campo) — stessa classe corretta per i totali nel
    // lotto 797, qui i fratelli del riepilogo e della nota di salvataggio.
    val status = when {
        lines.isEmpty() -> "Nessun cibo riconosciuto nel testo: $rejected segmenti senza nome"
        lines.size == 1 && found == 1 -> "1 cibo, trovato nel database integrato · totale ${fmtIntIT(chatTotalKcal(lines))} kcal"
        lines.size == 1 -> "1 cibo, nessuno nel database integrato: cerca su Open Food Facts o inserisci i valori a mano"
        found == lines.size -> "${lines.size} cibi, tutti trovati nel database integrato · totale ${fmtIntIT(chatTotalKcal(lines))} kcal"
        found == 0 -> "${lines.size} cibi, nessuno nel database integrato: cerca su Open Food Facts o inserisci i valori a mano"
        else -> "${lines.size} cibi: $found trovati nel database, ${lines.size - found} da cercare in rete (con conferma) o inserire a mano"
    }
    return FoodChatParse(lines, rejected, status)
}

fun chatTotalKcal(lines: List<FoodChatLine>): Double = lines.sumOf { it.caloriesKcal ?: 0.0 }
fun chatTotalProtein(lines: List<FoodChatLine>): Double = lines.sumOf { it.proteinG ?: 0.0 }
fun chatTotalCarbs(lines: List<FoodChatLine>): Double = lines.sumOf { it.carbohydrateG ?: 0.0 }
fun chatTotalFat(lines: List<FoodChatLine>): Double = lines.sumOf { it.fatG ?: 0.0 }


private fun validNonNegative(v: Double?): Boolean = v == null || (!v.isNaN() && v >= 0.0)



/**
 * Proposta web (Open Food Facts) per una riga NON trovata: resta IN ATTESA
 * di conferma — la riga non diventa pronta e nessun valore entra nei
 * totali. Righe trovate o proposta nulla/invalida = riga invariata.
 */
fun withWebProposal(line: FoodChatLine, proposal: FoodItemRecord?): FoodChatLine {
    if (proposal == null || line.found || line.webPer100 != null) return line
    val per = toPer100(proposal) ?: return line
    return line.copy(webProposal = per.copy(foodName = proposal.foodName.trim().ifEmpty { line.requestedName.trim() }))
}

/** Conferma esplicita della proposta web: solo da qui i valori valgono e il cibo entra nel database locale. */
fun confirmWebProposal(line: FoodChatLine): FoodChatLine {
    val proposal = line.webProposal ?: return line
    return line.copy(webProposal = null, webPer100 = proposal)
}



/**
 * Lotto 797 (E63, fuga T6-11 registrata prima della correzione):
 * true se la proposta ha righe ma NESSUNA ha valori utilizzabili.
 * (Lotto 810/E71: la proposta Gemini e' utilizzabile da sola,
 * stima dichiarata — nessun cancello di conferma.)
 */
fun allLinesWithoutValues(lines: List<FoodChatLine>): Boolean =
    lines.isNotEmpty() && lines.all { it.per100 == null }

/** Testo del blocco anti-pasto-vuoto: esplicito, col rimedio. */
fun emptyMealBlockText(lines: List<FoodChatLine>): String =
    "Pasto NON salvato: nessun cibo della proposta ha valori utilizzabili — " +
        "conferma i valori da rete o inseriscili a mano. " +
        "Nessun pasto vuoto da 0 kcal viene salvato."

data class FoodChatMealResult(
    /** Pasto pronto da salvare nel diario; null se nessuna riga e' completa. */
    val meal: FoodMealRecord?,
    /** Righe escluse dal pasto perche' senza valori (dichiarate, mai inventate). */
    val excludedLines: List<FoodChatLine>,
    /** Alimenti nuovi (valori a mano confermati) da salvare nel database locale. */
    val newFoods: List<FoodItemRecord>,
    val statusText: String,
)




// ---- Persistenza del database alimenti locale della chat (una riga per alimento) ----
// Formato: C|nome|kcal|proteine|carboidrati|grassi  (valori per 100 g; vuoto = N/D)
// Lotto 796 (E64): 7° campo OPZIONALE = marca/brand (es. «stima
// Gemini confermata»): le righe vecchie a 6 campi si rileggono
// invariate (brand null), quelle nuove lo portano in coda.

private fun numField(v: Double?): String = v?.let { fmtDecIT(it).replace(',', '.') } ?: ""

fun serializeChatFoods(foods: List<FoodItemRecord>): String {
    val seen = mutableSetOf<String>()
    return foods.mapNotNull { f ->
        val per = toPer100(f) ?: return@mapNotNull null
        val key = normalizeFoodText(per.foodName)
        if (key.isEmpty() || !seen.add(key)) return@mapNotNull null
        val brand = per.brand?.trim()?.replace('|', ' ')?.takeIf { it.isNotEmpty() }
        "C|${per.foodName.trim()}|${numField(per.caloriesKcal)}|${numField(per.proteinG)}|${numField(per.carbohydrateG)}|${numField(per.fatG)}" +
            (brand?.let { "|$it" } ?: "")
    }.joinToString("\n")
}

fun parseChatFoods(raw: String?): List<FoodItemRecord> {
    if (raw.isNullOrBlank()) return emptyList()
    val result = mutableListOf<FoodItemRecord>()
    for (line in raw.lines()) {
        val parts = line.split("|")
        if ((parts.size != 6 && parts.size != 7) || parts[0] != "C") continue
        val name = parts[1].trim()
        val kcal = parts[2].trim().toDoubleOrNull()
        if (name.isEmpty() || kcal == null || kcal < 0.0) continue
        if (result.any { normalizeFoodText(it.foodName) == normalizeFoodText(name) }) continue
        result += FoodItemRecord(name, 100.0, "g", kcal,
            parts[3].trim().toDoubleOrNull(), parts[4].trim().toDoubleOrNull(),
            parts[5].trim().toDoubleOrNull(), null,
            parts.getOrNull(6)?.trim()?.takeIf { it.isNotEmpty() })
    }
    return result
}

/** Unione catalogo esistente + nuovi alimenti confermati (dedup per nome, i nuovi aggiornano). */
fun mergeChatFoods(existing: List<FoodItemRecord>, newFoods: List<FoodItemRecord>): List<FoodItemRecord> {
    val byKey = linkedMapOf<String, FoodItemRecord>()
    for (f in existing) byKey[normalizeFoodText(f.foodName)] = f
    for (f in newFoods) {
        val per = toPer100(f) ?: continue
        byKey[normalizeFoodText(per.foodName)] = per
    }
    return byKey.values.toList()
}

// ---- Lotto 816 (E74, T6-21): gestione del catalogo personale ----
// Il catalogo personale (chatFoods) si alimenta dalle conferme ma
// deve essere GESTIBILE dall'app: rimozione e correzione delle voci
// dal pannello «Database e fonti». Nome confrontato normalizzato
// (maiuscole/spazi irrilevanti); voce assente = lista invariata,
// mai un errore inventato.




// ---- Passo 484: riconoscimento del PASTO dal testo della chat + pannello fonti ----

/** Parole chiave pasto (forma normalizzata) -> codice pasto, dalla piu' lunga alla piu' corta. */
val MEAL_KEYWORDS: List<Pair<String, String>> = listOf(
    "post workout" to "postworkout",
    "postworkout" to "postworkout",
    "pre nanna" to "prenanna",
    "prenanna" to "prenanna",
    "colazione" to "breakfast",
    "spuntino" to "snack",
    "pranzo" to "lunch",
    "cena" to "dinner",
)

data class MealDetection(val mealType: String?, val cleanedText: String)

/**
 * Riconosce il nome del pasto scritto nel messaggio (es. «postworkout
 * 50g farina avena» -> pasto Postworkout, testo «50g farina avena»).
 * La parola chiave viene rimossa dal testo da analizzare; se non c'e'
 * nessuna parola chiave, mealType = null e il pasto va CHIESTO, mai
 * indovinato in silenzio.
 */
fun detectMealInText(text: String): MealDetection {
    val normalized = text.lowercase().replace('-', ' ').replace(Regex("""\s+"""), " ").trim()
    for ((keyword, code) in MEAL_KEYWORDS) {
        val idx = normalized.indexOf(keyword)
        if (idx < 0) continue
        val before = normalized.substring(0, idx)
        val after = normalized.substring(idx + keyword.length)
        // parola intera: i caratteri ai lati non devono essere lettere
        val okBefore = before.isEmpty() || !before.last().isLetter()
        val okAfter = after.isEmpty() || !after.first().isLetter()
        if (!okBefore || !okAfter) continue
        val cleaned = (before + " " + after).replace(Regex("""\s+"""), " ")
            .trim().trim(',', ';', ':').trim()
        return MealDetection(code, cleaned)
    }
    return MealDetection(null, text.trim())
}

data class FoodChatMealParse(
    val parse: FoodChatParse,
    /** Pasto riconosciuto o fissato; null = da chiedere esplicitamente. */
    val mealType: String?,
    val mealMissing: Boolean,
    val statusText: String,
)


// ---- Lotto 613 (E16, SPEC-06): «come ieri» — copia del pasto di ieri ----

data class ComeIeriDetection(
    val isRequest: Boolean,
    /** Pasto riconosciuto dal testo; null = da fissato o da chiedere. */
    val mealType: String?,
)


data class ComeIeriResult(
    val lines: List<FoodChatLine>,
    /** Voci di ieri non copiabili onestamente (senza quantita' in g/ml o senza kcal). */
    val skippedItems: Int,
    /** True se ieri esisteva almeno un pasto di quel tipo con voci. */
    val yesterdayHadMeal: Boolean,
    val statusText: String,
)


