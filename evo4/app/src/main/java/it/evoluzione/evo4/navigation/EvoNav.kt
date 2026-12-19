package it.evoluzione.evo4.navigation

/**
 * Navigazione a 5 voci da SPEC-HOME §2.8 — solo struttura/rotte.
 * Ordine fisso: Oggi · Allenamento · + (azione rapida, non una destinazione) · Diario · Altro.
 * Il «+» apre il foglio di inserimento rapido, non naviga.
 * Home (Oggi) implementata da SPEC-HOME (disegno approvato il 2026-12-19);
 * la barra naviga verso Allenamento/Diario/Altro tramite le stesse rotte.
 */
enum class EvoDestination(val route: String, val label: String) {
    OGGI("oggi", "Oggi"),
    ALLENAMENTO("allenamento", "Allenamento"),
    DIARIO("diario", "Diario"),
    ALTRO("altro", "Altro"),
}

enum class QuickAddAction(val label: String) {
    PASTO("Pasto"), MISURA("Misura"), ALLENAMENTO("Allenamento"), ACQUA_NOTA("Acqua/nota"),
}

/** Voci della barra, nell'ordine di visualizzazione; il centro è l'azione rapida. */
sealed interface BottomBarItem {
    data class Dest(val destination: EvoDestination) : BottomBarItem
    data object QuickAdd : BottomBarItem
}

val EvoBottomBar: List<BottomBarItem> = listOf(
    BottomBarItem.Dest(EvoDestination.OGGI),
    BottomBarItem.Dest(EvoDestination.ALLENAMENTO),
    BottomBarItem.QuickAdd,
    BottomBarItem.Dest(EvoDestination.DIARIO),
    BottomBarItem.Dest(EvoDestination.ALTRO),
)
