package it.evoluzione.evo4.ui.theme

/**
 * Scala tipografica globale compatta (MODO VELOCE Nicola 2026-12-21):
 * valori puri, nessuna dipendenza Compose/Android, verificabili su host.
 * EvoTheme costruisce da qui la Typography Material 3 dell'app, cosi'
 * ogni schermata che usa gli stili del tema (senza copy(fontSize=...))
 * eredita testi piu' piccoli senza modifiche al proprio file.
 * Le voci chiave coincidono con AppDensity: titolo schermata 20sp,
 * titolo voce 15sp, corpo 13sp, piccolo 11,5sp, label 12sp.
 * Ogni valore e' sotto la baseline Material 3 (tra parentesi).
 */
object EvoTypeScale {
    const val DISPLAY_LARGE_SP = 48.0 // (57)
    const val DISPLAY_MEDIUM_SP = 38.0 // (45)
    const val DISPLAY_SMALL_SP = 30.0 // (36)
    const val HEADLINE_LARGE_SP = 27.0 // (32)
    const val HEADLINE_MEDIUM_SP = 23.0 // (28)
    const val HEADLINE_SMALL_SP = 20.0 // (24) = AppDensity.SCREEN_TITLE_SP
    const val TITLE_LARGE_SP = 19.0 // (22)
    const val TITLE_MEDIUM_SP = 15.0 // (16) = AppDensity.ENTRY_TITLE_SP
    const val TITLE_SMALL_SP = 12.5 // (14)
    const val BODY_LARGE_SP = 14.0 // (16)
    const val BODY_MEDIUM_SP = 13.0 // (14) = AppDensity.BODY_SP
    const val BODY_SMALL_SP = 11.5 // (12) = AppDensity.SMALL_SP
    const val LABEL_LARGE_SP = 12.0 // (14) = AppDensity.BACK_LABEL_SP
    const val LABEL_MEDIUM_SP = 11.0 // (12)
    const val LABEL_SMALL_SP = 10.0 // (11)
}
