import it.evoluzione.evo4.ui.home.*

/**
 * Passo 473 (A) — rifinitura barra da collaudo (Nicola 2026-12-24
 * 06:30): piu' bassa, un pelo trasparente, piu' stretta; logica di
 * scorrimento invariata coi nuovi margini.
 */
fun main() {
    check(FLOATING_BAR_BOTTOM_GAP_DP == 6) { "piu' bassa: spazio sotto 6dp (era 12)" }
    check(FLOATING_BAR_H_MARGIN_DP in 26..32) { "piu' stretta: margini laterali 26-32dp: $FLOATING_BAR_H_MARGIN_DP" }
    check(FLOATING_BAR_BACKGROUND_ALPHA in 0.88f..0.92f) { "alpha indicativa 0,88-0,92: $FLOATING_BAR_BACKGROUND_ALPHA" }
    val spec = floatingBarSpec(412)
    check(spec.backgroundAlpha == FLOATING_BAR_BACKGROUND_ALPHA) { "la specifica porta l'alpha: $spec" }
    check(spec.horizontalMarginDp == FLOATING_BAR_H_MARGIN_DP && spec.bottomGapDp == FLOATING_BAR_BOTTOM_GAP_DP) {
        "la specifica porta margini e spazio sotto 473: $spec" }
    // A 412dp le voci entrano ancora intere senza scorrimento; a 360 no.
    check(!floatingBarNeedsScroll(412) && floatingBarNeedsScroll(360)) { "decisione scroll coi nuovi margini" }
    check(NAV_BAR_LABELS.all { floatingBarLabelFits(it) }) { "etichette intere invariate" }
    println("FloatingBar473Check OK")
}
