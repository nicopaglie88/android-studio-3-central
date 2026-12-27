package it.evoluzione.evo4.ui.foodchat

import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients

/**
 * Lotto 657 (E4, LOTTO C — domanda di Nicola del 2026-12-26 18:58
 * «se non e' nel database? La chat non si puo' collegare a Gemini
 * o ChatGPT?»): LETTURA FOTO VIA GEMINI come SECONDO LIVELLO della
 * chat foto, dopo la rotta codice a barre -> Open Food Facts
 * (lotto 655) e PRIMA dell'OCR tabella integrato.
 *
 * Scelte dichiarate a Nicola e registrate in FRONTI:
 * - ChatGPT escluso: API a pagamento, fuori dalla regola E17
 *   (servizi gratuiti e durevoli negli account di Nicola).
 * - Gemini via API AI Studio col piano GRATUITO e con la CHIAVE
 *   DI NICOLA: la chiave sta solo sul telefono (Impostazioni,
 *   SharedPreferences dedicate), mai nel repo, mai nei log.
 *   Modello: fino alla 1001 l'alias «gemini-flash-latest»; dal
 *   lotto 766 (E49) modelli FISSATI separati testo/foto
 *   (GEMINI_TEXT_MODEL / GEMINI_VISION_MODEL): l'alias si e'
 *   rivelato lento e instabile (diagnosi chat 1, 2026-12-27).
 * - La foto viene inviata ai server Google: dichiarato in
 *   Impostazioni accanto al campo chiave.
 * - Senza chiave, senza rete, chiave rifiutata o risposta senza
 *   valori: si scende al livello OCR attuale SENZA blocchi e
 *   senza dichiarazioni allarmistiche (decide il ViewModel).
 * - L'esito e' una PROPOSTA come le altre fonti, con la fonte
 *   dichiarata «letta da Gemini»: entra nel pasto solo col solito
 *   legame quantita' + salvataggio.
 * Nessuna rete in questo file: l'HTTP e' iniettato dal chiamante
 * via [GeminiVisionFetcher]; la chiave viaggia SOLO nell'header
 * della richiesta (x-goog-api-key), mai nell'URL e mai nel body.
 */

/**
 * Esito grezzo di UNA chiamata generateContent (lotto 766, E49):
 * corpo (null = nessun corpo letto), codice HTTP (null = la
 * risposta non e' mai arrivata) e flag timeout. Prima il fetcher
 * tornava solo String? e ogni fallimento collassava in null:
 * timeout, 429 e chiave rifiutata erano indistinguibili.
 */
data class GeminiHttpOutcome(
    val body: String?,
    val httpCode: Int?,
    val timedOut: Boolean,
)

/** Invia la richiesta generateContent per [model]; l'esito e' un [GeminiHttpOutcome]. */
fun interface GeminiVisionFetcher {
    suspend fun generateJson(apiKey: String, requestJson: String, model: String): GeminiHttpOutcome
}

/**
 * Lotto 766 (E49, diagnosi chat 1 dimostrata): modelli FISSATI,
 * mai alias mobili. L'alias «gemini-flash-latest» usato fino alla
 * 1001 punta a un modello preview con pensiero attivo ed e'
 * lentissimo/instabile (2 timeout su 2 a >60 s misurati); il lite
 * fissato risponde in ~1,4 s con zero thoughts. Testo e foto hanno
 * costanti separate: il testo vuole il lite, la lettura foto il
 * modello vision diretto.
 */
const val GEMINI_TEXT_MODEL: String = "gemini-3.1-flash-lite"
const val GEMINI_VISION_MODEL: String = "gemini-3-flash-preview"

/** Timeout del fetcher Gemini (lotto 766): connessione 15 s, lettura 20 s. */
const val GEMINI_CONNECT_TIMEOUT_MS: Int = 15_000
const val GEMINI_READ_TIMEOUT_MS: Int = 20_000

