package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodsearch.normalizeFoodText
import it.evoluzione.evo4.ui.foodsearch.searchFoods
import it.evoluzione.evo4.ui.home.fmtDecIT

/**
 * Lotto 666 (richiesta di Nicola del 2026-12-27 01:00: «GEMINI
 * ANCHE SULLA CHAT TESTO»): il livello Gemini del lotto 657,
 * nato per le sole foto, esteso ai MESSAGGI DI TESTO della chat
 * alimenti.
 *
 * Regole (dalla richiesta):
 * - Con la chiave Gemini di Nicola presente (Impostazioni, stessa
 *   chiave e stesso fetcher del 657), il testo libero va a Gemini
 *   per l'INTERPRETAZIONE: alimenti, quantita' e correzioni in
 *   linguaggio naturale («no, il pollo erano 150 grammi») escono
 *   come voci strutturate nome+grammi.
 * - I VALORI restano ancorati alle fonti vere: il prompt chiede a
 *   Gemini SOLO nome e quantita' di ogni voce, MAI valori
 *   nutrizionali. Ogni voce viene poi cercata nel catalogo
 *   integrato (database privato + storico): se il prodotto e'
 *   risolvibile, i valori sono quelli del database; se non lo e',
 *   la riga resta «non trovata» e segue il percorso esistente
 *   (ricerca Open Food Facts con conferma, o valori a mano).
 *   Gemini non puo' inventare valori: non gli vengono chiesti e
 *   il parser scarta qualunque campo valori arrivi comunque.
 * - Senza chiave, senza rete o con risposta non valida si scende
 *   all'analisi locale attuale SENZA blocchi e senza messaggi
 *   tecnici: decide il ViewModel (lotto 667), qui si dichiarano
 *   solo gli esiti distinti.
 * Nessuna rete in questo file: l'HTTP e' lo stesso
 * [GeminiVisionFetcher] del 657, iniettato dal chiamante; la
 * chiave viaggia solo nell'header, mai in URL/body/log.
 */

const val GEMINI_TEXT_PROMPT: String =
    "Interpreta il messaggio di un diario alimentare scritto in italiano in linguaggio libero. " +
    "Rispondi SOLO con un oggetto JSON, senza testo intorno, con un campo \"voci\": " +
    "lista di oggetti con \"nome\" (nome dell'alimento, senza quantita' ne' articoli) e " +
    "\"grammi\" (quantita' in grammi come numero, o null se il messaggio non la dice). " +
    "Applica le correzioni presenti nel messaggio (es. «no, erano 150» vince sul primo numero). " +
    "Non aggiungere alimenti non nominati e non mettere MAI valori nutrizionali: servono solo nomi e quantita'. " +
    "Una quantita' riferita a un nutriente (es. «25g proteine» in «skyr 200g 25g proteine») NON e' un alimento a se': " +
    "l'alimento e' il prodotto nominato, con la sua quantita' propria. " +
    "Se il messaggio non contiene alimenti, rispondi con \"voci\" lista vuota."

/**
 * Lotto 685 (E27, rilievo di Nicola sulla 938 «Inserito e non
 * preso»): testo di stato pubblicato SUBITO all'invio, prima che
 * la chiamata Gemini parta. Prima il percorso testo con chiave
 * non pubblicava nulla fino alla risposta (timeout fetcher
 * 15+30 s): per tutta la finestra il pannello restava vuoto e
 * l'invio sembrava perso. Ora l'attesa e' visibile in chat.
 */
fun geminiAnalyzingText(): String =
    "Analisi in corso: interpreto il messaggio (Gemini)…"

/**
 * Lotto 747 (E48, direttiva di Nicola 2026-12-27 17:23 «solo
 * Gemini»): senza chiave o fetcher Gemini il testo NON viene
 * analizzato da nessun altro motore in facciata: stato onesto,
 * nessuna proposta presentata come analisi.
 */
fun geminiUnavailableText(): String =
    "Gemini non disponibile: senza la chiave Gemini (Impostazioni) non analizzo il testo. " +
        "«Come ieri» e le foto restano disponibili."

/**
 * Lotto 747 (E48): la chiamata Gemini e' partita ma non ha dato
 * un esito valido (rete, risposta vuota/non valida, eccezione):
 * stato onesto e messaggio NON perso — Nicola lo vede e puo'
 * riprovare; nessun ripiego locale visibile (direttiva 17:23,
 * supersede il ripiego visibile del lotto 685).
 */
fun geminiFailedText(): String =
    "Gemini non ha risposto: il messaggio non e' stato analizzato. Riprova tra poco."

/** Escape JSON minimo (stesso criterio del 657, file separato per non toccare il vision). */
private fun jsonEscapeText(s: String): String = buildString {
    for (c in s) when (c) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> if (c < ' ') append(String.format("\\u%04x", c.code)) else append(c)
    }
}

/**
 * Body generateContent per il SOLO testo: prompt + messaggio di
 * Nicola, uscita JSON forzata. Testo vuoto = null: mai una
 * chiamata a vuoto.
 */
