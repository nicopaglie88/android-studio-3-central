import it.evoluzione.evo4.ui.foodchat.*

/**
 * Lotto 657 (LOTTO C, Gemini vision secondo livello foto).
 * Dati: risposta nel formato documentato dell'API Gemini
 * (candidates/content/parts/text) con dentro il JSON strutturato
 * coi valori VERI del vasetto di campo (per 100 g: 68 kcal ·
 * P 12,4 · C 3,5 · G 0,4 — gli stessi dell'etichetta fisica e di
 * Open Food Facts per l'EAN 4061459025613).
 */
fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("657: $msg") }

fun main() {
    // --- Richiesta: prompt + immagine inline + uscita JSON ---
    val req = buildGeminiRequestJson("QUJD", "image/jpeg")!!
    check(req.contains("\"inlineData\""), "inlineData presente")
    check(req.contains("\"data\":\"QUJD\""), "base64 nella richiesta")
    check(req.contains("\"mimeType\":\"image/jpeg\""), "mime nella richiesta")
    check(req.contains("responseMimeType"), "uscita JSON forzata")
    check(req.contains("PER 100 g"), "prompt chiede valori per 100 g")
    check(!req.contains("key="), "mai chiave nell'URL/body costruito")
    check(buildGeminiRequestJson(null, "image/jpeg") == null, "senza immagine nessuna richiesta")
    check(buildGeminiRequestJson("  ", "image/jpeg") == null, "immagine vuota = nessuna richiesta")
    // Lotto 766 (E49): check aggiornato (classe test obsoleto) — il
    // modello unico GEMINI_MODEL non esiste piu': endpoint col
    // modello vision fissato, passato come argomento.
    check(geminiGenerateContentUrl(GEMINI_VISION_MODEL).contains(GEMINI_VISION_MODEL), "endpoint col modello")
    check(!geminiGenerateContentUrl(GEMINI_VISION_MODEL).contains("key"), "endpoint senza chiave")

    // --- Chiave: validazione senza mai esporla ---
    check(normalizeGeminiKey("  AIzaSyEsempioChiaveLunga123456  ") == "AIzaSyEsempioChiaveLunga123456", "chiave ripulita")
    check(normalizeGeminiKey("corta") == null, "chiave corta rifiutata")
    check(normalizeGeminiKey("chiave con spazi lunghissima") == null, "chiave con spazi rifiutata")
    check(normalizeGeminiKey(null) == null, "chiave assente = livello saltato")
    check(geminiKeyStatusText(true).contains("salvata"), "stato chiave presente")
    check(geminiKeyStatusText(false).contains("Nessuna chiave"), "stato chiave assente")

    // --- Risposta FOUND coi valori veri del vasetto ---
    val okJson = """{"candidates":[{"content":{"parts":[{"text":"{\"nome\":\"Milsani Protein Pfirsich Maracuja\",\"kcal\":68,\"proteine_g\":12.4,\"carboidrati_g\":3.5,\"grassi_g\":0.4,\"zuccheri_g\":3.0,\"fibre_g\":null,\"sale_g\":0.13}"}]},"finishReason":"STOP"}]}"""
    val ok = parseGeminiResponse(okJson)
    check(ok.status == GeminiVisionStatus.FOUND, "FOUND atteso, era ${ok.status}")
    val p = ok.proposal!!
    check(p.name == "Milsani Protein Pfirsich Maracuja", "nome letto: ${p.name}")
    check(p.nutrients.kcalPer100 == 68.0, "kcal 68: ${p.nutrients.kcalPer100}")
    check(p.nutrients.proteinG == 12.4, "P 12,4")
    check(p.nutrients.carbsG == 3.5, "C 3,5")
    check(p.nutrients.fatG == 0.4, "G 0,4")
    check(p.nutrients.sugarsG == 3.0, "zuccheri 3,0")
    check(p.nutrients.fiberG == null, "fibre assenti = null, mai inventate")
    check(ok.statusText.startsWith("Letta da Gemini:"), "fonte dichiarata: ${ok.statusText}")
    // Legame quantita' come le altre proposte etichetta: 200 g esatti.
    val line = bindLabelLine(labelChatLine(p), 200.0, null)
    check(line.quantityG == 200.0, "binding 200 g")
    check(kotlin.math.abs((line.caloriesKcal ?: -1.0) - 136.0) < 0.001, "200 g = 136 kcal: ${line.caloriesKcal}")

    // --- Recinzioni markdown tollerate ---
    val fenced = """{"candidates":[{"content":{"parts":[{"text":"```json\n{\"nome\":null,\"kcal\":50,\"proteine_g\":null,\"carboidrati_g\":null,\"grassi_g\":null}\n```"}]}}]}"""
    val f = parseGeminiResponse(fenced)
    check(f.status == GeminiVisionStatus.FOUND && f.proposal!!.name == null, "fences tollerate, nome null onesto")

    // --- Casi onesti: mai valori inventati, sempre ripiego dichiarato ---
    check(parseGeminiResponse(null).status == GeminiVisionStatus.NETWORK_ERROR, "null = NETWORK_ERROR")
    val apiErr = parseGeminiResponse("""{"error":{"code":400,"message":"API key not valid","status":"INVALID_ARGUMENT"}}""")
    check(apiErr.status == GeminiVisionStatus.API_ERROR, "error = API_ERROR")
    check(apiErr.statusText.contains("400"), "codice dichiarato")
    check(!apiErr.statusText.contains("API key not valid"), "messaggio grezzo mai riportato")
    check(parseGeminiResponse("non json").status == GeminiVisionStatus.UNREADABLE, "non JSON = UNREADABLE")
    check(parseGeminiResponse("""{"candidates":[]}""").status == GeminiVisionStatus.UNREADABLE, "nessun candidato = UNREADABLE")
    val noValues = parseGeminiResponse("""{"candidates":[{"content":{"parts":[{"text":"{\"nome\":\"X\",\"kcal\":null}"}]}}]}""")
    check(noValues.status == GeminiVisionStatus.NO_VALUES, "kcal null = NO_VALUES")
    val negative = parseGeminiResponse("""{"candidates":[{"content":{"parts":[{"text":"{\"kcal\":-5}"}]}}]}""")
    check(negative.status == GeminiVisionStatus.NO_VALUES, "kcal negativa scartata = NO_VALUES")
    println("GeminiVision657Check OK")
}
