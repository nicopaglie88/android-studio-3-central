import java.io.File

/**
 * Lotto 948 (sezione B, rimozione 12b, scheda n. 24): rimozione delle
 * Logic foodchat interamente orfane dopo l'uscita del guscio (947) —
 * BarcodePhotoLogic, FoodChatLoadLogic, ChatInputLogic — con
 * ricollocazione di ocrBlocksToChatText (unico simbolo vivo di
 * ChatInputLogic, consumato da ChatLabelLogic) in ChatLabelLogic.kt e
 * rimozione della conseguenza a cascata dichiarata nel manifesto
 * (CHAT_SOURCES_PANEL_LINES in FoodChatLogic). offProductRecord in
 * OpenFoodFactsLogic RESTA: lo usa parseOpenFoodFacts nello stesso
 * file (censimento corretto in corso di lotto, manifesto 948).
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val root = File("app/src/main/java/it/evoluzione/evo4")
    check(!File(root, "ui/foodchat/BarcodePhotoLogic.kt").exists()) { "BarcodePhotoLogic.kt ancora presente" }
    check(!File(root, "ui/foodchat/FoodChatLoadLogic.kt").exists()) { "FoodChatLoadLogic.kt ancora presente" }
    check(!File(root, "ui/foodchat/ChatInputLogic.kt").exists()) { "ChatInputLogic.kt ancora presente" }
    check(File(root, "ui/foodchat/ChatLabelLogic.kt").exists()) { "ChatLabelLogic.kt deve restare (viva)" }
    check(File(root, "ui/foodchat/FoodChatLogic.kt").exists()) { "FoodChatLogic.kt deve restare (viva)" }
    check(File(root, "ui/foodchat/OpenFoodFactsLogic.kt").exists()) { "OpenFoodFactsLogic.kt deve restare (viva)" }
    val label = File(root, "ui/foodchat/ChatLabelLogic.kt").readText()
    check(label.contains("fun ocrBlocksToChatText")) { "ocrBlocksToChatText deve vivere in ChatLabelLogic.kt" }
    val off = File(root, "ui/foodchat/OpenFoodFactsLogic.kt").readText()
    check(off.contains("fun parseOpenFoodFacts")) { "OpenFoodFactsLogic deve restare con parseOpenFoodFacts (viva)" }
    check(off.contains("fun offProductRecord")) { "offProductRecord deve restare: lo usa parseOpenFoodFacts nello stesso file (censimento corretto in corso di lotto)" }
    val fcl = File(root, "ui/foodchat/FoodChatLogic.kt").readText()
    check(!fcl.contains("CHAT_SOURCES_PANEL_LINES")) { "FoodChatLogic cita ancora CHAT_SOURCES_PANEL_LINES (cascata)" }
    check(fcl.contains("fun buildIntegratedCatalog")) { "FoodChatLogic deve restare con buildIntegratedCatalog (viva)" }
    println("RimozioneLogicOrfane948Check OK")
}
