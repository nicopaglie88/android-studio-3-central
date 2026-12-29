import java.io.File

/**
 * Lotto 947 (sezione B, rimozione 12a, scheda n. 24): rimozione del
 * guscio foodchat — FoodChatScreen, FoodChatViewModel, FoodChatWiring
 * e i 23 parametri foodchat morti di DiarioScreen (il corpo non li
 * usava: resta solo la card K8 onOpenFoodChat). Le Logic foodchat
 * RESTANO (consumatori vivi: DiarioViewModel/OFF, Diagnostica,
 * Impostazioni, OcrLabel) — rimozione orfane al lotto 948.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val root = File("app/src/main/java/it/evoluzione/evo4")
    check(!File(root, "ui/foodchat/FoodChatScreen.kt").exists()) { "FoodChatScreen.kt ancora presente" }
    check(!File(root, "ui/foodchat/FoodChatViewModel.kt").exists()) { "FoodChatViewModel.kt ancora presente" }
    check(!File(root, "FoodChatWiring.kt").exists()) { "FoodChatWiring.kt ancora presente" }
    check(File(root, "ui/foodchat/FoodChatLogic.kt").exists()) { "FoodChatLogic.kt deve restare (948)" }
    check(File(root, "ui/foodchat/OpenFoodFactsLogic.kt").exists()) { "OpenFoodFactsLogic.kt deve restare (viva)" }
    check(File(root, "ui/foodchat/GeminiVisionLogic.kt").exists()) { "GeminiVisionLogic.kt deve restare (viva)" }
    check(File(root, "ui/foodchat/GeminiTextLogic.kt").exists()) { "GeminiTextLogic.kt deve restare (viva)" }
    val diario = File(root, "ui/diario/DiarioScreen.kt").readText()
    check(!diario.contains("foodChatState")) { "DiarioScreen cita ancora foodChatState" }
    check(!diario.contains("onFoodChatAnalyze")) { "DiarioScreen cita ancora onFoodChatAnalyze" }
    check(!diario.contains("FoodChatUiState")) { "DiarioScreen cita ancora FoodChatUiState" }
    check(diario.contains("onOpenFoodChat")) { "DiarioScreen deve restare con la card K8 onOpenFoodChat" }
    val main = File(root, "MainActivity.kt").readText()
    check(!main.contains("foodChatViewModel")) { "MainActivity cita ancora foodChatViewModel" }
    check(!main.contains("createFoodChatViewModel")) { "MainActivity cita ancora createFoodChatViewModel" }
    check(!main.contains("FoodChatViewModel")) { "MainActivity cita ancora FoodChatViewModel" }
    check(main.contains("FoodChatUrlHttpClient")) { "MainActivity deve restare col canale K8 FoodChatUrl" }
    check(main.contains("sharedOffFetcher")) { "MainActivity deve restare con sharedOffFetcher (DiarioViewModel)" }
    println("RimozioneFoodChat947Check OK")
}
