package it.evoluzione.evo4.navigation

/**
 * Navigazione da SPEC-HOME §2.8 — solo struttura/rotte.
 * Ordine (lotto 582): Oggi · Allenamento · Dashboard (centro) ·
 * Diario · Altro · + Inserisci (apre il foglio di inserimento
 * rapido, non naviga).
 * Home (Oggi) implementata da SPEC-HOME (disegno approvato il 2026-12-19);
 * la barra naviga verso Allenamento/Diario/Altro tramite le stesse rotte.
 */
enum class EvoDestination(val route: String, val label: String) {
    OGGI("oggi", "Oggi"),
    ALLENAMENTO("allenamento", "Allenamento"),
    DASHBOARD("dashboard", "Dashboard"),
    DIARIO("diario", "Diario"),
    ALTRO("altro", "Altro"),
}

/**
 * Destinazione di AVVIO dell'app (lotto 910, E94/scheda n. 16,
 * ordine di Nicola 2026-12-29): l'app si apre SEMPRE sulla
 * Dashboard. Sede unica e pura della decisione: MainActivity nasce
 * con questa destinazione attiva; le altre restano a un tap.
 */
val EvoStartDestination: EvoDestination = EvoDestination.DASHBOARD

enum class QuickAddAction(val label: String) {
    PASTO("Pasto"), MISURA("Misura"), ALLENAMENTO("Allenamento"), ACQUA_NOTA("Acqua/nota"),
}

/** Voci della barra, nell'ordine di visualizzazione (lotto 582):
 * il centro e' la DASHBOARD; in fondo, dopo «Altro», la voce
 * «+ Inserisci» che apre gli inserimenti manuali (scelta finale
 * di Nicola 2026-12-25 15:33: solo barra scorrevole). */
sealed interface BottomBarItem {
    data class Dest(val destination: EvoDestination) : BottomBarItem
    data object Insert : BottomBarItem
}

val EvoBottomBar: List<BottomBarItem> = listOf(
    BottomBarItem.Dest(EvoDestination.OGGI),
    BottomBarItem.Dest(EvoDestination.ALLENAMENTO),
    BottomBarItem.Dest(EvoDestination.DASHBOARD),
    BottomBarItem.Dest(EvoDestination.DIARIO),
    BottomBarItem.Dest(EvoDestination.ALTRO),
    BottomBarItem.Insert,
)
