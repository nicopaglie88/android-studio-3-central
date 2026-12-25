import it.evoluzione.evo4.ui.home.*
import java.io.File

/** Lotto 604: barra a scomparsa (scelta A) — auto-hide ~3s solo su facciata unica, scroll giu'/su' sulle pagine con scroll, visibile a inizio pagina, clearance per stato (facciata = altezza piena, scroll nascosta = solo maniglia), maniglia e cablaggio nel contenitore. */
fun main() {
    check(BAR_AUTO_HIDE_DELAY_MS == 3000L) { "ritardo auto-hide 3s: $BAR_AUTO_HIDE_DELAY_MS" }
    check(BAR_HANDLE_HEIGHT_DP in 4..6 && BAR_HANDLE_WIDTH_DP >= 48) { "maniglia sottile centrata: ${BAR_HANDLE_HEIGHT_DP}x$BAR_HANDLE_WIDTH_DP" }
    check(BAR_HANDLE_ZONE_HEIGHT_DP > BAR_HANDLE_HEIGHT_DP) { "zona richiamo piu' alta della linea" }
    // Facciata unica: visibile sotto i 3s, nascosta a 3s e oltre.
    check(barVisibleAfterIdle(facadePage = true, visible = true, idleMs = 2999)) { "facciata: visibile a 2999ms" }
    check(!barVisibleAfterIdle(facadePage = true, visible = true, idleMs = 3000)) { "facciata: nascosta a 3000ms" }
    check(!barVisibleAfterIdle(facadePage = true, visible = false, idleMs = 0)) { "facciata: nascosta resta nascosta senza richiamo" }
    // Pagine con scroll: il tempo da solo NON nasconde mai.
    check(barVisibleAfterIdle(facadePage = false, visible = true, idleMs = 60000)) { "scroll: il tempo non nasconde" }
    // Scroll: giu' nasconde, su' mostra, inizio pagina sempre visibile, sotto soglia invariata.
    check(!barVisibleAfterScroll(visible = true, scrollDownDp = 10, atTop = false)) { "scroll giu' nasconde" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = -10, atTop = false)) { "scroll su' mostra" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = 10, atTop = true)) { "inizio pagina sempre visibile" }
    check(barVisibleAfterScroll(visible = true, scrollDownDp = 2, atTop = false)) { "delta sotto soglia invariato" }
    check(!barVisibleAfterScroll(visible = false, scrollDownDp = 0, atTop = false)) { "delta nullo invariato" }
    // Clearance: facciata = altezza piena (0) in entrambi gli stati;
    // scroll visibile = clearance piena; scroll nascosta = solo maniglia.
    check(barContentClearanceDp(visible = true, facadePage = true) == 0) { "facciata visibile: altezza piena" }
    check(barContentClearanceDp(visible = false, facadePage = true) == 0) { "facciata nascosta: altezza piena" }
    check(barContentClearanceDp(visible = true, facadePage = false) == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "scroll visibile: clearance piena" }
    check(barContentClearanceDp(visible = false, facadePage = false) == BAR_HANDLE_ZONE_HEIGHT_DP) { "scroll nascosta: solo maniglia" }
    check(floatingBarContainerClearanceDp() == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance storica invariata" }
    // Cablaggio reale nelle sorgenti.
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("FloatingBarHandle") && bar.contains("detectVerticalDragGestures") && bar.contains("BAR_HANDLE_HEIGHT_DP")) {
        "maniglia con richiamo swipe nel file barra"
    }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("barVisibleAfterIdle") && main.contains("barVisibleAfterScroll") &&
        main.contains("barContentClearanceDp") && main.contains("FloatingBarHandle") &&
        main.contains("AnimatedVisibility") && main.contains("nestedScroll")) {
        "contenitore: stati, animazione, nested scroll e maniglia collegati"
    }
    println("BarAutoHide604Check OK")
}
