import it.evoluzione.evo4.ui.accessibilita.A11yColorPair
import it.evoluzione.evo4.ui.accessibilita.A11yTarget
import it.evoluzione.evo4.ui.accessibilita.A11yTextSample
import it.evoluzione.evo4.ui.accessibilita.A11yThemeMode
import it.evoluzione.evo4.ui.accessibilita.AA_LARGE_TEXT_RATIO
import it.evoluzione.evo4.ui.accessibilita.AA_NORMAL_TEXT_RATIO
import it.evoluzione.evo4.ui.accessibilita.MIN_TARGET_DP
import it.evoluzione.evo4.ui.accessibilita.REQUIRED_FONT_SCALE_PERCENT
import it.evoluzione.evo4.ui.accessibilita.AccessibilityStore
import it.evoluzione.evo4.ui.accessibilita.addA11yPair
import it.evoluzione.evo4.ui.accessibilita.addA11yTarget
import it.evoluzione.evo4.ui.accessibilita.addA11yTextSample
import it.evoluzione.evo4.ui.accessibilita.buildAccessibilityAudit
import it.evoluzione.evo4.ui.accessibilita.buildAccessibilityUiState
import it.evoluzione.evo4.ui.accessibilita.parseA11yIcon
import it.evoluzione.evo4.ui.accessibilita.parseA11yScale
import it.evoluzione.evo4.ui.accessibilita.parseA11yTextSamples
import it.evoluzione.evo4.ui.accessibilita.parseA11yTheme
import it.evoluzione.evo4.ui.accessibilita.persistAccessibilityData
import it.evoluzione.evo4.ui.accessibilita.removeA11yPair
import it.evoluzione.evo4.ui.accessibilita.removeA11yTarget
import it.evoluzione.evo4.ui.accessibilita.removeA11yTextSample
import it.evoluzione.evo4.ui.accessibilita.serializeA11yTextSamples
import it.evoluzione.evo4.ui.accessibilita.contrastRatio
import it.evoluzione.evo4.ui.accessibilita.formatContrastRatio
import it.evoluzione.evo4.ui.accessibilita.parseA11yPairs
import it.evoluzione.evo4.ui.accessibilita.parseA11yTargets
import it.evoluzione.evo4.ui.accessibilita.parseHexColor
import it.evoluzione.evo4.ui.accessibilita.scaledTextSizeSp
import it.evoluzione.evo4.ui.accessibilita.serializeA11yPairs
import it.evoluzione.evo4.ui.accessibilita.serializeA11yTargets
import kotlin.math.abs

/**
 * Verifica host Accessibilita' (P1-27 da mappa checklist R230):
 * tema/icona solo dichiarati, contrasto AA calcolato WCAG dai soli
 * colori dichiarati (fixture sui token reali SPEC-HOME), font 130%
 * solo da scala dichiarata, target >= 48 dp su entrambi i lati.
 */
