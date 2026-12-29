import java.io.File

/**
 * Lotto 949 (sezione B, chirurgia simboli morti, scheda n. 24):
 * prima ondata certa nei file vivi foodchat — simboli top-level con
 * nessun consumatore in src/main e nessun uso nemmeno intra-file
 * (censimento metodo K con usi intra-file conteggiati, lezione 948).
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val root = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat")
    val dead = mapOf(
        "FoodChatLogic.kt" to listOf(
            "catalogProvenanceSummary", "chatTotalsText", "manualPer100Food",
            "withManualValues", "rejectWebProposal", "withQuantity",
            "chatMealCommitId", "commitSaveFailureText", "buildChatMeal",
            "removeChatFood", "updateChatFood", "personalCatalogLines",
            "parseFoodChatWithMeal", "detectComeIeri", "buildComeIeriLines",
            "CHAT_INITIAL_TEXTS"
        ),
        "ChatLabelLogic.kt" to listOf(
            "mergeTwoPhotos", "labelChatLine", "bindLabelLine",
            "parseQuantityBinding", "photoFlowAction", "photoRefusalStatus",
            "removeChatPhoto", "registerChatPhoto", "referencedChatPhoto"
        ),
        "GeminiTextLogic.kt" to listOf(
            "geminiAnalyzingText", "geminiUnavailableText", "geminiFailedText",
            "geminiFailureText", "recordGeminiDiagnostic",
            "buildGeminiTextRequestJson", "parseGeminiTextResponse",
            "applyGeminiTextItems"
        ),
        "GeminiVisionLogic.kt" to listOf(
            "geminiRetryable", "geminiGenerateContentUrl",
            "buildGeminiRequestJson", "parseGeminiResponse"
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
    // I file e i simboli vivi restano.
    val fcl = File(root, "FoodChatLogic.kt").readText()
    check(fcl.contains("fun buildIntegratedCatalog")) { "FoodChatLogic deve restare con buildIntegratedCatalog (viva)" }
    check(fcl.contains("fun parseFoodChat")) { "FoodChatLogic deve restare con parseFoodChat (viva intra-file)" }
    val label = File(root, "ChatLabelLogic.kt").readText()
    check(label.contains("fun classifyPhotoBlocks")) { "ChatLabelLogic deve restare con classifyPhotoBlocks (viva)" }
    check(label.contains("fun ocrBlocksToChatText")) { "ChatLabelLogic deve restare con ocrBlocksToChatText (viva)" }
    val gt = File(root, "GeminiTextLogic.kt").readText()
    check(gt.contains("fun parseGeminiDiagnostic")) { "GeminiTextLogic deve restare con parseGeminiDiagnostic (viva)" }
    val gv = File(root, "GeminiVisionLogic.kt").readText()
    check(gv.contains("fun normalizeGeminiKey")) { "GeminiVisionLogic deve restare con normalizeGeminiKey (viva)" }
    println("RimozioneSimboliMorti949Check OK")
}