/** Tentativi totali per il testo: 1 chiamata + 1 retry (solo esiti ritentabili). */
const val GEMINI_MAX_ATTEMPTS: Int = 2

/**
 * Policy di retry (lotto 766, quadro A.2): si ritenta SOLO su
 * timeout, rete assente (nessun codice, nessun corpo) o 5xx.
 * MAI su 4xx (429 limite piano, 401/403 chiave: ritentare non
 * cambia l'esito e brucia quota).
 */
fun geminiRetryable(httpCode: Int?, timedOut: Boolean, noBody: Boolean): Boolean = when {
    timedOut -> true
    httpCode == null -> noBody
    httpCode >= 500 -> true
    else -> false
}

/** Endpoint REST Gemini (v1beta) per [model]: la chiave NON va qui, va in header. */
fun geminiGenerateContentUrl(model: String): String =
    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

const val GEMINI_PROMPT: String =
    "Leggi questa foto di un prodotto alimentare o della sua etichetta nutrizionale. " +
    "Rispondi SOLO con un oggetto JSON, senza testo intorno, con questi campi: " +
    "\"nome\" (nome del prodotto, o null se non lo leggi), " +
    "\"kcal\", \"proteine_g\", \"carboidrati_g\", \"grassi_g\", \"zuccheri_g\", \"fibre_g\", \"sale_g\" " +
    "con i valori nutrizionali PER 100 g letti dall'etichetta (numeri, punto decimale). " +
    "Se un valore non e' leggibile metti null; se la tabella non e' leggibile metti null a tutti i valori. " +
    "Non inventare valori che non vedi."

/** Chiave plausibile: non vuota, senza spazi, lunghezza minima. Mai loggata. */
fun normalizeGeminiKey(raw: String?): String? {
    val key = raw?.trim().orEmpty()
    if (key.length < 20 || key.any { it.isWhitespace() }) return null
    return key
}

fun geminiKeyStatusText(hasKey: Boolean): String =
    if (hasKey) "Chiave Gemini salvata: la chat foto puo' chiedere a Gemini di leggere le foto che il codice a barre non risolve."
    else "Nessuna chiave Gemini: la chat foto usa codice a barre e lettura sul telefono. La chiave gratuita si crea in Google AI Studio col tuo account Google."

