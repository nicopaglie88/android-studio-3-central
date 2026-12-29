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


data class GeminiTextLines(
    val lines: List<FoodChatLine>,
    val statusText: String,
)

