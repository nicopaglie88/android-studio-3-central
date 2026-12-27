import it.evoluzione.evo4.ui.home.*
import java.io.File

/** SUPERATO dalla scelta barra 27 di Nicola (2026-12-27 17:18): la barra NON e' piu' a scomparsa (scelta A, lotto 604). Questo check ora verifica la semantica vigente: sempre visibile, clearance piena, nessuna maniglia nel contenitore. */
fun main() {
    check(barVisibleAfterIdle(facadePage = true, visible = true, idleMs = 60000)) { "sempre visibile dopo idle" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = 50, atTop = false)) { "sempre visibile dopo scroll" }
    check(barContentClearanceDp(visible = false, facadePage = true) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance piena sempre" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(!main.contains("FloatingBarHandle")) { "maniglia non piu' nel contenitore" }
    println("BarAutoHide604Check OK (semantica barra fissa 27)")
}
