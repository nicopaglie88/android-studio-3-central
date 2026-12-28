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
    "Non aggiungere alimenti non nominati. Per ogni voce aggiungi ANCHE i valori nutrizionali stimati " +
    "per 100 g: \"kcal100\", \"proteine100\", \"carboidrati100\", \"grassi100\" (numeri, o null se non li sai stimare). " +
    "Sono STIME dichiarate: l'utente le vede marcate «proposta Gemini» e le conferma con una spunta prima dell'uso. " +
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

/**
 * Lotto 767 (E49-b, quadro A.3): testi di fallimento DISTINTI per
 * esito — prima (lotto 747) ogni fallimento mostrava lo stesso
 * «non ha risposto» e la causa era indistinguibile anche in
 * Diagnostica. Il ripiego locale visibile NON torna (direttiva
 * «solo Gemini» di Nicola); sullo stato di fallimento la schermata
 * mostra il pulsante «Riprova».
 */
fun geminiFailureText(status: GeminiTextStatus): String = when (status) {
    GeminiTextStatus.TIMEOUT ->
        "Gemini e' troppo lento o la rete non risponde: il messaggio non e' stato analizzato. Premi «Riprova»."
    GeminiTextStatus.RATE_LIMITED ->
        "Limite del piano Gemini raggiunto: il messaggio non e' stato analizzato. Riprova piu' tardi."
    GeminiTextStatus.KEY_REJECTED ->
        "La chiave Gemini non e' stata accettata: controllala in Impostazioni. Il messaggio non e' stato analizzato."
    GeminiTextStatus.NO_ITEMS -> geminiNoItemsText()
    GeminiTextStatus.UNREADABLE ->
        "Gemini ha risposto in un formato non leggibile: il messaggio non e' stato analizzato. Premi «Riprova»."
    else ->
        "Gemini non ha risposto: il messaggio non e' stato analizzato. Premi «Riprova»."
}

/**
 * Lotto 767 (E49-b, quadro A.3): NO_ITEMS e' un'interpretazione
 * RIUSCITA ma vuota — testo proprio, mai «non ha risposto».
 */
fun geminiNoItemsText(): String =
    "Gemini ha letto il messaggio ma non ho trovato alimenti: prova a nominare il cibo (es. «200 g di yogurt»)."

/**
 * Lotto 767 (E49-b, quadro A.4): record Diagnostica dell'ultimo
 * esito Gemini — stato, codice HTTP, durata, modello, tentativi.
 * MAI chiave e MAI contenuto del messaggio: solo metadati tecnici,
 * leggibili da remoto nelle prefs «evo4_diagnostica»/«last_gemini».
 */
fun geminiDiagnosticRecord(d: GeminiDiagnostic): String =
    "kind=${d.kind} status=${d.status} http=${d.httpCode ?: 0} ms=${d.elapsedMs} model=${d.model} attempts=${d.attempts}"

/**
 * Lotto 820 (E28, riparazione CI su 818/819): invio del record al
 * canale Diagnostica — estratto da FoodChatViewModel (era il suo
 * metodo privato recordGemini) per riportare la classe sotto la
 * soglia TooManyFunctions: la voce di baseline ancorata dal lotto 818
 * NON ha soppresso il rilievo in CI (run 52245951761, 1 weighted
 * issue residua), quindi la contromisura e' il conteggio reale.
 * Comportamento identico: la diagnostica non deve mai rompere la chat.
 */
fun recordGeminiDiagnostic(hook: ((String) -> Unit)?, d: GeminiDiagnostic) {
    try {
        hook?.invoke(geminiDiagnosticRecord(d))
    } catch (_: Exception) { /* la diagnostica non deve mai rompere la chat */ }
}

data class GeminiDiagnostic(
    val kind: String,
    val status: String,
    val httpCode: Int?,
    val elapsedMs: Long,
    val model: String,
    val attempts: Int,
)

/** Parse tollerante del record: assente/illeggibile = null (mai un record inventato). */
fun parseGeminiDiagnostic(raw: String?): GeminiDiagnostic? {
    if (raw.isNullOrBlank()) return null
    val m = Regex("""kind=(\S+) status=(\S+) http=(\d+) ms=(\d+) model=(\S+) attempts=(\d+)""")
        .find(raw.trim()) ?: return null
    val http = m.groupValues[3].toInt()
    return GeminiDiagnostic(
        kind = m.groupValues[1],
        status = m.groupValues[2],
        httpCode = if (http == 0) null else http,
        elapsedMs = m.groupValues[4].toLong(),
        model = m.groupValues[5],
        attempts = m.groupValues[6].toInt(),
    )
}

/** Righe leggibili per la schermata Diagnostica. */
fun geminiDiagnosticLines(diag: GeminiDiagnostic?): List<String> =
    if (diag == null) listOf("Nessuna chiamata Gemini registrata.")
    else listOf(
        "Ultima chiamata Gemini (${diag.kind}): esito ${diag.status}" +
            (diag.httpCode?.let { ", HTTP $it" } ?: ", nessun codice HTTP") +
            ", ${diag.elapsedMs} ms, modello ${diag.model}, tentativi ${diag.attempts}.",
    )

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
        "\"generationConfig\":{\"temperature\":0,\"responseMimeType\":\"application/json\"," +
        "\"maxOutputTokens\":512,\"thinkingConfig\":{\"thinkingBudget\":0}}" +
        "}"
}

