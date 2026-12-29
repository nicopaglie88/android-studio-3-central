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

/** Chiave plausibile: non vuota, senza spazi, lunghezza minima. Mai loggata. */
fun normalizeGeminiKey(raw: String?): String? {
    val key = raw?.trim().orEmpty()
    if (key.length < 20 || key.any { it.isWhitespace() }) return null
    return key
}

fun geminiKeyStatusText(hasKey: Boolean): String =
    if (hasKey) "Chiave Gemini salvata: la chat foto puo' chiedere a Gemini di leggere le foto che il codice a barre non risolve."
    else "Nessuna chiave Gemini: la chat foto usa codice a barre e lettura sul telefono. La chiave gratuita si crea in Google AI Studio col tuo account Google."

enum class GeminiVisionStatus { FOUND, NETWORK_ERROR, API_ERROR, UNREADABLE, NO_VALUES }

