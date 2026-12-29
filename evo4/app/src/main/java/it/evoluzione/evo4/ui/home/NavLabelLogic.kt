package it.evoluzione.evo4.ui.home

/**
 * Politica etichette della barra di navigazione in basso (passo 389;
 * rifatta al passo 407 dopo la recidiva provata sul dispositivo reale:
 * con la sola dimensione per lunghezza, sul S25 di Nicola «Allenamento»
 * restava tronca — «Allenament» — perche' le metriche reali del
 * dispositivo (spaziatura lettere del tema, larghezza utile della voce)
 * mangiano il margine calcolato su host).
 *
 * Regola alla radice (passo 407): la dimensione si sceglie con un
 * MODELLO DI LARGHEZZA dichiarato e un margine di sicurezza reale:
 * - larghezza utile minima garantita per voce: [NAV_LABEL_SLOT_MIN_DP]
 *   dp (schermo stretto diviso per le 5 voci, meno gli spazi interni
 *   della voce di navigazione);
 * - larghezza stimata del testo: somma per carattere (maiuscole piu'
 *   larghe, «+» stretto) a [NAV_LABEL_SAFETY] di margine;
 * - si prende la dimensione PIU' GRANDE nella scala che, col margine,
 *   entra nella larghezza utile; spaziatura lettere azzerata in
 *   schermata (la Text della barra la imposta a 0).
 * Etichetta sempre su UNA riga, parola mai spezzata (softWrap=false).
 * La verifica finale resta a vista sul dispositivo (screenshot remoto
 * dopo la consegna), dichiarata nel rapporto di release.
 */
data class NavLabelSpec(
    val maxLines: Int,
    val softWrap: Boolean,
    val fontSizeSp: Int,
)

/** Etichette visibili della barra (lotto 915, scheda n. 19):
 * Oggi · Allenamento · Diario · Dashboard · Altro (separato).
 * Il «+» non ha etichetta in barra: e' il cerchietto sopra. */
val NAV_BAR_LABELS: List<String> = listOf("Oggi", "Allenamento", "Diario", "Dashboard", "Altro")

/** Larghezza utile minima per voce della barra, in dp (voce stretta, margine incluso). */
const val NAV_LABEL_SLOT_MIN_DP: Int = 56

/** Margine di sicurezza sulle metriche reali del dispositivo (passo 407). */
const val NAV_LABEL_SAFETY: Double = 1.30

/** Scala delle dimensioni candidate, dalla piu' grande alla piu' piccola. */
val NAV_LABEL_SIZE_SCALE: List<Int> = listOf(11, 10, 9, 8, 7)

/** Larghezza stimata di un carattere, in unita' della dimensione del testo. */
fun navLabelCharWidthFactor(ch: Char): Double = when {
    ch == '+' -> 0.62
    ch.isUpperCase() -> 0.68
    ch in "ilj.,'" -> 0.32
    ch in "mw" -> 0.85
    else -> 0.55
}

/** Larghezza stimata del testo a [fontSizeSp], in dp, SENZA margine di sicurezza. */
fun navLabelEstimatedWidthDp(label: String, fontSizeSp: Int): Double =
    label.sumOf { navLabelCharWidthFactor(it) } * fontSizeSp

/** True se l'etichetta, alla dimensione data, entra nella larghezza utile col margine. */
fun navLabelFits(label: String, fontSizeSp: Int, slotWidthDp: Int = NAV_LABEL_SLOT_MIN_DP): Boolean =
    navLabelEstimatedWidthDp(label, fontSizeSp) * NAV_LABEL_SAFETY <= slotWidthDp

fun navLabelSpec(label: String): NavLabelSpec {
    val size = NAV_LABEL_SIZE_SCALE.firstOrNull { navLabelFits(label, it) } ?: NAV_LABEL_SIZE_SCALE.last()
    return NavLabelSpec(maxLines = 1, softWrap = false, fontSizeSp = size)
}

/** True solo se l'etichetta sta su una riga sola senza spezzare la parola. */
fun navLabelStaysWhole(label: String): Boolean {
    val spec = navLabelSpec(label)
    return spec.maxLines == 1 && !spec.softWrap && label.isNotBlank() &&
        navLabelFits(label, spec.fontSizeSp)
}
