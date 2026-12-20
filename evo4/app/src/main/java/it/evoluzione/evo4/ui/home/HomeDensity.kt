package it.evoluzione.evo4.ui.home

/**
 * Passo densita' Home (passo 194, richiesta Nicola 2026-12-19: testi piu'
 * piccoli, schermate piu' dense). Costanti pure, nessuna dipendenza
 * Compose/Android, verificabili su host.
 *
 * Regole: ogni spaziatura e ogni dimensione testo della Home e' ridotta
 * rispetto alla baseline SPEC-HOME (card padding 18dp, distanza card 14dp,
 * hero 24sp, delta 36sp displaySmall M3, numeri card 22sp); i target
 * toccabili restano >= 48dp (SPEC §1 e accessibilita': la densita' non
 * si ottiene riducendo i target). Nessun valore viene aumentato.
 */
object HomeDensity {
    // Spaziature (dp) — baseline SPEC tra parentesi
    const val SCREEN_H_PADDING_DP = 12 // (16)
    const val SCREEN_V_PADDING_DP = 8 // (12 implicito)
    const val CARD_SPACING_DP = 10 // (14)
    const val CARD_PADDING_DP = 12 // (18)
    const val CARD_RADIUS_DP = 16 // (20)
    const val LABEL_GAP_DP = 6 // (8)
    const val INNER_GAP_DP = 6 // (8)
    const val SYNC_H_PADDING_DP = 12 // (18)
    const val SYNC_V_PADDING_DP = 8 // (12)
    const val ROW_SPACING_DP = 10 // (14)
    const val SPARK_HEIGHT_DP = 40 // (48)

    // Target toccabili: INVARIATI, mai ridotti dalla densita'
    const val BUTTON_HEIGHT_DP = 48
    const val QUICK_ADD_SIZE_DP = 52

    // Testi (sp) — baseline M3/SPEC tra parentesi
    const val HERO_TITLE_SP = 20.0 // headlineSmall (24)
    const val BALANCE_NUMBER_SP = 32.0 // displaySmall M3 (36; SPEC ridotto 40)
    const val CARD_NUMBER_SP = 20.0 // titleLarge (22)
    const val DIARY_SUMMARY_SP = 15.0 // titleMedium (16)
    const val LABEL_SP = 12.0 // labelLarge (14)
    const val BODY_SP = 13.0 // bodyMedium (14)
    const val SMALL_SP = 11.5 // bodySmall (12.5 SPEC)
}
