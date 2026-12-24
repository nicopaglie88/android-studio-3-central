package it.evoluzione.evo4.ui.home

/**
 * Barra inferiore FLUTTUANTE stile EVO 2.0 (passo 469; Nicola
 * 2026-12-24 05:54, dal disegno 03-Home-dashboard-EVO4):
 * - SOLLEVATA dal bordo inferiore: margine orizzontale e spazio sotto,
 *   sempre sopra la barra di navigazione di sistema (la schermata
 *   applica navigationBarsPadding prima del margine inferiore);
 * - ANGOLI ARROTONDATI (raggio pieno, stile pillola del disegno);
 * - sempre visibile nella sua posizione mentre la pagina scorre
 *   SOTTO di lei: e' un elemento in sovrapposizione (overlay), non
 *   uno slot che riserva spazio; il contenuto ha una distanza finale
 *   dichiarata cosi' l'ultima riga resta raggiungibile;
 * - SCORREVOLE IN ORIZZONTALE quando le 5 voci non entrano nella
 *   larghezza disponibile: decisione pura qui, verificata su host.
 * Le voci restano Oggi · Allenamento · + · Diario · Altro e le
 * etichette restano intere su una riga (NavLabelLogic, passi 389/407).
 */
data class FloatingBarSpec(
    val cornerRadiusDp: Int,
    val horizontalMarginDp: Int,
    val bottomGapDp: Int,
    val itemMinWidthDp: Int,
    val contentBottomClearanceDp: Int,
    val horizontalScroll: Boolean,
)

/** Raggio degli angoli della barra fluttuante (pillola del disegno). */
const val FLOATING_BAR_CORNER_RADIUS_DP: Int = 30

/** Margine orizzontale: la barra non tocca i bordi laterali. */
const val FLOATING_BAR_H_MARGIN_DP: Int = 10

/** Spazio tra la barra e il bordo inferiore (oltre agli insets di sistema). */
const val FLOATING_BAR_BOTTOM_GAP_DP: Int = 12

/** Larghezza minima di una voce: sotto questa le etichette si stringono. */
const val FLOATING_BAR_ITEM_MIN_WIDTH_DP: Int = 68

/** Padding interno orizzontale totale della barra. */
const val FLOATING_BAR_INNER_PADDING_DP: Int = 12

/** Distanza finale del contenuto: l'ultima riga scorre fin sopra la barra. */
const val FLOATING_BAR_CONTENT_CLEARANCE_DP: Int = 96

/** Numero di voci della barra (4 destinazioni + azione rapida centrale). */
const val FLOATING_BAR_ITEM_COUNT: Int = 5

/** Larghezza totale minima della barra per contenere tutte le voci. */
fun floatingBarMinContentWidthDp(itemCount: Int = FLOATING_BAR_ITEM_COUNT): Int =
    itemCount * FLOATING_BAR_ITEM_MIN_WIDTH_DP + FLOATING_BAR_INNER_PADDING_DP

/** Larghezza disponibile per la barra a una data larghezza schermo. */
fun floatingBarAvailableWidthDp(screenWidthDp: Int): Int =
    (screenWidthDp - 2 * FLOATING_BAR_H_MARGIN_DP).coerceAtLeast(0)

/** True quando le voci non entrano: la barra scorre in orizzontale. */
fun floatingBarNeedsScroll(screenWidthDp: Int, itemCount: Int = FLOATING_BAR_ITEM_COUNT): Boolean =
    floatingBarMinContentWidthDp(itemCount) > floatingBarAvailableWidthDp(screenWidthDp)

/** Specifica completa della barra per una larghezza schermo. */
fun floatingBarSpec(screenWidthDp: Int): FloatingBarSpec = FloatingBarSpec(
    cornerRadiusDp = FLOATING_BAR_CORNER_RADIUS_DP,
    horizontalMarginDp = FLOATING_BAR_H_MARGIN_DP,
    bottomGapDp = FLOATING_BAR_BOTTOM_GAP_DP,
    itemMinWidthDp = FLOATING_BAR_ITEM_MIN_WIDTH_DP,
    contentBottomClearanceDp = FLOATING_BAR_CONTENT_CLEARANCE_DP,
    horizontalScroll = floatingBarNeedsScroll(screenWidthDp),
)

/** True se l'etichetta entra intera nella larghezza minima di voce. */
fun floatingBarLabelFits(label: String): Boolean =
    navLabelFits(label, navLabelSpec(label).fontSizeSp, FLOATING_BAR_ITEM_MIN_WIDTH_DP - 8)