fun main() {
    check(AA_NORMAL_TEXT_RATIO == 4.5 && AA_LARGE_TEXT_RATIO == 3.0 && MIN_TARGET_DP == 48 && REQUIRED_FONT_SCALE_PERCENT == 130) { "costanti dichiarate AA/target/font" }
    check(parseHexColor("#C7CEDA") == 0xC7CEDA && parseHexColor("2fce7e") == 0x2FCE7E) { "hex valido con/senza # e minuscole" }
    check(parseHexColor("#12345") == null && parseHexColor("GGGGGG") == null && parseHexColor("") == null && parseHexColor(null) == null && parseHexColor("#1234567") == null) { "hex non valido rifiutato, mai corretto" }

    fun approx(actual: Double?, expected: Double) = actual != null && abs(actual - expected) < 0.05
    // Rapporti calcolati sui token reali EvoTokens (SPEC-HOME): valori attesi da calcolo WCAG indipendente.
    check(approx(contrastRatio("#FFFFFF", "#000000"), 21.0)) { "bianco/nero 21: ${contrastRatio("#FFFFFF", "#000000")}" }
    check(approx(contrastRatio("#C7CEDA", "#0B0E13"), 12.21)) { "Silver su Bg: ${contrastRatio("#C7CEDA", "#0B0E13")}" }
    check(approx(contrastRatio("#8A94A6", "#0B0E13"), 6.32)) { "SilverDim su Bg: ${contrastRatio("#8A94A6", "#0B0E13")}" }
    check(approx(contrastRatio("#2FCE7E", "#0B0E13"), 9.44)) { "Primary su Bg: ${contrastRatio("#2FCE7E", "#0B0E13")}" }
    check(approx(contrastRatio("#06240F", "#2FCE7E"), 8.09)) { "OnPrimary su Primary: ${contrastRatio("#06240F", "#2FCE7E")}" }
    check(approx(contrastRatio("#263042", "#0B0E13"), 1.46)) { "Divider su Bg (non testo): ${contrastRatio("#263042", "#0B0E13")}" }
    check(contrastRatio("#XYZXYZ", "#0B0E13") == null) { "rapporto con colore non valido = null" }
    check(formatContrastRatio(12.214) == "12,21" && formatContrastRatio(4.5) == "4,5") { "formato rapporto italiano: ${formatContrastRatio(12.214)}" }
    check(scaledTextSizeSp(16.0, 130) == 20.8 && scaledTextSizeSp(12.0, 130) == 15.6 && scaledTextSizeSp(14.0, 100) == 14.0) { "dimensioni scalate dichiarate" }

    val tokenPairs = listOf(
        A11yColorPair("Testo principale su sfondo", "#C7CEDA", "#0B0E13"),
        A11yColorPair("Testo attenuato su sfondo", "#8A94A6", "#0B0E13"),
        A11yColorPair("Primario su sfondo", "#2FCE7E", "#0B0E13"),
        A11yColorPair("Testo su primario", "#06240F", "#2FCE7E"),
        A11yColorPair("Oro su superficie", "#E8B54D", "#161C26"),
    )
    val okTargets = listOf(A11yTarget("Voce barra", 48, 48), A11yTarget("Pulsante conferma", 120, 52))
    val samples = listOf(A11yTextSample("Corpo", 16.0), A11yTextSample("Nota", 12.0))
    val full = buildAccessibilityAudit(A11yThemeMode.SCURO, "Bozza B", tokenPairs, okTargets, samples, 130)
    check(full.fullyCompliant && full.passingPairs == 5 && full.failingPairs == 0 && full.passingTargets == 2 && full.fontScenarioCovered && !full.systemReadConnected) { "scenario completo dichiarato conforme, lettura sistema dichiarata non collegata: ${full.statusText}" }
    check(full.textResults.map { it.scaledSizeSp } == listOf(20.8, 15.6)) { "campioni scalati al 130%: ${full.textResults}" }
    check(full.statusText.contains("conformita' completa sui dati dichiarati") && full.statusText.contains("icona «Bozza B»")) { "riepilogo completo dichiarato: ${full.statusText}" }

    val mixed = buildAccessibilityAudit(
        A11yThemeMode.SCURO, "Bozza B",
        tokenPairs + listOf(
            A11yColorPair("Divisore come testo", "#263042", "#0B0E13"),
            A11yColorPair("Grigio medio normale", "#777777", "#FFFFFF"),
            A11yColorPair("Grigio medio grande", "#777777", "#FFFFFF", largeText = true),
            A11yColorPair("Colore rotto", "#ZZZZZZ", "#0B0E13"),
        ),
        okTargets + listOf(A11yTarget("Chip piccolo", 44, 48), A11yTarget("Target rotto", 0, 48)),
        samples, 100)
    check(!mixed.fullyCompliant && mixed.rejectedPairs == 1) { "coppia non valida rifiutata e conteggiata: ${mixed.statusText}" }
    check(mixed.pairResults.first { it.pair.name == "Divisore come testo" }.passes == false) { "Divider come testo normale NON conforme dichiarato" }
    check(mixed.pairResults.first { it.pair.name == "Grigio medio normale" }.passes == false &&
        mixed.pairResults.first { it.pair.name == "Grigio medio grande" }.passes == true) { "stessa coppia: soglia 4.5 normale vs 3.0 grande" }
    check(mixed.failingTargets == 2 && mixed.targetResults.first { it.target.name == "Chip piccolo" }.statusText.contains("NON conforme") &&
        mixed.targetResults.first { it.target.name == "Target rotto" }.statusText.contains("mai arrotondato")) { "target sotto 48 e non valido dichiarati: ${mixed.targetResults}" }
    check(!mixed.fontScenarioCovered && mixed.fontScalePercent == 100 && mixed.statusText.contains("NON coperto")) { "scala 100%: scenario 130% NON coperto dichiarato, mai presunto: ${mixed.statusText}" }

    val empty = buildAccessibilityAudit(null, "  ", emptyList(), emptyList(), emptyList(), 130)
    check(!empty.fullyCompliant && empty.themeMode == null && empty.iconName == null && empty.passingPairs == 0 &&
        empty.statusText.contains("tema NON dichiarato") && empty.statusText.contains("icona NON dichiarata")) { "vuoto onesto: tema/icona mai presunti: ${empty.statusText}" }
    val badScale = buildAccessibilityAudit(A11yThemeMode.CHIARO, "Icona", tokenPairs, okTargets, samples + A11yTextSample("Rotto", 0.0), 0)
    check(badScale.fontScalePercent == null && badScale.rejectedTextSamples == 3 && !badScale.fontScenarioCovered) { "scala non valida: campioni rifiutati conteggiati, mai corretti: ${badScale.statusText}" }

    // Persistenza roundtrip/tollerante
    check(parseA11yPairs(serializeA11yPairs(tokenPairs)) == tokenPairs) { "roundtrip coppie esatto" }
    check(parseA11yTargets(serializeA11yTargets(okTargets)) == okTargets) { "roundtrip target esatto" }
    check(parseA11yPairs(null).isEmpty() && parseA11yTargets("").isEmpty()) { "parse vuoto onesto" }
    check(parseA11yPairs("Rotta|#ZZZZZZ|#0B0E13|NORMALE\nSenza tipo|#C7CEDA|#0B0E13|MEDIO\nOk|#C7CEDA|#0B0E13|GRANDE") ==
        listOf(A11yColorPair("Ok", "#C7CEDA", "#0B0E13", true))) { "parse coppie tollerante: invalide/corrotte saltate" }
    check(parseA11yTargets("Rotto|x|48\nZero|0|48\nOk|48|48") == listOf(A11yTarget("Ok", 48, 48))) { "parse target tollerante: corrotti/non positivi saltati" }

    println("AccessibilityCheck OK: tema/icona solo dichiarati e lettura sistema dichiarata non collegata, contrasto AA WCAG calcolato dai soli colori dichiarati con coppie reali dei token conformi e non conformi dichiarate, font 130% coperto solo da scala dichiarata con campioni scalati calcolati, target >= 48 dp su entrambi i lati con sotto-soglia e non validi dichiarati, persistenza roundtrip/tollerante")

    // --- Schermata (passo 153): stato/store derivati dai soli dichiarati ---
    val uiFull = buildAccessibilityUiState(A11yThemeMode.SCURO, "Bozza B", tokenPairs, okTargets, samples, 130)
    check(uiFull.audit.fullyCompliant && uiFull.fontScalePercent == 130 && !uiFull.systemReadConnected) { "stato schermata completo conforme: ${uiFull.statusText}" }
    val uiEmpty = buildAccessibilityUiState(null, null, emptyList(), emptyList(), emptyList(), null)
    check(uiEmpty.fontScalePercent == null && !uiEmpty.audit.fullyCompliant && uiEmpty.audit.fontScalePercent == null) { "stato schermata vuoto onesto: scala mai presunta: ${uiEmpty.statusText}" }
    check(buildAccessibilityUiState(null, null, emptyList(), emptyList(), emptyList(), 999).fontScalePercent == null) { "scala fuori intervallo = non dichiarata, mai corretta" }
    val dupPair = addA11yPair(tokenPairs, A11yColorPair("testo principale su sfondo", "#FFFFFF", "#000000"))
    check(dupPair.reason != null && dupPair.pairs == tokenPairs) { "coppia duplicata rifiutata senza modifiche" }
    check(addA11yPair(tokenPairs, A11yColorPair("Rotta", "#ZZZ", "#000000")).reason != null) { "coppia con colore non valido rifiutata in schermata" }
    check(removeA11yPair(tokenPairs, "Assente").reason != null && removeA11yPair(tokenPairs, tokenPairs[0].name).pairs.size == 4) { "rimozione coppia: assente rifiutata, presente rimossa" }
    check(addA11yTarget(okTargets, A11yTarget("Zero", 0, 48)).reason != null && addA11yTarget(okTargets, A11yTarget("Ok2", 48, 48)).targets.size == 3) { "target non positivo rifiutato, valido aggiunto" }
    check(removeA11yTarget(okTargets, "Assente").reason != null) { "rimozione target assente rifiutata" }
    check(addA11yTextSample(samples, A11yTextSample("Rotto", 0.0)).reason != null && addA11yTextSample(samples, A11yTextSample("Titolo", 20.0)).samples.size == 3) { "campione non positivo rifiutato, valido aggiunto" }
    check(removeA11yTextSample(samples, "Assente").reason != null) { "rimozione campione assente rifiutata" }
    check(parseA11yTextSamples(serializeA11yTextSamples(samples)) == samples && parseA11yTextSamples("Rotto|x\nZero|0").isEmpty()) { "persistenza campioni roundtrip/tollerante" }
    check(parseA11yTheme("SCURO") == A11yThemeMode.SCURO && parseA11yTheme("LUNARE") == null && parseA11yIcon("  ") == null && parseA11yScale("130") == 130 && parseA11yScale("999") == null) { "parse tema/icona/scala tollerante" }
    var memTheme: String? = null; var memIcon: String? = null; var memPairs: String? = null; var memTargets: String? = null; var memSamples: String? = null; var memScale: String? = null
    val store = object : AccessibilityStore {
        override fun readThemeRaw(): String? = memTheme; override fun writeThemeRaw(raw: String) { memTheme = raw }
        override fun readIconRaw(): String? = memIcon; override fun writeIconRaw(raw: String) { memIcon = raw }
        override fun readPairsRaw(): String? = memPairs; override fun writePairsRaw(raw: String) { memPairs = raw }
        override fun readTargetsRaw(): String? = memTargets; override fun writeTargetsRaw(raw: String) { memTargets = raw }
        override fun readSamplesRaw(): String? = memSamples; override fun writeSamplesRaw(raw: String) { memSamples = raw }
        override fun readScaleRaw(): String? = memScale; override fun writeScaleRaw(raw: String) { memScale = raw }
    }
    val persisted = persistAccessibilityData(store, A11yThemeMode.SCURO, "Bozza B", tokenPairs, okTargets, samples, 130)
    check(persisted.audit.fullyCompliant && parseA11yTheme(store.readThemeRaw()) == A11yThemeMode.SCURO && parseA11yIcon(store.readIconRaw()) == "Bozza B" && parseA11yPairs(store.readPairsRaw()) == tokenPairs && parseA11yTargets(store.readTargetsRaw()) == okTargets && parseA11yTextSamples(store.readSamplesRaw()) == samples && parseA11yScale(store.readScaleRaw()) == 130) { "salvataggio via store con rilettura esatta di tema, icona, coppie, target, campioni e scala" }
    println("AccessibilityCheck OK (schermata): stato con audit derivato dai soli dati dichiarati e lettura sistema dichiarata non collegata, scala mai presunta, aggiunte con duplicato/colore non valido/non positivo rifiutati senza modifiche, rimozioni con assente rifiutato, salvataggio via store con rilettura esatta")

}
