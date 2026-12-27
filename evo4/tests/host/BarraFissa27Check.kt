import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.navigation.*
import java.io.File

/** Mockup 27 (scelta di Nicola 2026-12-27 17:18): barra fissa a tutta larghezza, sempre visibile, 5 voci icone+etichette a pari altezza, attiva verde non rialzata, «+ Inserisci» integrato a destra oltre una linea, cerchio verde. */
fun main() {
    check(FLOATING_BAR_H_MARGIN_DP == 0 && FLOATING_BAR_BOTTOM_GAP_DP == 0 && FLOATING_BAR_CORNER_RADIUS_DP == 0) { "tutta larghezza, attaccata al bordo, non pillola" }
    check(FLOATING_BAR_BACKGROUND_ALPHA == 1.0f) { "sfondo opaco" }
    check(barVisibleAfterIdle(facadePage = true, visible = true, idleMs = 60000)) { "mai auto-hide su facciata" }
    check(barVisibleAfterIdle(facadePage = false, visible = false, idleMs = 0)) { "sempre visibile" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = 50, atTop = false)) { "mai nascosta dallo scroll" }
    check(barContentClearanceDp(visible = false, facadePage = true) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance piena anche su facciata" }
    check(barContentClearanceDp(visible = true, facadePage = false) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance piena sulle pagine scroll" }
    check(EvoBottomBar.size == 6 && EvoBottomBar.last() == BottomBarItem.Insert) { "5 voci + Inserisci finale" }
    check(NAV_BAR_LABELS == listOf("Oggi", "Allenamento", "Dashboard", "Diario", "Altro", "+ Inserisci")) { "etichette barra: $NAV_BAR_LABELS" }
    NAV_BAR_LABELS.forEach { check(navLabelStaysWhole(it)) { "etichetta intera: $it" } }
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("fillMaxWidth()") && bar.contains("navigationBarsPadding()")) { "barra a tutta larghezza con insets" }
    check(!bar.contains("offset(y = (-12).dp)") && !bar.contains("FLOATING_BAR_CENTER_SIZE_DP")) { "nessuna voce rialzata" }
    check(!bar.contains("FloatingBarHandle") && !bar.contains("horizontalScroll")) { "niente maniglia ne' scorrimento orizzontale" }
    check(bar.contains("\"Inserisci\"") && bar.contains("CircleShape") && bar.contains("EvoTokens.Divider")) { "Inserisci integrato: cerchio verde + separatore" }
    check(bar.contains("item.destination.label")) { "etichette visibili sotto le icone" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(!main.contains("FloatingBarHandle") && !main.contains("barVisibleAfterIdle") && !main.contains("barVisibleAfterScroll")) { "contenitore: auto-hide scollegato" }
    check(main.contains("FloatingBottomBar(")) { "contenitore: barra resa" }
    println("BarraFissa27Check OK")
}
