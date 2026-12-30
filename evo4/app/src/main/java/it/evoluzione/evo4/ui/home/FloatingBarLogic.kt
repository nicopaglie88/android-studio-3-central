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
    /** Trasparenza leggera dello sfondo (passo 473): il contenuto sotto si intravede appena. */
    val backgroundAlpha: Float = FLOATING_BAR_BACKGROUND_ALPHA,
)

/** Raggio degli angoli della barra fluttuante (pillola del disegno). */
const val FLOATING_BAR_CORNER_RADIUS_DP: Int = 0

/**
 * Margine orizzontale (passo 477, collaudo Nicola 2026-12-24 07:31):
 * la rifinitura 473 (28dp) l'aveva resa TROPPO STRETTA — «Altro»
 * tagliata al bordo: ALLUNGATA a ~14dp per lato, cosi' le 5 voci
 * entrano intere senza scorrimento alle larghezze reali.
 */
const val FLOATING_BAR_H_MARGIN_DP: Int = 0

/**
 * Spazio tra la barra e il bordo inferiore (oltre agli insets di
 * sistema; passo 477): la 473 l'aveva spinta troppo in basso (6dp) —
 * risollevata a ~12dp, sempre sopra la barra di sistema via insets.
 */
const val FLOATING_BAR_BOTTOM_GAP_DP: Int = 0

/** Alpha dello sfondo (passo 473): un pelo trasparente, 0,90. */
const val FLOATING_BAR_BACKGROUND_ALPHA: Float = 1.0f

/**
 * RIFINITURA BARRA (Nicola, 2026-12-25 16:11, dalla vista reale della
 * 872): barra piu' SOTTILE in verticale, voci a SOLE ICONE (niente
 * etichette di testo), tasto centrale Dashboard PIU' GRANDE e in
 * evidenza. Le icone sono icone vere: il vecchio segnaposto «•»
 * rendeva le voci come puntini minuscoli (guasto visto sul campo).
 */
const val FLOATING_BAR_ICON_SIZE_DP: Int = 26
const val FLOATING_BAR_CENTER_SIZE_DP: Int = 62
const val FLOATING_BAR_CENTER_ICON_SIZE_DP: Int = 30
const val FLOATING_BAR_VERTICAL_PADDING_DP: Int = 4

/** Nome icona per rotta: mappa pura, la schermata la traduce in Icons.
 * Icone piu' curate (lotto 915, scheda n. 19): Diario = ristorante
 * (diario alimentare), Dashboard = griglia. */
fun floatingBarIconName(route: String): String = when (route) {
    "oggi" -> "home"
    "allenamento" -> "fitness"
    "dashboard" -> "grid"
    "diario" -> "restaurant"
    "altro" -> "more"
    "insert" -> "add"
    else -> "dot"
}

// ---- «+» SOPRA LA BARRA (lotto 915, E97/scheda n. 19): cerchietto
// verde fluttuante sopra la barra, a destra (area Altro); apre il
// menu' di inserimento esistente. Non e' una voce della barra. ----

/** Diametro del cerchietto «+» sopra la barra. */
const val BAR_PLUS_DIAMETER_DP: Int = 56

/** Icona «+» dentro il cerchietto. */
const val BAR_PLUS_ICON_SIZE_DP: Int = 28

/** Margine destro del cerchietto. */
const val BAR_PLUS_END_MARGIN_DP: Int = 16

/**
 * Stacco del cerchietto dal bordo SUPERIORE della barra (lotto
 * 968, scheda n. 27 punto POSIZIONE): il «+» fluttua nell'area
 * della pagina, sopra la barra e staccato di questo margine —
 * mai sovrapposto alla quinta voce «Altro». Lo stacco e' relativo
 * alla barra (insets di sistema inclusi per costruzione del
 * layout in flusso), non un offset assoluto dal fondo schermo:
 * la forma a offset fisso (74dp, lotto 915) cadeva dentro la
 * barra reale appena l'inset di navigazione superava i 14dp.
 */
