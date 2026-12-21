package it.evoluzione.evo4.ui.theme

/**
 * Densita' condivisa per le schermate secondarie (passo 198: estensione
 * della densita' Home del passo 194, richiesta Nicola 2026-12-19: testi
 * piu' piccoli, schermate piu' dense). Costanti pure, nessuna dipendenza
 * Compose/Android, verificabili su host.
 *
 * Le spaziature condivise coincidono con HomeDensity (stessa griglia in
 * tutta l'app); i testi sono un passo sotto la baseline M3. I target
 * toccabili restano >= 48dp: la densita' non si ottiene riducendoli.
 * Nessun valore supera la baseline.
 */
object AppDensity {
    // Spaziature (dp) — allineate a HomeDensity, baseline SPEC tra parentesi
    const val SCREEN_H_PADDING_DP = 12 // (16)
    const val SCREEN_V_PADDING_DP = 8 // (12 implicito)
    const val CARD_SPACING_DP = 10 // (14)
    const val CARD_PADDING_DP = 12 // (18)
    const val CARD_RADIUS_DP = 16 // (20)
    const val INNER_GAP_DP = 4 // (4: gia' minimo nelle card secondarie, invariato)

    // Target toccabili: INVARIATI, mai ridotti dalla densita'
    const val MIN_TARGET_DP = 48

    // Testi (sp) — baseline M3 tra parentesi
    const val SCREEN_TITLE_SP = 20.0 // headlineSmall (24)
    const val ENTRY_TITLE_SP = 15.0 // titleMedium (16)
    const val BODY_SP = 13.0 // bodyMedium (14)
    const val SMALL_SP = 11.5 // bodySmall (12.5)
    const val BACK_LABEL_SP = 12.0 // labelLarge (14)
}
