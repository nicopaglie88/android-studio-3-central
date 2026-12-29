package it.evoluzione.evo4.navigation

/**
 * Navigazione da SPEC-HOME §2.8 — solo struttura/rotte.
 * Ordine (lotto 915, E97/scheda n. 19, decisione di Nicola
 * 2026-12-29): Oggi · Allenamento · Diario · Dashboard, poi
 * «Altro» nel posto SEPARATO ex-Inserisci (oltre la linea).
 * Il «+» NON e' piu' una voce della barra: e' un cerchietto
 * verde SOPRA la barra (area Altro) che apre il foglio di
 * inserimento rapido esistente. SUPERA l'ordine del lotto 582
 * e la forma del mockup 27 per la barra.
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

/** Azioni del menu' «+» ridotto (lotto 952, sezione B, scheda
 * n. 24): restano Misura e la sola Acqua; Pasto e Allenamento
 * sono fuori dal menu' (si raggiungono dalle loro sezioni). */
enum class QuickAddAction(val label: String) {
    MISURA("Misura"), ACQUA("Acqua"),
}

/** Voci della barra, nell'ordine di visualizzazione (lotto 915,
 * scheda n. 19): Oggi · Allenamento · Diario · Dashboard a pari
 * peso, poi «Altro» come voce SEPARATA nel posto ex-Inserisci.
 * [Insert] resta come tipo per i check storici ma NON e' piu'
 * una voce della barra: il «+» vive sopra la barra. */
sealed interface BottomBarItem {
    data class Dest(val destination: EvoDestination) : BottomBarItem
    data object Insert : BottomBarItem

    /** «Altro» separato dalle destinazioni principali (scheda 19). */
    data object Other : BottomBarItem
}

val EvoBottomBar: List<BottomBarItem> = listOf(
    BottomBarItem.Dest(EvoDestination.OGGI),
    BottomBarItem.Dest(EvoDestination.ALLENAMENTO),
    BottomBarItem.Dest(EvoDestination.DIARIO),
    BottomBarItem.Dest(EvoDestination.DASHBOARD),
    BottomBarItem.Other,
)

/** Destinazione della voce separata «Altro» (scheda n. 19). */
val EvoOtherDestination: EvoDestination = EvoDestination.ALTRO
