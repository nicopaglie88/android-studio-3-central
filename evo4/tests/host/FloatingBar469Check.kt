import it.evoluzione.evo4.ui.home.*

/**
 * Passo 469 — barra inferiore FLUTTUANTE stile EVO 2.0 (Nicola
 * 2026-12-24 05:54): sollevata dal bordo, angoli arrotondati, sempre
 * visibile mentre la pagina scorre sotto, scorrevole in orizzontale
 * se le voci non entrano; voci e etichette intere invariate.
 */
fun main() {
    // Geometria dal disegno: pillola sollevata, mai a filo bordo.
    val spec = floatingBarSpec(390)
    check(spec.cornerRadiusDp == 30) { "angoli arrotondati da disegno (30dp): $spec" }
    check(spec.horizontalMarginDp == 10 && spec.bottomGapDp == 12) {
        "sollevata: margine laterale e spazio sotto dichiarati: $spec" }
    check(spec.contentBottomClearanceDp >= 80) {
        "distanza finale del contenuto: l'ultima riga resta raggiungibile sopra la barra: $spec" }

    // Scorrevole solo quando le voci non entrano davvero.
    check(floatingBarMinContentWidthDp() == 5 * FLOATING_BAR_ITEM_MIN_WIDTH_DP + FLOATING_BAR_INNER_PADDING_DP) {
        "larghezza minima = 5 voci + padding interno" }
    check(floatingBarNeedsScroll(320)) { "schermo stretto 320dp: le voci non entrano, barra scorrevole" }
    check(floatingBarNeedsScroll(360)) { "360dp: 352 minimi > 340 disponibili, barra scorrevole" }
    check(!floatingBarNeedsScroll(390)) { "390dp (disegno): le voci entrano, niente scorrimento" }
    check(!floatingBarNeedsScroll(412)) { "412dp: le voci entrano" }
    check(floatingBarSpec(320).horizontalScroll && !floatingBarSpec(412).horizontalScroll) {
        "la specifica porta la decisione di scorrimento" }

    // Le voci restano le 5 del disegno, etichette intere su una riga.
    check(NAV_BAR_LABELS == listOf("Oggi", "Allenamento", "+", "Diario", "Altro")) {
        "voci invariate: $NAV_BAR_LABELS" }
    check(NAV_BAR_LABELS.all { floatingBarLabelFits(it) }) {
        "ogni etichetta entra intera nella larghezza minima di voce della barra fluttuante" }
    check(NAV_BAR_LABELS.all { navLabelStaysWhole(it) }) {
        "etichette su una riga, parola mai spezzata (regola 389/407)" }

    println("FloatingBar469Check OK")
}
