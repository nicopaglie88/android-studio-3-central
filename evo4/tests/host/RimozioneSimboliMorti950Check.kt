import java.io.File

/**
 * Lotto 950 (sezione B, chirurgia simboli morti ondata 2, scheda n. 24):
 * simboli top-level con nessun consumatore in src/main e nessun uso
 * nemmeno intra-file (censimento metodo K con usi intra-file conteggiati,
 * lezione 948), piu' i 3 privati resi orfani dal lotto 949 che hanno
 * fatto fallire la CI 949 allo step detekt (UnusedPrivateMember:
 * validNonNegative, jsonEscapeText, jsonEscape di GeminiVisionLogic).
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val root = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat")
    val dead = mapOf(
        "FoodChatLogic.kt" to listOf(
            "parseFoodChat", "chatTotalProtein", "chatTotalCarbs",
            "chatTotalFat", "allLinesWithoutValues", "emptyMealBlockText",
            "FoodChatMealResult", "FoodChatMealParse", "ComeIeriDetection",
            "ComeIeriResult", "validNonNegative"
        ),
        "ChatLabelLogic.kt" to listOf(
            "LABEL_UNREADABLE_TEXT", "QuantityBinding", "ChatPhoto",
            "PhotoFlowAction", "PHOTO_NO_TABLE_STOP_TEXT"
        ),
        "GeminiTextLogic.kt" to listOf(
            "GEMINI_TEXT_PROMPT", "geminiNoItemsText", "geminiDiagnosticRecord",
            "GeminiTextResult", "GeminiTextLines", "jsonEscapeText"
        ),
        "GeminiVisionLogic.kt" to listOf(
            "GEMINI_CONNECT_TIMEOUT_MS", "GEMINI_READ_TIMEOUT_MS",
            "GEMINI_MAX_ATTEMPTS", "GEMINI_PROMPT", "GeminiVisionResult",
            "geminiProposalStatusText", "jsonEscape"
        )
    )
    for ((file, names) in dead) {
        val text = File(root, file).readText()
        for (n in names) {
            check(!Regex("""(?m)^.*\b""" + Regex.escape(n) + """\b""").containsMatchIn(text)) {
                "$file cita ancora il simbolo morto $n"
            }
        }
    }
    // Nessun privato orfano deve restare nei 4 file (classe CI 949):
    // ogni dichiarazione private deve avere almeno un uso oltre la dichiarazione.
    for (file in listOf("FoodChatLogic.kt", "ChatLabelLogic.kt", "GeminiTextLogic.kt", "GeminiVisionLogic.kt")) {
        val text = File(root, file).readText()
        val decls = Regex("""(?m)^private\s+(?:fun|val|const\s+val|data\s+class|class|object)\s+([A-Za-z_][A-Za-z0-9_]*)""").findAll(text)
        for (d in decls) {
            val n = d.groupValues[1]
            val uses = Regex("""\b""" + Regex.escape(n) + """\b""").findAll(text).count()
            check(uses > 1) { "$file: privato $n orfano (usi=$uses) — classe CI 949" }
        }
    }
    // I file e i simboli vivi restano.
    val fcl = File(root, "FoodChatLogic.kt").readText()
    check(fcl.contains("fun buildIntegratedCatalog")) { "FoodChatLogic deve restare con buildIntegratedCatalog (viva)" }
    check(fcl.contains("fun chatTotalKcal")) { "FoodChatLogic deve restare con chatTotalKcal (intra=3, non morta)" }
    val label = File(root, "ChatLabelLogic.kt").readText()
    check(label.contains("fun classifyPhotoBlocks")) { "ChatLabelLogic deve restare con classifyPhotoBlocks (viva)" }
    check(label.contains("fun ocrBlocksToChatText")) { "ChatLabelLogic deve restare con ocrBlocksToChatText (viva)" }
    val gt = File(root, "GeminiTextLogic.kt").readText()
    check(gt.contains("fun parseGeminiDiagnostic")) { "GeminiTextLogic deve restare con parseGeminiDiagnostic (viva)" }
    val gv = File(root, "GeminiVisionLogic.kt").readText()
    check(gv.contains("fun normalizeGeminiKey")) { "GeminiVisionLogic deve restare con normalizeGeminiKey (viva)" }
    println("RimozioneSimboliMorti950Check OK")
}
