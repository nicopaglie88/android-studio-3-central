import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.navigation.*
import java.io.File

/** Mockup 27 (scelta di Nicola 2026-12-27 17:18): barra fissa a tutta larghezza, sempre visibile, 5 voci icone+etichette a pari altezza, attiva verde non rialzata. FORMA SUPERATA dal lotto 915 (scheda n. 19, Nicola 2026-12-29): ordine Oggi·Allenamento·Diario·Dashboard, Altro separato, «+» sopra la barra — le asserzioni di forma sono aggiornate; restano quelle di fissita'/visibilita'. */
fun main() {
    check(FLOATING_BAR_H_MARGIN_DP == 0 && FLOATING_BAR_BOTTOM_GAP_DP == 0 && FLOATING_BAR_CORNER_RADIUS_DP == 0) { "tutta larghezza, attaccata al bordo, non pillola" }
    check(FLOATING_BAR_BACKGROUND_ALPHA == 1.0f) { "sfondo opaco" }
    check(barVisibleAfterIdle(facadePage = true, visible = true, idleMs = 60000)) { "mai auto-hide su facciata" }
    check(barVisibleAfterIdle(facadePage = false, visible = false, idleMs = 0)) { "sempre visibile" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = 50, atTop = false)) { "mai nascosta dallo scroll" }
    check(barContentClearanceDp(visible = false, facadePage = true) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance piena anche su facciata" }
    check(barContentClearanceDp(visible = true, facadePage = false) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance piena sulle pagine scroll" }
    check(EvoBottomBar.size == 5 && EvoBottomBar.last() == BottomBarItem.Other) { "4 destinazioni + Altro separato (scheda 19)" }
    check(NAV_BAR_LABELS == listOf("Oggi", "Allenamento", "Diario", "Dashboard", "Altro")) { "etichette barra: $NAV_BAR_LABELS" }
    NAV_BAR_LABELS.forEach { check(navLabelStaysWhole(it)) { "etichetta intera: $it" } }
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("fillMaxWidth()") && bar.contains("navigationBarsPadding()")) { "barra a tutta larghezza con insets" }
    check(!bar.contains("offset(y = (-12).dp)") && !bar.contains("FLOATING_BAR_CENTER_SIZE_DP")) { "nessuna voce rialzata" }
    check(!bar.contains("FloatingBarHandle") && !bar.contains("horizontalScroll")) { "niente maniglia ne' scorrimento orizzontale" }
    check(bar.contains("barPlusSpec()") && bar.contains("CircleShape") && bar.contains("EvoTokens.Divider")) { "«+» sopra la barra: cerchio verde + separatore Altro" }
    check(bar.contains("item.destination.label")) { "etichette visibili sotto le icone" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(!main.contains("FloatingBarHandle") && !main.contains("barVisibleAfterIdle") && !main.contains("barVisibleAfterScroll")) { "contenitore: auto-hide scollegato" }
    check(main.contains("FloatingBottomBar(")) { "contenitore: barra resa" }
    println("BarraFissa27Check OK")
}