/** Escape JSON minimo per costruire il body senza dipendenze. */
private fun jsonEscape(s: String): String = buildString {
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
 * Body generateContent: prompt + immagine inline (base64) e uscita
 * JSON forzata (responseMimeType). Immagine assente/vuota = null:
 * senza foto la chiamata non ha senso, mai una chiamata a vuoto.
 */
fun buildGeminiRequestJson(imageBase64: String?, mimeType: String?): String? {
    val data = imageBase64?.trim().orEmpty()
    if (data.isEmpty()) return null
    val mime = mimeType?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
    return "{" +
        "\"contents\":[{\"parts\":[" +
        "{\"text\":\"${jsonEscape(GEMINI_PROMPT)}\"}," +
        "{\"inlineData\":{\"mimeType\":\"$mime\",\"data\":\"${jsonEscape(data)}\"}}" +
        "]}]," +
        "\"generationConfig\":{\"temperature\":0,\"responseMimeType\":\"application/json\"}" +
        "}"
}

enum class GeminiVisionStatus { FOUND, NETWORK_ERROR, API_ERROR, UNREADABLE, NO_VALUES }

data class GeminiVisionResult(
    val status: GeminiVisionStatus,
    /** Proposta (nome + valori per 100 g) se FOUND, altrimenti null. */
    val proposal: LabelPhotoProposal?,
    val statusText: String,
)

/** Testo della proposta Gemini: fonte dichiarata, valori per 100 g. */
fun geminiProposalStatusText(proposal: LabelPhotoProposal): String {
    val n = proposal.nutrients
    val parts = mutableListOf<String>()
    n.kcalPer100?.let { parts += "${fmtDecIT(it)} kcal" }
    n.proteinG?.let { parts += "P ${fmtDecIT(it)} g" }
    n.carbsG?.let { parts += "C ${fmtDecIT(it)} g" }
    n.fatG?.let { parts += "G ${fmtDecIT(it)} g" }
    return "Letta da Gemini: «${proposal.displayName}» — ${parts.joinToString(" · ")} per 100 g. " +
        "Scrivi la quantita' (es. «200 grammi di questo») per aggiungerla al pasto."
}

/**
 * Parsa la risposta generateContent: candidates[0].content.parts[].text
 * contiene il JSON strutturato richiesto. Errori dichiarati distinti:
 * corpo assente = NETWORK_ERROR; campo «error» = API_ERROR (solo il
 * codice numerico, mai il messaggio grezzo ne' la chiave); testo non
 * JSON o senza kcal utilizzabili = UNREADABLE/NO_VALUES. Valori
 * negativi/NaN scartati campo per campo, mai inventati.
 */
fun parseGeminiResponse(json: String?): GeminiVisionResult {
    if (json == null) {
        return GeminiVisionResult(GeminiVisionStatus.NETWORK_ERROR, null,
            "Gemini non ha risposto (connessione): provo con la lettura della tabella sul telefono.")
    }
    val root = try { OffJson.parse(json) as? Map<*, *> } catch (e: Exception) { null }
        ?: return GeminiVisionResult(GeminiVisionStatus.UNREADABLE, null,
            "Risposta Gemini non leggibile: provo con la lettura della tabella sul telefono.")
    (root["error"] as? Map<*, *>)?.let { err ->
        val code = (err["code"] as? Number)?.toInt()
        return GeminiVisionResult(GeminiVisionStatus.API_ERROR, null,
            "Gemini ha rifiutato la richiesta${code?.let { " (codice $it)" } ?: ""}: provo con la lettura della tabella sul telefono.")
    }
    val candidates = root["candidates"] as? List<*> ?: emptyList<Any?>()
    val content = (candidates.firstOrNull() as? Map<*, *>)?.get("content") as? Map<*, *>
    val parts = content?.get("parts") as? List<*> ?: emptyList<Any?>()
    val text = parts.mapNotNull { (it as? Map<*, *>)?.get("text") as? String }
        .joinToString("") { it }.trim()
        .removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    if (text.isEmpty()) {
        return GeminiVisionResult(GeminiVisionStatus.UNREADABLE, null,
            "Gemini non ha restituito valori per questa foto: provo con la lettura della tabella sul telefono.")
    }
    val inner = try { OffJson.parse(text) as? Map<*, *> } catch (e: Exception) { null }
        ?: return GeminiVisionResult(GeminiVisionStatus.UNREADABLE, null,
            "Risposta Gemini non strutturata: provo con la lettura della tabella sul telefono.")
    fun num(key: String): Double? = (inner[key] as? Number)?.toDouble()
        ?.takeIf { it >= 0.0 && !it.isNaN() }
    val kcal = num("kcal")
        ?: return GeminiVisionResult(GeminiVisionStatus.NO_VALUES, null,
            "Gemini non ha letto valori utilizzabili da questa foto: provo con la lettura della tabella sul telefono.")
    val nutrients = LabelNutrients(
        kcalPer100 = kcal,
        proteinG = num("proteine_g"),
        carbsG = num("carboidrati_g"),
        sugarsG = num("zuccheri_g"),
        fatG = num("grassi_g"),
        saturatedFatG = null,
        fiberG = num("fibre_g"),
        saltG = num("sale_g"),
        portionGrams = null,
    )
    val name = (inner["nome"] as? String)?.trim()?.takeIf { it.isNotEmpty() }
    val proposal = LabelPhotoProposal(name, nutrients)
    return GeminiVisionResult(GeminiVisionStatus.FOUND, proposal, geminiProposalStatusText(proposal))
}