const val BAR_PLUS_GAP_ABOVE_BAR_DP: Int = 16

/** Offset nominale del cerchietto dal fondo schermo a inset zero:
 * altezza barra dichiarata (BAR_FIXED_HEIGHT_DP = 60) + stacco
 * sopra la barra (16) = 76. Valore di specifica/coerenza per i
 * check storici: la posizione reale NON dipende da questo numero
 * (nasce dal flusso, vedi barPlusGeometry). */
const val BAR_PLUS_BOTTOM_OFFSET_DP: Int = 76

/** Rotta della scheda «Altro» (sede del «+», lotto 964). */
const val BAR_PLUS_ROUTE: String = "altro"

/**
 * Visibilita' del cerchietto «+» (lotto 964, E108/T6-44 — fuga dal
 * ricollaudo chat 6 sulla 1167, punto C3; chiarimento di Nicola via
 * principale 2026-12-30 02:02: le sue parole sulla scheda n. 27
 * erano di PRESENZA, «solo in altro»): il «+» compare SOLO quando
 * la scheda attiva e' Altro; e' ASSENTE da Dashboard, Allenamento,
 * Diario e Oggi. Decisione pura sulla rotta selezionata della
 * barra (in MainActivity le superfici figlie di Altro tengono la
 * barra su «altro»: il «+» resta nella sua area).
 */
fun barPlusVisible(selectedRoute: String): Boolean = selectedRoute == BAR_PLUS_ROUTE

/** Specifica pura del cerchietto «+» (verificata su host). */
data class BarPlusSpec(
    val diameterDp: Int,
    val iconSizeDp: Int,
    val endMarginDp: Int,
    val bottomOffsetDp: Int,
    /** Stacco sopra il bordo superiore della barra (lotto 968). */
    val gapAboveBarDp: Int = BAR_PLUS_GAP_ABOVE_BAR_DP,
)

fun barPlusSpec(): BarPlusSpec = BarPlusSpec(
    diameterDp = BAR_PLUS_DIAMETER_DP,
    iconSizeDp = BAR_PLUS_ICON_SIZE_DP,
    endMarginDp = BAR_PLUS_END_MARGIN_DP,
    bottomOffsetDp = BAR_PLUS_BOTTOM_OFFSET_DP,
    gapAboveBarDp = BAR_PLUS_GAP_ABOVE_BAR_DP,
)

/**
 * Geometria verticale del «+» rispetto alla barra (lotto 968),
 * in dp dal fondo schermo: la barra occupa
 * [0, barContentHeightDp + systemNavInsetDp] (il suo
 * navigationBarsPadding e' DENTRO la barra), il «+» occupa
 * [barTop + gap, barTop + gap + diametro]. Le due regioni sono
 * disgiunte per costruzione per OGNI inset: e' la proprieta' che
 * il render in flusso di FloatingBottomBar realizza (riga del
 * «+» sopra la colonna della barra, padding inferiore = gap).
 */
data class BarPlusGeometry(
    val barTopFromBottomDp: Int,
    val plusBottomFromBottomDp: Int,
    val plusTopFromBottomDp: Int,
    val gapAboveBarDp: Int,
    val overlapsBar: Boolean,
)

fun barPlusGeometry(
    barContentHeightDp: Int,
    systemNavInsetDp: Int,
    spec: BarPlusSpec = barPlusSpec(),
): BarPlusGeometry {
    val barTop = barContentHeightDp + systemNavInsetDp.coerceAtLeast(0)
    val plusBottom = barTop + spec.gapAboveBarDp
    return BarPlusGeometry(
        barTopFromBottomDp = barTop,
        plusBottomFromBottomDp = plusBottom,
        plusTopFromBottomDp = plusBottom + spec.diameterDp,
        gapAboveBarDp = spec.gapAboveBarDp,
        overlapsBar = plusBottom < barTop,
    )
}

