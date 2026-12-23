package it.evoluzione.evo4.ui.home

/**
 * Politica etichette della barra di navigazione in basso (passo 389,
 * correzione residua dalla verifica remota del 2026-12-23: «Allenamento»
 * appariva spezzata su due righe, «Allenam/ento», sul telefono di Nicola).
 *
 * La TextWrapPolicy del tema (passo 379) NON copre le etichette della
 * NavigationBar: qui la regola e' dichiarata alla radice per le etichette
 * della barra — UNA riga sola, parola mai spezzata (softWrap=false: il
 * testo non va a capo, resta intero sulla riga) e dimensione ridotta in
 * base alla lunghezza, cosi' l'etichetta piu' lunga («Allenamento»,
 * 11 caratteri) entra intera nella sua voce.
 */
data class NavLabelSpec(
    val maxLines: Int,
    val softWrap: Boolean,
    val fontSizeSp: Int,
)

/** Etichette visibili della barra, nell'ordine: le 4 destinazioni + il «+» centrale. */
val NAV_BAR_LABELS: List<String> = listOf("Oggi", "Allenamento", "+", "Diario", "Altro")

fun navLabelSpec(label: String): NavLabelSpec {
    val size = when {
        label.length <= 4 -> 11
        label.length <= 7 -> 10
        else -> 9
    }
    return NavLabelSpec(maxLines = 1, softWrap = false, fontSizeSp = size)
}

/** True solo se l'etichetta sta su una riga sola senza spezzare la parola. */
fun navLabelStaysWhole(label: String): Boolean {
    val spec = navLabelSpec(label)
    return spec.maxLines == 1 && !spec.softWrap && label.isNotBlank()
}