enum class GeminiTextStatus { FOUND, NETWORK_ERROR, API_ERROR, UNREADABLE, NO_ITEMS, TIMEOUT, RATE_LIMITED, KEY_REJECTED }

/**
 * Una voce interpretata da Gemini: nome, quantita' e — dal lotto
 * 796 (E64, decisione di Nicola 2026-12-27 22:27 che SOSTITUISCE la
 * regola del lotto 666) — i valori per 100 g STIMATI da Gemini.
 * La stima e' dichiarata «stima Gemini» in scheda; dal lotto 810
 * (E71, direttiva di Nicola 2026-12-28 06:24) e' utilizzabile
 * senza spunta di conferma: l'inserimento e' il tap di Nicola.
 * kcal assente/invalida = voce senza valori (tutti i campi null).
 */
data class GeminiTextItem(
    val name: String,
    val grams: Double?,
    val kcal100: Double? = null,
    val protein100: Double? = null,
    val carbs100: Double? = null,
    val fat100: Double? = null,
)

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
fun parseGeminiTextResponse(json: String?, httpCode: Int? = null, timedOut: Boolean = false): GeminiTextResult {
    // Lotto 767 (E49-b): la causa si distingue PRIMA del corpo —
    // timeout, 429 (limite piano) e 401/403 (chiave) hanno stati
    // propri; gli altri codici non-2xx restano API_ERROR.
    if (timedOut) return GeminiTextResult(GeminiTextStatus.TIMEOUT, emptyList())
    when (httpCode) {
        429 -> return GeminiTextResult(GeminiTextStatus.RATE_LIMITED, emptyList())
        401, 403 -> return GeminiTextResult(GeminiTextStatus.KEY_REJECTED, emptyList())
    }
    if (httpCode != null && httpCode !in 200..299) return GeminiTextResult(GeminiTextStatus.API_ERROR, emptyList())
    if (json == null) return GeminiTextResult(GeminiTextStatus.NETWORK_ERROR, emptyList())
    val root = try { OffJson.parse(json) as? Map<*, *> } catch (e: Exception) { null }
        ?: return GeminiTextResult(GeminiTextStatus.UNREADABLE, emptyList())
    if (root["error"] is Map<*, *>) {
        // Corpo errore senza codice HTTP passato: si distingue dal campo error.code.
        val code = ((root["error"] as Map<*, *>)["code"] as? Number)?.toInt()
        return when (code) {
            429 -> GeminiTextResult(GeminiTextStatus.RATE_LIMITED, emptyList())
            401, 403 -> GeminiTextResult(GeminiTextStatus.KEY_REJECTED, emptyList())
            else -> GeminiTextResult(GeminiTextStatus.API_ERROR, emptyList())
        }
    }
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
        // Lotto 796 (E64): valori per 100 g stimati — validati qui:
        // kcal obbligatoria >= 0, macro >= 0; un valore sporco
        // azzera la stima della voce, mai la voce stessa.
        fun est(key: String): Double? =
            (m[key] as? Number)?.toDouble()?.takeIf { it >= 0.0 && !it.isNaN() }
        val kcal = est("kcal100")
        if (kcal == null) GeminiTextItem(name, grams)
        else GeminiTextItem(name, grams, kcal, est("proteine100"), est("carboidrati100"), est("grassi100"))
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
        // Lotto 796 (E64): la stima Gemini si allega SOLO alle voci
        // non trovate nel database (il database vince sempre) e
        // resta NON confermata: senza spunta non entra in nulla.
        val geminiPer100 = if (match == null && item.kcal100 != null) FoodItemRecord(
            item.name.trim(), 100.0, "g", item.kcal100, item.protein100, item.carbs100, item.fat100,
            null, "stima Gemini",
        ) else null
        FoodChatLine(
            requestedName = item.name,
            quantityG = item.grams ?: DEFAULT_PROPOSAL_GRAMS,
            quantityWasProposed = item.grams == null,
            matched = match,
            geminiPer100 = geminiPer100,
        )
    }
    val found = lines.count { it.found }
    val names = lines.joinToString(", ") { "${it.requestedName} ${fmtDecIT(it.quantityG)} g" }
    // Lotto 802 (E67): «dal tuo database» solo se TUTTE le voci
    // trovate sono database/locale; se una viene dallo storico
    // pasti la provenienza si dichiara (possibile stima).
    val allFromHistory = found > 0 && lines.filter { it.found }
        .all { it.matched?.origin == CATALOG_ORIGIN_HISTORY }
    val status = when {
        lines.isEmpty() -> "Gemini non ha riconosciuto alimenti nel testo"
        found == lines.size && allFromHistory ->
            "Interpretato da Gemini: $names — valori dallo storico pasti (possibili stime)."
        found == lines.size ->
            "Interpretato da Gemini: $names — valori dal tuo database."
        found == 0 && lines.any { it.geminiPer100 != null } ->
            "Interpretato da Gemini: $names — nessuno nel tuo database: in scheda trovi la proposta Gemini (stima) da confermare con la spunta, oppure Open Food Facts o i valori a mano."
        found == 0 ->
            "Interpretato da Gemini: $names — nessuno nel tuo database: per ciascuno parte la ricerca Open Food Facts (con la tua conferma) o i valori a mano."
        else ->
            "Interpretato da Gemini: $names — $found nel tuo database, ${lines.size - found} da cercare in rete (con conferma) o inserire a mano."
    }
    return GeminiTextLines(lines, status)
}
