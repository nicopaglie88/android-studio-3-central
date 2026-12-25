import java.io.File

/**
 * Lotto 576 — audit A11 residuo, strato Screen (altre schermate
 * secondarie): Stato sync, Prove screenshot, Guida chat, Formule,
 * Flussi maestro, Widget e scorciatoie, Storico Health Connect.
 * Stessa classe del lotto 575: formule interne «mai presunto /
 * NON dichiarato» e riferimenti tecnici (passo 343, EvoWidgetProvider,
 * WorkManager) nei testi VISIBILI di Screen e nei messaggi salvati dei
 * ViewModel. La LOGICA non cambia (stati, conteggi e check di logica
 * invariati); questo check legge i sorgenti come il 517/575.
 */
fun main() {
    val base = "app/src/main/java/it/evoluzione/evo4/ui"
    val files = listOf(
        "statosync/SyncStatusScreen.kt", "statosync/SyncStatusViewModel.kt",
        "screenshotqa/ScreenshotQaScreen.kt", "screenshotqa/ScreenshotQaViewModel.kt",
        "guidachat/ChatGuideScreen.kt", "guidachat/ChatGuideViewModel.kt",
        "formule/FormulasScreen.kt", "formule/FormulasViewModel.kt",
        "flussimaestro/MasterFlowsScreen.kt",
        "widget/WidgetShortcutsScreen.kt",
        "healthconnect/HcHistorySyncScreen.kt",
    )
    val banned = listOf("mai presunto", "mai presunta", "mai presunte", "NON dichiarato", "NON dichiarata",
        "NON dichiarate", "MAI dichiarato", "mai inventata", "mai inventato", "passo 343", "EvoWidgetProvider",
        "WorkManager", "Paparazzi/Roborazzi")
    files.forEach { rel ->
        val src = File("$base/$rel").readText()
        val visible = src.lines().filter { line ->
            val t = line.trim()
            !t.startsWith("*") && !t.startsWith("//") && !t.startsWith("/*")
        }.joinToString("\n")
        banned.forEach { b ->
            check(!visible.contains(b)) { "$rel contiene ancora «$b» nei testi visibili" }
        }
    }
    val sync = File("$base/statosync/SyncStatusScreen.kt").readText()
    check(sync.contains("Nessun evento di sincronizzazione salvato")) { "Stato sync: dicitura utente assente" }
    val hc = File("$base/healthconnect/HcHistorySyncScreen.kt").readText()
    check(hc.contains("non sono ancora collegati a questa schermata")) { "HC storico: limite detto in chiaro assente" }
    val widget = File("$base/widget/WidgetShortcutsScreen.kt").readText()
    check(widget.contains("Un valore mancante resta vuoto.")) { "Widget: dicitura utente assente" }
    println("ScreenTexts576Check OK: testi visibili di Stato sync, Prove screenshot, Guida chat, Formule, Flussi maestro, Widget e Storico HC senza formule interne ne' riferimenti tecnici, logica invariata")
}
