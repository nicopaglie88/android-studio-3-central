import it.evoluzione.evo4.ui.home.*

/**
 * Passo 473 (A) — rifinitura barra da collaudo (Nicola 2026-12-24
 * 06:30): piu' bassa, un pelo trasparente, piu' stretta; logica di
 * scorrimento invariata coi nuovi margini.
 */
fun main() {
    check(FLOATING_BAR_BOTTOM_GAP_DP == 12) { "passo 477: spazio sotto risollevato a 12dp (la 473 a 6 era troppo bassa)" }
    check(FLOATING_BAR_H_MARGIN_DP == 14) { "passo 477: margini laterali allungati a 14dp (la 473 a 28 tagliava Altro): $FLOATING_BAR_H_MARGIN_DP" }
    check(FLOATING_BAR_BACKGROUND_ALPHA in 0.88f..0.92f) { "alpha indicativa 0,88-0,92: $FLOATING_BAR_BACKGROUND_ALPHA" }
    val spec = floatingBarSpec(412)
    check(spec.backgroundAlpha == FLOATING_BAR_BACKGROUND_ALPHA) { "la specifica porta l'alpha: $spec" }
    check(spec.horizontalMarginDp == FLOATING_BAR_H_MARGIN_DP && spec.bottomGapDp == FLOATING_BAR_BOTTOM_GAP_DP) {
        "la specifica porta margini e spazio sotto 473: $spec" }
    // A 412dp le voci entrano ancora intere senza scorrimento; a 360 no.
    check(!floatingBarNeedsScroll(412) && !floatingBarNeedsScroll(390) && floatingBarNeedsScroll(360)) { "decisione scroll coi margini 477: a 390 le voci entrano intere" }
    check(NAV_BAR_LABELS.all { floatingBarLabelFits(it) }) { "etichette intere invariate" }
    println("FloatingBar473Check OK")
}
