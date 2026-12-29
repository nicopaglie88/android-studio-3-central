import java.io.File

/**
 * Lotto 897 — guardia sorgente della correzione detekt-firma (CI 1099):
 * la firma di AllenamentoScreen NON deve contenere il parametro
 * cardioLiveLine (la baseline detekt incorpora la firma completa);
 * il dato vive in AllenamentoState e la vista lo legge dallo stato.
 */
fun main() {
    val root = System.getProperty("user.dir")
    val screen = File("$root/app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoScreen.kt").readText()
    val logic = File("$root/app/src/main/java/it/evoluzione/evo4/ui/allenamento/AllenamentoLogic.kt").readText()
    val main = File("$root/app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    val sig = screen.substringAfter("fun AllenamentoScreen(").substringBefore(") {")
    check(!sig.contains("cardioLiveLine")) { "firma AllenamentoScreen contiene ancora cardioLiveLine" }
    check(logic.contains("val cardioLiveLine: String? = null")) { "AllenamentoState senza campo cardioLiveLine" }
    check(screen.contains("state.cardioLiveLine")) { "AllenamentoScreen non legge state.cardioLiveLine" }
    check(main.contains("currentAllenamento.copy(cardioLiveLine = cardioLiveLine)")) { "MainActivity non porta la riga nello stato" }
    check(!main.contains("cardioLiveLine = cardioLiveLine,")) { "MainActivity passa ancora il parametro nominato" }
    println("Guardia897Check OK")
}
