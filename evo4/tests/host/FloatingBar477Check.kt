import it.evoluzione.evo4.ui.home.*

/**
 * Passo 477 (A) — rifinitura barra 2 da collaudo (Nicola 2026-12-24
 * 07:31): la 473 l'aveva resa troppo stretta e troppo bassa.
 * Allungata in orizzontale (28→14dp) e spinta un po' in verticale
 * (6→12dp); invariati alpha 0,90 ed etichette intere.
 */
fun main() {
    check(FLOATING_BAR_H_MARGIN_DP == 14) { "allungata: margini laterali ~14dp: $FLOATING_BAR_H_MARGIN_DP" }
    check(FLOATING_BAR_BOTTOM_GAP_DP == 12) { "risollevata: spazio sotto ~12dp: $FLOATING_BAR_BOTTOM_GAP_DP" }
    check(FLOATING_BAR_BACKGROUND_ALPHA == 0.90f) { "trasparenza invariata 0,90" }
    // Le 5 voci entrano intere senza scorrimento alle larghezze reali del telefono.
    check(!floatingBarNeedsScroll(390)) { "390dp: 362 disponibili >= 352 minimi, niente scorrimento, Altro intera" }
    check(!floatingBarNeedsScroll(412)) { "412dp: voci intere senza scorrimento" }
    check(floatingBarNeedsScroll(360)) { "360dp: resta lo scorrimento di riserva" }
    val spec = floatingBarSpec(390)
    check(spec.horizontalMarginDp == 14 && spec.bottomGapDp == 12 && !spec.horizontalScroll) {
        "la specifica porta la geometria 477: $spec" }
    check(NAV_BAR_LABELS.all { floatingBarLabelFits(it) }) { "etichette intere su una riga invariate" }
    println("FloatingBar477Check OK")
}
