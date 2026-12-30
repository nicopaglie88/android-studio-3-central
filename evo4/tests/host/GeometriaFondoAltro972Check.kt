import it.evoluzione.evo4.ui.altro.ALTRO_PLUS_CLEARANCE_DP
import it.evoluzione.evo4.ui.altro.AltroBottomGeometry
import it.evoluzione.evo4.ui.altro.altroBottomPaddingDp
import it.evoluzione.evo4.ui.altro.altroLastCardRestsAbovePlus
import it.evoluzione.evo4.ui.home.BAR_PLUS_DIAMETER_DP
import it.evoluzione.evo4.ui.home.BAR_PLUS_GAP_ABOVE_BAR_DP
import it.evoluzione.evo4.ui.home.FLOATING_BAR_CONTENT_CLEARANCE_DP

/**
 * Lotto 972 (detekt CI 971, classe E28/analisi statica): la
 * geometria del fondo Altro viaggia in AltroBottomGeometry (unico
 * parametro di altroLastCardRestsAbovePlus, sotto la soglia
 * LongParameterList 6) e la semantica e' INVARIATA rispetto al
 * lotto 971: stessi casi del check 971 — pre-971 falso, post vero,
 * inset 0/16/24/36 — piu' equivalenza ai valori di confine e
 * coercimento dell'inset negativo.
 */
fun main() {
    val clearance = FLOATING_BAR_CONTENT_CLEARANCE_DP
    val newPadding = altroBottomPaddingDp(8)
    check(newPadding == 80 && ALTRO_PLUS_CLEARANCE_DP == 72) { "valori 971 invariati nel 972" }
    for (inset in listOf(0, 16, 24, 36)) {
        check(altroLastCardRestsAbovePlus(AltroBottomGeometry(clearance, newPadding, 60, inset, BAR_PLUS_DIAMETER_DP, BAR_PLUS_GAP_ABOVE_BAR_DP))) {
            "972: con il padding 971 l'ultima card resta SOPRA la zona «+» (inset $inset)"
        }
        check(!altroLastCardRestsAbovePlus(AltroBottomGeometry(clearance, 8, 60, inset, BAR_PLUS_DIAMETER_DP, BAR_PLUS_GAP_ABOVE_BAR_DP))) {
            "972: controprova pre-971, ultima card coperta (inset $inset)"
        }
    }
    // Confine esatto: 96+36 = 132 = 60+0+16+56 -> vero (>=); un dp meno -> falso.
    check(altroLastCardRestsAbovePlus(AltroBottomGeometry(96, 36, 60, 0, 56, 16))) { "972: confine esatto 132>=132 vero" }
    check(!altroLastCardRestsAbovePlus(AltroBottomGeometry(96, 35, 60, 0, 56, 16))) { "972: un dp sotto il confine falso" }
    // Inset negativo trattato come 0 (stesso coercimento del 971).
    check(altroLastCardRestsAbovePlus(AltroBottomGeometry(96, 36, 60, -24, 56, 16))) { "972: inset negativo coercito a 0" }
    // La data class conserva i 6 valori campo per campo, in ordine.
    val g = AltroBottomGeometry(1, 2, 3, 4, 5, 6)
    check(g.containerClearanceDp == 1 && g.pageBottomPaddingDp == 2 && g.barContentHeightDp == 3 &&
        g.systemNavInsetDp == 4 && g.plusDiameterDp == 5 && g.plusGapAboveBarDp == 6) {
        "972: AltroBottomGeometry conserva i 6 campi in ordine"
    }
    println("GeometriaFondoAltro972Check OK: geometria invariata via AltroBottomGeometry (pre falso, post vero, inset 0..36, confine e coercimento)")
}
