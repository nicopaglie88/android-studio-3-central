import java.io.File

/**
 * Lotto 951 (sezione B, chirurgia simboli morti ondata 3, scheda n. 24):
 * simboli top-level resi orfani dall'ondata 2 (lotto 950), con nessun
 * consumatore in src/main e nessun uso nemmeno intra-file (censimento
 * metodo K con usi intra-file conteggiati, lezione 948). Include
 * chatTotalKcal: viva al giro 950 (intra=3), orfana dopo la rimozione
 * dei suoi consumatori nell'ondata 2 — ricensita morta in questo giro.
 * Piu' la cascata a punto fisso: nessun privato orfano deve restare
 * (classe CI 949). Scritto PRIMA della rimozione (rosso atteso).
 */
fun main() {
    val root = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat")
    val dead = mapOf(
        "FoodChatLogic.kt" to listOf(
            "DEFAULT_PROPOSAL_GRAMS", "isNonFoodPhrase", "FoodChatParse",
            "splitQuantityBlocks", "stripNutrientDescriptors", "chatTotalKcal"
        ),
        "GeminiTextLogic.kt" to listOf(
            "GeminiTextStatus", "GeminiTextItem"
        ),
        "GeminiVisionLogic.kt" to listOf(
            "GeminiVisionStatus"
        )
    )
    for ((file, names) in dead) {
        val text = File(root, file).readText()
        for (n in names) {
            check(!Regex("""\b""" + Regex.escape(n) + """\b""").containsMatchIn(text)) {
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
    val label = File(root, "ChatLabelLogic.kt").readText()
    check(label.contains("fun classifyPhotoBlocks")) { "ChatLabelLogic deve restare con classifyPhotoBlocks (viva)" }
    check(label.contains("fun ocrBlocksToChatText")) { "ChatLabelLogic deve restare con ocrBlocksToChatText (viva)" }
    println("RimozioneSimboliMorti951Check OK")
}
