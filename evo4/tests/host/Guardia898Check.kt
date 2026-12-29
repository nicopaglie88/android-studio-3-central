import java.io.File

/**
 * Lotto 898 — guardia sorgente della correzione CI 1100:
 * cardioHrState è CardioUiState? (StateFlow nullable): l'accesso a maxHr
 * in MainActivity deve usare la chiamata sicura ?.
 */
fun main() {
    val root = System.getProperty("user.dir")
    val main = File("$root/app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("cardioHrState?.maxHr")) { "MainActivity senza chiamata sicura su cardioHrState" }
    check(!main.contains("cardioHrState.maxHr")) { "MainActivity usa ancora il receiver nullable diretto" }
    println("Guardia898Check OK")
}