fun buildGeminiTextRequestJson(userText: String?): String? {
    val text = userText?.trim().orEmpty()
    if (text.isEmpty()) return null
    return "{" +
        "\"contents\":[{\"parts\":[" +
        "{\"text\":\"${jsonEscapeText(GEMINI_TEXT_PROMPT)}\"}," +
        "{\"text\":\"${jsonEscapeText(text)}\"}" +
        "]}]," +
        "\"generationConfig\":{\"temperature\":0,\"responseMimeType\":\"application/json\"}" +
        "}"
}

enum class GeminiTextStatus { FOUND, NETWORK_ERROR, API_ERROR, UNREADABLE, NO_ITEMS }

/** Una voce interpretata da Gemini: SOLO nome e quantita' (mai valori). */
data class GeminiTextItem(val name: String, val grams: Double?)

data class GeminiTextResult(
    val status: GeminiTextStatus,
    val items: List<GeminiTextItem>,
)

/**
 * Parsa la risposta generateContent (stesso contenitore del 657:
 * candidates[0].content.parts[].text col JSON strutturato).
 * Esiti onesti e distinti: corpo assente = NETWORK_ERROR; campo
 * «error» = API_ERROR (mai il messaggio grezzo); testo non JSON =
 * UNREADABLE; nessuna voce valida = NO_ITEMS. Voci senza nome
 * sono scartate voce per voce; grammi assenti o non validi
 * (<= 0/NaN) restano null (quantita' proposta dichiarata, come
 * nell'analisi locale).
 * Qualunque campo valori presente nella risposta viene IGNORATO:
 * i valori li danno solo database privato e Open Food Facts.
 */
fun parseGeminiTextResponse(json: String?): GeminiTextResult {
    if (json == null) return GeminiTextResult(GeminiTextStatus.NETWORK_ERROR, emptyList())
    val root = try { OffJson.parse(json) as? Map<*, *> } catch (e: Exception) { null }
        ?: return GeminiTextResult(GeminiTextStatus.UNREADABLE, emptyList())
    if (root["error"] is Map<*, *>) return GeminiTextResult(GeminiTextStatus.API_ERROR, emptyList())
    val candidates = root["candidates"] as? List<*> ?: emptyList<Any?>()
    val content = (candidates.firstOrNull() as? Map<*, *>)?.get("content") as? Map<*, *>
    val parts = content?.get("parts") as? List<*> ?: emptyList<Any?>()
    val text = parts.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
        .joinToString("") { it }.trim()
        .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    if (text.isEmpty()) return GeminiTextResult(GeminiTextStatus.UNREADABLE, emptyList())
    val inner = try { OffJson.parse(text) as? Map<*, *> } catch (e: Exception) { null }
        ?: return GeminiTextResult(GeminiTextStatus.UNREADABLE, emptyList())
    val rawItems = inner["voci"] as? List<*> ?: emptyList<Any?>()
    val items = rawItems.mapNotNull { raw ->
        val m = raw as? Map<*, *> ?: return@mapNotNull null
        val name = (m["nome"] as? String)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        // Mai-nomi del 612/618: un riferimento («foto», «questo») non
        // diventa un alimento nemmeno se lo propone Gemini.
        if (normalizeFoodText(name) in NON_FOOD_WORDS || isNonFoodPhrase(name)) return@mapNotNull null
        val grams = (m["grammi"] as? Number)?.toDouble()?.takeIf { it > 0.0 && !it.isNaN() }
        GeminiTextItem(name, grams)
    }
    if (items.isEmpty()) return GeminiTextResult(GeminiTextStatus.NO_ITEMS, emptyList())
    return GeminiTextResult(GeminiTextStatus.FOUND, items)
}

data class GeminiTextLines(
    val lines: List<FoodChatLine>,
    val statusText: String,
)

/**
 * Ancoraggio delle voci Gemini alle fonti vere: ogni voce viene
 * cercata nel catalogo integrato con la stessa ricerca
 * dell'analisi locale ([searchFoods]); trovata = valori del
 * database privato/storico; non trovata = riga dichiarata senza
 * valori (il ViewModel fa partire la ricerca Open Food Facts
 * come per l'analisi locale). Quantita' assente = proposta
 * [DEFAULT_PROPOSAL_GRAMS] dichiarata, come nell'analisi locale.
 */
fun applyGeminiTextItems(items: List<GeminiTextItem>, catalog: List<FoodItemRecord>): GeminiTextLines {
    val lines = items.map { item ->
        val match = searchFoods(catalog, item.name).results.firstOrNull()
        FoodChatLine(
            requestedName = item.name,
            quantityG = item.grams ?: DEFAULT_PROPOSAL_GRAMS,
            quantityWasProposed = item.grams == null,
            matched = match,
        )
    }
    val found = lines.count { it.found }
    val names = lines.joinToString(", ") { "${it.requestedName} ${fmtDecIT(it.quantityG)} g" }
    val status = when {
        lines.isEmpty() -> "Gemini non ha riconosciuto alimenti nel testo"
        found == lines.size ->
            "Interpretato da Gemini: $names — valori dal tuo database."
        found == 0 ->
            "Interpretato da Gemini: $names — nessuno nel tuo database: per ciascuno parte la ricerca Open Food Facts (con la tua conferma) o i valori a mano."
        else ->
            "Interpretato da Gemini: $names — $found nel tuo database, ${lines.size - found} da cercare in rete (con conferma) o inserire a mano."
    }
    return GeminiTextLines(lines, status)
}
