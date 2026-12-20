import it.evoluzione.evo4.ui.home.HomeDensity

fun main() {
    // Ogni spaziatura ridotta rispetto alla baseline SPEC-HOME, nessuna aumentata
    check(HomeDensity.SCREEN_H_PADDING_DP == 12 && HomeDensity.SCREEN_H_PADDING_DP < 16) { "padding orizzontale" }
    check(HomeDensity.SCREEN_V_PADDING_DP == 8 && HomeDensity.SCREEN_V_PADDING_DP < 12) { "padding verticale" }
    check(HomeDensity.CARD_SPACING_DP == 10 && HomeDensity.CARD_SPACING_DP < 14) { "distanza card" }
    check(HomeDensity.CARD_PADDING_DP == 12 && HomeDensity.CARD_PADDING_DP < 18) { "padding card" }
    check(HomeDensity.CARD_RADIUS_DP == 16 && HomeDensity.CARD_RADIUS_DP < 20) { "raggio card" }
    check(HomeDensity.LABEL_GAP_DP == 6 && HomeDensity.LABEL_GAP_DP < 8) { "gap label" }
    check(HomeDensity.INNER_GAP_DP == 6 && HomeDensity.INNER_GAP_DP < 8) { "gap interno" }
    check(HomeDensity.SYNC_H_PADDING_DP == 12 && HomeDensity.SYNC_H_PADDING_DP < 18) { "sync h" }
    check(HomeDensity.SYNC_V_PADDING_DP == 8 && HomeDensity.SYNC_V_PADDING_DP < 12) { "sync v" }
    check(HomeDensity.ROW_SPACING_DP == 10 && HomeDensity.ROW_SPACING_DP < 14) { "riga doppia" }
    check(HomeDensity.SPARK_HEIGHT_DP == 40 && HomeDensity.SPARK_HEIGHT_DP < 48) { "sparkline" }
    // Target toccabili mai ridotti
    check(HomeDensity.BUTTON_HEIGHT_DP == 48 && HomeDensity.BUTTON_HEIGHT_DP >= 48) { "target pulsante" }
    check(HomeDensity.QUICK_ADD_SIZE_DP == 52 && HomeDensity.QUICK_ADD_SIZE_DP >= 48) { "target +" }
    // Testi: un passo sotto la baseline, tutti positivi e ordinati
    check(HomeDensity.HERO_TITLE_SP == 20.0 && HomeDensity.HERO_TITLE_SP < 24.0) { "hero" }
    check(HomeDensity.BALANCE_NUMBER_SP == 32.0 && HomeDensity.BALANCE_NUMBER_SP < 36.0) { "delta" }
    check(HomeDensity.CARD_NUMBER_SP == 20.0 && HomeDensity.CARD_NUMBER_SP < 22.0) { "numeri card" }
    check(HomeDensity.DIARY_SUMMARY_SP == 15.0 && HomeDensity.DIARY_SUMMARY_SP < 16.0) { "diario" }
    check(HomeDensity.LABEL_SP == 12.0 && HomeDensity.LABEL_SP < 14.0) { "label" }
    check(HomeDensity.BODY_SP == 13.0 && HomeDensity.BODY_SP < 14.0) { "body" }
    check(HomeDensity.SMALL_SP == 11.5 && HomeDensity.SMALL_SP < 12.5) { "small" }
    check(HomeDensity.BALANCE_NUMBER_SP > HomeDensity.HERO_TITLE_SP && HomeDensity.HERO_TITLE_SP >= HomeDensity.CARD_NUMBER_SP &&
        HomeDensity.CARD_NUMBER_SP > HomeDensity.DIARY_SUMMARY_SP && HomeDensity.DIARY_SUMMARY_SP > HomeDensity.BODY_SP &&
        HomeDensity.BODY_SP > HomeDensity.LABEL_SP && HomeDensity.LABEL_SP > HomeDensity.SMALL_SP) { "gerarchia testi preservata" }
    println("HomeDensityCheck OK: spaziature Home 12/8/10/12dp e testi 20/32/20/15/12/13/11,5sp sotto baseline SPEC, gerarchia preservata, target toccabili invariati a 48/52dp")
}
