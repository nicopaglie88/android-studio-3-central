import it.evoluzione.evo4.ui.home.*
/** Passo 474: distanza inferiore del contenitore app per tutte le schermate. */
fun main() {
    check(floatingBarContainerClearanceDp() == FLOATING_BAR_CONTENT_CLEARANCE_DP) { "clearance contenitore = clearance dichiarata" }
    check(floatingBarContainerClearanceDp() == 96) { "clearance atteso 96dp: ${floatingBarContainerClearanceDp()}" }
    check(floatingBarContainerClearanceDp() > FLOATING_BAR_BOTTOM_GAP_DP + 56) { "clearance deve superare gap + altezza barra stimata" }
    check(floatingBarSpec(390).contentBottomClearanceDp == floatingBarContainerClearanceDp()) { "spec e contenitore coerenti" }
    println("FloatingBar474Check OK")
}
