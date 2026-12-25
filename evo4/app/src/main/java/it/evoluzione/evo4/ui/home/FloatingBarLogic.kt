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
const val FLOATING_BAR_CORNER_RADIUS_DP: Int = 30

/**
 * Margine orizzontale (passo 477, collaudo Nicola 2026-12-24 07:31):
 * la rifinitura 473 (28dp) l'aveva resa TROPPO STRETTA — «Altro»
 * tagliata al bordo: ALLUNGATA a ~14dp per lato, cosi' le 5 voci
 * entrano intere senza scorrimento alle larghezze reali.
 */
const val FLOATING_BAR_H_MARGIN_DP: Int = 14

/**
 * Spazio tra la barra e il bordo inferiore (oltre agli insets di
 * sistema; passo 477): la 473 l'aveva spinta troppo in basso (6dp) —
 * risollevata a ~12dp, sempre sopra la barra di sistema via insets.
 */
const val FLOATING_BAR_BOTTOM_GAP_DP: Int = 12

/** Alpha dello sfondo (passo 473): un pelo trasparente, 0,90. */
const val FLOATING_BAR_BACKGROUND_ALPHA: Float = 0.90f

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

/** Nome icona per rotta: mappa pura, la schermata la traduce in Icons. */
fun floatingBarIconName(route: String): String = when (route) {
    "oggi" -> "home"
    "allenamento" -> "fitness"
    "dashboard" -> "dashboard"
    "diario" -> "book"
    "altro" -> "more"
    "insert" -> "add"
    else -> "dot"
}

/** Larghezza minima di una voce: sotto questa le etichette si stringono. */
const val FLOATING_BAR_ITEM_MIN_WIDTH_DP: Int = 68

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

// ---- Barra a SCOMPARSA (lotto 604, scelta A di Nicola 2026-12-25
// 22:01, mockup «12-Dashboard-armoniosa-A»): logica pura della
// visibilita', la schermata/contenitore rende solo questa. ----

/** Ritardo di auto-scomparsa sulle pagine a facciata unica: ~3 s senza tocchi. */
const val BAR_AUTO_HIDE_DELAY_MS: Long = 3000L

/** Maniglia che resta a barra nascosta: linea sottile ~5dp, centrata, neutra. */
const val BAR_HANDLE_HEIGHT_DP: Int = 5
const val BAR_HANDLE_WIDTH_DP: Int = 64

/** Zona di richiamo al bordo inferiore: tocco o swipe verso l'alto da qui riapre la barra. */
const val BAR_HANDLE_ZONE_HEIGHT_DP: Int = 28

/** Soglia (dp) oltre la quale un delta di scorrimento cambia la visibilita'. */
const val BAR_SCROLL_DELTA_THRESHOLD_DP: Int = 4

/**
 * Visibilita' dopo un periodo senza tocchi: SOLO le pagine a
 * facciata unica (Dashboard) nascondono la barra dopo il ritardo;
 * sulle pagine con scorrimento la barra resta finche' non si scorre.
 */
fun barVisibleAfterIdle(facadePage: Boolean, visible: Boolean, idleMs: Long): Boolean =
    if (!facadePage) visible else visible && idleMs < BAR_AUTO_HIDE_DELAY_MS

/**
 * Visibilita' dopo uno scorrimento (pagine con scroll): scorrere
 * verso il BASSO (delta positivo = contenuto che scorre in su) la
 * nasconde, scorrere verso l'ALTO la mostra; a inizio pagina
 * (atTop) e' SEMPRE visibile. Delta sotto soglia: invariata.
 */
fun barVisibleAfterScroll(visible: Boolean, scrollDownDp: Int, atTop: Boolean): Boolean = when {
    atTop -> true
    scrollDownDp > BAR_SCROLL_DELTA_THRESHOLD_DP -> false
    scrollDownDp < -BAR_SCROLL_DELTA_THRESHOLD_DP -> true
    else -> visible
}

/**
 * Distanza inferiore dei contenuti secondo visibilita' e tipo di
 * pagina (spec. punto 1c): facciata unica = ALTEZZA PIENA (0, la
 * barra/maniglia e' overlay e non riserva spazio); pagine con
 * scroll a barra visibile = clearance piena (l'ultima riga resta
 * raggiungibile sopra la barra); a barra nascosta = solo la zona
 * della maniglia, mai la clearance piena.
 */
fun barContentClearanceDp(visible: Boolean, facadePage: Boolean): Int = when {
    facadePage -> 0
    visible -> FLOATING_BAR_CONTENT_CLEARANCE_DP
    else -> BAR_HANDLE_ZONE_HEIGHT_DP
}
