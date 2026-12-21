import it.evoluzione.evo4.ui.home.HomeDensity
import it.evoluzione.evo4.ui.theme.AppDensity

fun main() {
    // Spaziature condivise: coincidono con HomeDensity (una sola griglia)
    check(AppDensity.SCREEN_H_PADDING_DP == HomeDensity.SCREEN_H_PADDING_DP && AppDensity.SCREEN_H_PADDING_DP < 16) { "padding orizzontale" }
    check(AppDensity.SCREEN_V_PADDING_DP == HomeDensity.SCREEN_V_PADDING_DP && AppDensity.SCREEN_V_PADDING_DP < 12) { "padding verticale" }
    check(AppDensity.CARD_SPACING_DP == HomeDensity.CARD_SPACING_DP && AppDensity.CARD_SPACING_DP < 14) { "distanza card" }
    check(AppDensity.CARD_PADDING_DP == HomeDensity.CARD_PADDING_DP && AppDensity.CARD_PADDING_DP < 18) { "padding card" }
    check(AppDensity.CARD_RADIUS_DP == HomeDensity.CARD_RADIUS_DP && AppDensity.CARD_RADIUS_DP < 20) { "raggio card" }
    check(AppDensity.INNER_GAP_DP == 4 && AppDensity.INNER_GAP_DP <= HomeDensity.LABEL_GAP_DP) { "gap interno" }
    // Target toccabili mai ridotti
    check(AppDensity.MIN_TARGET_DP == 48 && AppDensity.MIN_TARGET_DP >= 48) { "target minimo" }
    // Testi: un passo sotto la baseline M3, positivi e in gerarchia
    check(AppDensity.SCREEN_TITLE_SP == 20.0 && AppDensity.SCREEN_TITLE_SP == HomeDensity.HERO_TITLE_SP && AppDensity.SCREEN_TITLE_SP < 24.0) { "titolo schermata" }
    check(AppDensity.ENTRY_TITLE_SP == 15.0 && AppDensity.ENTRY_TITLE_SP == HomeDensity.DIARY_SUMMARY_SP && AppDensity.ENTRY_TITLE_SP < 16.0) { "titolo voce" }
    check(AppDensity.BODY_SP == 13.0 && AppDensity.BODY_SP == HomeDensity.BODY_SP && AppDensity.BODY_SP < 14.0) { "body" }
    check(AppDensity.SMALL_SP == 11.5 && AppDensity.SMALL_SP == HomeDensity.SMALL_SP && AppDensity.SMALL_SP < 12.5) { "small" }
    check(AppDensity.BACK_LABEL_SP == 12.0 && AppDensity.BACK_LABEL_SP == HomeDensity.LABEL_SP && AppDensity.BACK_LABEL_SP < 14.0) { "label indietro" }
    check(AppDensity.SCREEN_TITLE_SP > AppDensity.ENTRY_TITLE_SP && AppDensity.ENTRY_TITLE_SP > AppDensity.BODY_SP &&
        AppDensity.BODY_SP > AppDensity.BACK_LABEL_SP && AppDensity.BACK_LABEL_SP > AppDensity.SMALL_SP) { "gerarchia testi preservata" }
    println("AppDensityCheck OK: spaziature secondarie allineate a HomeDensity (12/8/10/12dp, raggio 16dp) e testi 20/15/13/12/11,5sp sotto baseline M3, gerarchia preservata, target minimo invariato a 48dp")
}
