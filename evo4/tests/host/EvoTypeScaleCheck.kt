import it.evoluzione.evo4.ui.theme.AppDensity
import it.evoluzione.evo4.ui.theme.EvoTypeScale

fun main() {
    // Allineamento alle voci chiave AppDensity
    check(EvoTypeScale.HEADLINE_SMALL_SP == AppDensity.SCREEN_TITLE_SP) { "headlineSmall=titolo schermata" }
    check(EvoTypeScale.TITLE_MEDIUM_SP == AppDensity.ENTRY_TITLE_SP) { "titleMedium=titolo voce" }
    check(EvoTypeScale.BODY_MEDIUM_SP == AppDensity.BODY_SP) { "bodyMedium=corpo" }
    check(EvoTypeScale.BODY_SMALL_SP == AppDensity.SMALL_SP) { "bodySmall=piccolo" }
    check(EvoTypeScale.LABEL_LARGE_SP == AppDensity.BACK_LABEL_SP) { "labelLarge=label" }
    // Ogni stile sotto la baseline Material 3
    check(EvoTypeScale.DISPLAY_LARGE_SP < 57.0 && EvoTypeScale.DISPLAY_MEDIUM_SP < 45.0 && EvoTypeScale.DISPLAY_SMALL_SP < 36.0) { "display sotto baseline" }
    check(EvoTypeScale.HEADLINE_LARGE_SP < 32.0 && EvoTypeScale.HEADLINE_MEDIUM_SP < 28.0 && EvoTypeScale.HEADLINE_SMALL_SP < 24.0) { "headline sotto baseline" }
    check(EvoTypeScale.TITLE_LARGE_SP < 22.0 && EvoTypeScale.TITLE_MEDIUM_SP < 16.0 && EvoTypeScale.TITLE_SMALL_SP < 14.0) { "title sotto baseline" }
    check(EvoTypeScale.BODY_LARGE_SP < 16.0 && EvoTypeScale.BODY_MEDIUM_SP < 14.0 && EvoTypeScale.BODY_SMALL_SP < 12.0) { "body sotto baseline" }
    check(EvoTypeScale.LABEL_LARGE_SP < 14.0 && EvoTypeScale.LABEL_MEDIUM_SP < 12.0 && EvoTypeScale.LABEL_SMALL_SP < 11.0) { "label sotto baseline" }
    // Gerarchia monotona dentro ogni famiglia e valori positivi
    check(EvoTypeScale.DISPLAY_LARGE_SP > EvoTypeScale.DISPLAY_MEDIUM_SP && EvoTypeScale.DISPLAY_MEDIUM_SP > EvoTypeScale.DISPLAY_SMALL_SP) { "gerarchia display" }
    check(EvoTypeScale.HEADLINE_LARGE_SP > EvoTypeScale.HEADLINE_MEDIUM_SP && EvoTypeScale.HEADLINE_MEDIUM_SP > EvoTypeScale.HEADLINE_SMALL_SP) { "gerarchia headline" }
    check(EvoTypeScale.TITLE_LARGE_SP > EvoTypeScale.TITLE_MEDIUM_SP && EvoTypeScale.TITLE_MEDIUM_SP > EvoTypeScale.TITLE_SMALL_SP) { "gerarchia title" }
    check(EvoTypeScale.BODY_LARGE_SP > EvoTypeScale.BODY_MEDIUM_SP && EvoTypeScale.BODY_MEDIUM_SP > EvoTypeScale.BODY_SMALL_SP) { "gerarchia body" }
    check(EvoTypeScale.LABEL_LARGE_SP > EvoTypeScale.LABEL_MEDIUM_SP && EvoTypeScale.LABEL_MEDIUM_SP > EvoTypeScale.LABEL_SMALL_SP && EvoTypeScale.LABEL_SMALL_SP > 0.0) { "gerarchia label" }
    println("EvoTypeScaleCheck OK: scala globale 15 stili sotto baseline M3, voci chiave = AppDensity (20/15/13/11,5/12sp), gerarchie preservate")
}