/** Larghezza minima di una voce: sotto questa le etichette si stringono. */
const val FLOATING_BAR_ITEM_MIN_WIDTH_DP: Int = 52

/** Padding interno orizzontale totale della barra. */
const val FLOATING_BAR_INNER_PADDING_DP: Int = 12

/** Distanza finale del contenuto: l'ultima riga scorre fin sopra la barra. */
const val FLOATING_BAR_CONTENT_CLEARANCE_DP: Int = 96

/** Numero di voci della barra (lotto 582: 5 destinazioni + «+ Inserisci» finale). */
const val FLOATING_BAR_ITEM_COUNT: Int = 6

/** Larghezza totale minima della barra per contenere tutte le voci. */
fun floatingBarMinContentWidthDp(itemCount: Int = FLOATING_BAR_ITEM_COUNT): Int =
    itemCount * FLOATING_BAR_ITEM_MIN_WIDTH_DP + FLOATING_BAR_INNER_PADDING_DP

/** Larghezza disponibile per la barra a una data larghezza schermo. */
fun floatingBarAvailableWidthDp(screenWidthDp: Int): Int =
    (screenWidthDp - 2 * FLOATING_BAR_H_MARGIN_DP).coerceAtLeast(0)

/** True quando le voci non entrano: la barra scorre in orizzontale. */
fun floatingBarNeedsScroll(screenWidthDp: Int, itemCount: Int = FLOATING_BAR_ITEM_COUNT): Boolean =
    floatingBarMinContentWidthDp(itemCount) > floatingBarAvailableWidthDp(screenWidthDp)

/**
 * Distanza inferiore applicata dal CONTENITORE dell'app a TUTTE le
 * schermate (passo 474): la barra fluttuante globale (passo 473) e' in
 * sovrapposizione, quindi il contenitore riserva in basso la stessa
 * distanza dichiarata per la Home, cosi' l'ultima riga di OGNI
 * schermata resta raggiungibile e mai coperta dalla barra. La barra
 * resta FUORI da questa distanza (overlay sul contenitore esterno),
 * quindi la sua posizione non cambia.
 */
fun floatingBarContainerClearanceDp(): Int = FLOATING_BAR_CONTENT_CLEARANCE_DP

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

// ---- Barra FISSA (mockup 27, scelta di Nicola 2026-12-27 17:18:
// «5, il piu' sempre fisso»): la barra e' a tutta larghezza e
// SEMPRE visibile; sostituisce la scelta A a scomparsa (lotto 604)
// e la centrale rialzata a sole icone (lotto 589). ----

/** La barra non si nasconde mai: nessun ritardo di auto-hide. */
const val BAR_AUTO_HIDE_DELAY_MS: Long = Long.MAX_VALUE

/** Altezza dichiarata della barra fissa (icona+etichetta+padding). */
const val BAR_FIXED_HEIGHT_DP: Int = 60

/** Maniglia: non piu' resa (resta la costante per i check storici). */
const val BAR_HANDLE_HEIGHT_DP: Int = 5
const val BAR_HANDLE_WIDTH_DP: Int = 64
const val BAR_HANDLE_ZONE_HEIGHT_DP: Int = 28
const val BAR_SCROLL_DELTA_THRESHOLD_DP: Int = 4

/** Sempre visibile, qualunque idle: la scelta 27 supera l'auto-hide. */
fun barVisibleAfterIdle(facadePage: Boolean, visible: Boolean, idleMs: Long): Boolean = true

/** Sempre visibile, qualunque scorrimento. */
fun barVisibleAfterScroll(visible: Boolean, scrollDownDp: Int, atTop: Boolean): Boolean = true

/** La barra occupa sempre il suo spazio: clearance piena su ogni pagina. */
fun barContentClearanceDp(visible: Boolean, facadePage: Boolean): Int =
    FLOATING_BAR_CONTENT_CLEARANCE_DP
