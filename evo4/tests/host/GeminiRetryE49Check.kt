// Lotto 766+767 (E49, fuga T6-01, metodo N): test di regressione
// scritto PRIMA della correzione. Sul codice pre-correzione questo
// file non compila (modelli fissati, stati distinti e record
// Diagnostica non esistono) = rosso atteso.
import it.evoluzione.evo4.ui.foodchat.GEMINI_READ_TIMEOUT_MS
import it.evoluzione.evo4.ui.foodchat.GEMINI_TEXT_MODEL
import it.evoluzione.evo4.ui.foodchat.GEMINI_VISION_MODEL
import it.evoluzione.evo4.ui.foodchat.GeminiDiagnostic
import it.evoluzione.evo4.ui.foodchat.GeminiTextStatus
import it.evoluzione.evo4.ui.foodchat.buildGeminiTextRequestJson
import it.evoluzione.evo4.ui.foodchat.geminiDiagnosticRecord
import it.evoluzione.evo4.ui.foodchat.geminiFailureText
import it.evoluzione.evo4.ui.foodchat.geminiGenerateContentUrl
import it.evoluzione.evo4.ui.foodchat.geminiNoItemsText
import it.evoluzione.evo4.ui.foodchat.geminiRetryable
import it.evoluzione.evo4.ui.foodchat.parseGeminiDiagnostic
import it.evoluzione.evo4.ui.foodchat.parseGeminiTextResponse

fun main() {
    // Modelli FISSATI, mai alias mobili (diagnosi chat 1).
    check(GEMINI_TEXT_MODEL == "gemini-3.1-flash-lite") { "modello testo: $GEMINI_TEXT_MODEL" }
    check(GEMINI_VISION_MODEL == "gemini-3-flash-preview") { "modello foto: $GEMINI_VISION_MODEL" }
    check(!GEMINI_TEXT_MODEL.contains("latest") && !GEMINI_VISION_MODEL.contains("latest")) { "nessun alias latest" }
    check(geminiGenerateContentUrl(GEMINI_TEXT_MODEL).contains("/models/gemini-3.1-flash-lite:")) { "URL testo col modello fissato" }
    check(geminiGenerateContentUrl(GEMINI_VISION_MODEL).contains("/models/gemini-3-flash-preview:")) { "URL foto col modello fissato" }
    check(!geminiGenerateContentUrl(GEMINI_TEXT_MODEL).contains("key")) { "chiave mai in URL" }
    // Body testo: thinking spento e tetto token (niente pensieri lenti).
    val body = buildGeminiTextRequestJson("200g yogurt greco")!!
    check(body.contains("\"thinkingBudget\":0")) { "thinking off nel body: $body" }
    check(body.contains("\"maxOutputTokens\":512")) { "tetto token nel body: $body" }
    // Timeout di lettura ~20 s (non piu' 30).
    check(GEMINI_READ_TIMEOUT_MS == 20_000) { "readTimeout: $GEMINI_READ_TIMEOUT_MS" }
    // Policy retry: 1 ritentativo su timeout/rete/5xx, MAI su 4xx.
    check(geminiRetryable(httpCode = null, timedOut = true, noBody = true)) { "timeout ritentabile" }
    check(geminiRetryable(httpCode = null, timedOut = false, noBody = true)) { "rete assente ritentabile" }
    check(geminiRetryable(httpCode = 503, timedOut = false, noBody = false)) { "5xx ritentabile" }
    check(!geminiRetryable(httpCode = 429, timedOut = false, noBody = false)) { "429 mai ritentato" }
    check(!geminiRetryable(httpCode = 403, timedOut = false, noBody = false)) { "403 mai ritentato" }
    check(!geminiRetryable(httpCode = 200, timedOut = false, noBody = false)) { "200 non ritentato" }
    // Stati distinti dal codice HTTP / timeout.
    check(parseGeminiTextResponse(null, httpCode = null, timedOut = true).status == GeminiTextStatus.TIMEOUT) { "timeout distinto" }
    check(parseGeminiTextResponse("{\"error\":{\"code\":429}}", httpCode = 429).status == GeminiTextStatus.RATE_LIMITED) { "429 distinto" }
    check(parseGeminiTextResponse("{\"error\":{\"code\":403}}", httpCode = 403).status == GeminiTextStatus.KEY_REJECTED) { "403 = chiave" }
    check(parseGeminiTextResponse("{\"error\":{\"code\":401}}", httpCode = 401).status == GeminiTextStatus.KEY_REJECTED) { "401 = chiave" }
    check(parseGeminiTextResponse("{\"error\":{\"code\":500}}", httpCode = 500).status == GeminiTextStatus.API_ERROR) { "500 = API" }
    check(parseGeminiTextResponse(null).status == GeminiTextStatus.NETWORK_ERROR) { "null = rete" }
    // NO_ITEMS: testo proprio, mai «non ha risposto».
    val noItems = parseGeminiTextResponse("{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"{\\\"voci\\\":[]}\"}]}}]}")
    check(noItems.status == GeminiTextStatus.NO_ITEMS) { "voci vuote = NO_ITEMS" }
    check(!geminiNoItemsText().contains("non ha risposto")) { "NO_ITEMS testo proprio: ${geminiNoItemsText()}" }
    check(geminiNoItemsText().contains("non ho trovato alimenti")) { "NO_ITEMS onesto" }
    // Testi di fallimento distinti e onesti.
    val tTimeout = geminiFailureText(GeminiTextStatus.TIMEOUT)
    val tRate = geminiFailureText(GeminiTextStatus.RATE_LIMITED)
    val tKey = geminiFailureText(GeminiTextStatus.KEY_REJECTED)
    check(tTimeout.contains("lento") || tTimeout.contains("rete")) { "testo timeout: $tTimeout" }
    check(tRate.lowercase().contains("limite")) { "testo 429: $tRate" }
    check(tKey.contains("chiave")) { "testo chiave: $tKey" }
    check(setOf(tTimeout, tRate, tKey).size == 3) { "tre testi distinti" }
    // Record Diagnostica: stato/HTTP/ms/modello/tentativi, mai chiave ne' contenuto.
    val rec = geminiDiagnosticRecord(GeminiDiagnostic(kind = "text", status = GeminiTextStatus.TIMEOUT.name, httpCode = null, elapsedMs = 20123, model = GEMINI_TEXT_MODEL, attempts = 2))
    check(rec.contains("status=TIMEOUT") && rec.contains("ms=20123") && rec.contains("model=gemini-3.1-flash-lite") && rec.contains("attempts=2")) { "record completo: $rec" }
    check(!rec.contains("yogurt")) { "record senza contenuto del messaggio" }
    val parsed = parseGeminiDiagnostic(rec)
    check(parsed != null && parsed.status == "TIMEOUT" && parsed.attempts == 2 && parsed.model == GEMINI_TEXT_MODEL) { "record rileggibile: $parsed" }
    check(parseGeminiDiagnostic(null) == null && parseGeminiDiagnostic("spazzatura") == null) { "record assente/illeggibile = null onesto" }
    println("GeminiRetryE49Check OK")
}
