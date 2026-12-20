import it.evoluzione.evo4.ui.personalizzazione.DensityMode
import it.evoluzione.evo4.ui.personalizzazione.DensitySample
import it.evoluzione.evo4.ui.personalizzazione.HOME_SECTION_IDS
import it.evoluzione.evo4.ui.personalizzazione.HapticCategory
import it.evoluzione.evo4.ui.personalizzazione.HapticPreference
import it.evoluzione.evo4.ui.personalizzazione.ThemePreference
import it.evoluzione.evo4.ui.personalizzazione.PersonalizationStore
import it.evoluzione.evo4.ui.personalizzazione.addDensitySample
import it.evoluzione.evo4.ui.personalizzazione.buildPersonalizationState
import it.evoluzione.evo4.ui.personalizzazione.buildPersonalizationUiState
import it.evoluzione.evo4.ui.personalizzazione.moveHomeSection
import it.evoluzione.evo4.ui.personalizzazione.parseDensityMode
import it.evoluzione.evo4.ui.personalizzazione.parseDensitySamples
import it.evoluzione.evo4.ui.personalizzazione.persistPersonalizationData
import it.evoluzione.evo4.ui.personalizzazione.removeDensitySample
import it.evoluzione.evo4.ui.personalizzazione.removeHapticPreference
import it.evoluzione.evo4.ui.personalizzazione.serializeDensitySamples
import it.evoluzione.evo4.ui.personalizzazione.setHapticPreference
import it.evoluzione.evo4.ui.personalizzazione.parseHaptics
import it.evoluzione.evo4.ui.personalizzazione.parseHomeOrder
import it.evoluzione.evo4.ui.personalizzazione.parseThemePreference
import it.evoluzione.evo4.ui.personalizzazione.scaledSpacingDp
import it.evoluzione.evo4.ui.personalizzazione.serializeHaptics
import it.evoluzione.evo4.ui.personalizzazione.serializeHomeOrder

/**
 * Verifica host Personalizzazione (P1-29 da mappa checklist R230):
 * tema/densita'/haptics/ordine Home solo dichiarati, applicazioni
 * reali dichiarate non collegate, ordine efficace solo se
 * permutazione esatta delle 6 sezioni SPEC-HOME.
 */
fun main() {
    check(HOME_SECTION_IDS == listOf("stato", "hero", "bilancio", "passi-corpo", "diario", "trend")) { "sezioni Home SPEC-HOME dichiarate" }
    check(DensityMode.STANDARD.factorPercent == 100 && DensityMode.COMPATTA.factorPercent == 90 && DensityMode.DENSA.factorPercent == 80) { "fattori densita' dichiarati" }
    check(scaledSpacingDp(16.0, DensityMode.COMPATTA) == 14.4 && scaledSpacingDp(16.0, DensityMode.DENSA) == 12.8 && scaledSpacingDp(10.0, DensityMode.STANDARD) == 10.0) { "spaziature scalate dichiarate" }

    val allHaptics = listOf(
        HapticPreference(HapticCategory.NAVIGAZIONE, true),
        HapticPreference(HapticCategory.SELEZIONE, true),
        HapticPreference(HapticCategory.CONFERMA, false),
        HapticPreference(HapticCategory.ERRORE, true),
    )
    val samples = listOf(DensitySample("Padding card", 16.0), DensitySample("Gap riga", 10.0))
    val reordered = listOf("stato", "hero", "diario", "bilancio", "passi-corpo", "trend")
    val full = buildPersonalizationState(ThemePreference.SCURO, DensityMode.COMPATTA, allHaptics, samples, reordered)
    check(full.complete && full.effectiveHomeOrder == reordered && full.undeclaredHapticCategories.isEmpty() &&
        !full.themeApplicationConnected && !full.systemFollowConnected && !full.hapticsDeviceConnected) { "scenario completo dichiarato, applicazioni reali dichiarate non collegate: ${full.statusText}" }
    check(full.densityResults.map { it.scaledDp } == listOf(14.4, 9.0)) { "campioni scalati al 90%: ${full.densityResults}" }
    check(full.statusText.contains("personalizzazione completa sui dati dichiarati")) { "riepilogo completo: ${full.statusText}" }

    val mixed = buildPersonalizationState(
        ThemePreference.SISTEMA, DensityMode.DENSA,
        allHaptics + HapticPreference(HapticCategory.CONFERMA, true),
        samples + DensitySample("Rotto", 0.0),
        listOf("stato", "hero", "hero", "sconosciuta", "trend"))
    check(!mixed.complete && mixed.rejectedHapticDuplicates == 1 && mixed.haptics.first { it.category == HapticCategory.CONFERMA }.enabled == false) { "duplicato haptics rifiutato, vale la prima dichiarazione: ${mixed.statusText}" }
    check(mixed.rejectedDensitySamples == 1 && mixed.densityResults.last().scaledDp == null) { "campione non positivo rifiutato, mai corretto" }
    check(mixed.effectiveHomeOrder == null && mixed.duplicateHomeIds == listOf("hero") && mixed.rejectedHomeIds == listOf("sconosciuta") &&
        mixed.missingHomeIds == listOf("bilancio", "passi-corpo", "diario")) { "ordine incompleto: nessun ordine efficace presunto, mancanti elencate: ${mixed.statusText}" }

    val empty = buildPersonalizationState(null, null, emptyList(), emptyList(), emptyList())
    check(!empty.complete && empty.themePreference == null && empty.densityMode == null && empty.effectiveHomeOrder == null &&
        empty.undeclaredHapticCategories.size == 4 && empty.missingHomeIds == HOME_SECTION_IDS &&
        empty.statusText.contains("tema NON dichiarato") && empty.statusText.contains("mai presunta standard")) { "vuoto onesto: tema/densita'/haptics mai presunti: ${empty.statusText}" }
    val noDensity = buildPersonalizationState(ThemePreference.CHIARO, null, allHaptics, samples, HOME_SECTION_IDS)
    check(noDensity.rejectedDensitySamples == 2 && noDensity.densityResults.all { it.scaledDp == null }) { "senza densita' dichiarata i campioni sono rifiutati, mai scalati a standard presunto" }
    check(buildPersonalizationState(ThemePreference.CHIARO, DensityMode.STANDARD, allHaptics, samples, HOME_SECTION_IDS).effectiveHomeOrder == HOME_SECTION_IDS) { "ordine SPEC-HOME dichiarato per intero = permutazione completa" }

    // Persistenza roundtrip/tollerante
    check(parseHomeOrder(serializeHomeOrder(reordered)) == reordered) { "roundtrip ordine Home esatto" }
    check(parseHaptics(serializeHaptics(allHaptics)) == allHaptics) { "roundtrip haptics esatto" }
    check(parseHomeOrder(null).isEmpty() && parseHaptics("").isEmpty()) { "parse vuoto onesto" }
    check(parseHomeOrder("hero,sconosciuta,hero,trend") == listOf("hero", "trend")) { "parse ordine tollerante: sconosciuti/duplicati saltati" }
    check(parseHaptics("CONFERMA|ON\nROTTA|ON\nCONFERMA|OFF\nERRORE|FORSE") == listOf(HapticPreference(HapticCategory.CONFERMA, true))) { "parse haptics tollerante: corrotte/sconosciute/duplicate saltate" }
    check(parseThemePreference("SISTEMA") == ThemePreference.SISTEMA && parseThemePreference("LUNARE") == null &&
        parseDensityMode("DENSA") == DensityMode.DENSA && parseDensityMode("MEDIA") == null) { "parse tema/densita' tollerante" }

    println("PersonalizationCheck OK: tema chiaro/scuro/sistema solo dichiarato con applicazione e seguire-sistema dichiarati non collegati, densita' 100/90/80% con campioni scalati dai soli dichiarati e non validi rifiutati, haptics per categoria con non dichiarate mai presunte e duplicate rifiutate e vibrazione reale dichiarata non collegata, riordino Home efficace solo come permutazione esatta delle 6 sezioni SPEC-HOME con sconosciuti/duplicati rifiutati e mancanti elencate, persistenza roundtrip/tollerante")

    // Passo 158: stato schermata, operazioni dichiarate e store
    val uiFull = buildPersonalizationUiState(ThemePreference.SCURO, DensityMode.COMPATTA, allHaptics, samples, reordered)
    check(uiFull.personalization.complete && uiFull.statusText == uiFull.personalization.statusText &&
        !uiFull.themeApplicationConnected && !uiFull.systemFollowConnected && !uiFull.hapticsDeviceConnected) { "stato schermata derivato dai soli dati dichiarati: ${uiFull.statusText}" }
    val uiEmpty = buildPersonalizationUiState(null, null, emptyList(), emptyList(), emptyList())
    check(uiEmpty.themePreference == null && uiEmpty.densityMode == null && uiEmpty.personalization.effectiveHomeOrder == null) { "stato schermata vuoto onesto: mai presunti tema/densita'/ordine" }

    val addOk = addDensitySample(samples, DensitySample("Margine", 12.0))
    check(addOk.reason == null && addOk.samples.size == 3) { "campione aggiunto" }
    check(addDensitySample(samples, DensitySample("padding CARD", 8.0)).reason != null) { "campione duplicato senza distinzione maiuscole rifiutato" }
    check(addDensitySample(samples, DensitySample("Zero", 0.0)).reason != null && addDensitySample(samples, DensitySample(" ", 8.0)).reason != null) { "campione non positivo o senza nome rifiutato" }
    check(removeDensitySample(samples, "Assente").reason != null && removeDensitySample(samples, "Gap riga").samples.size == 1) { "rimozione campione: assente rifiutato, presente rimosso" }

    val toggled = setHapticPreference(allHaptics, HapticPreference(HapticCategory.CONFERMA, true))
    check(toggled.reason == null && toggled.haptics.size == 4 && toggled.haptics.first { it.category == HapticCategory.CONFERMA }.enabled) { "haptics impostato sostituisce in loco senza duplicati" }
    val appended = setHapticPreference(listOf(HapticPreference(HapticCategory.ERRORE, false)), HapticPreference(HapticCategory.NAVIGAZIONE, true))
    check(appended.haptics.size == 2) { "haptics impostato aggiunge categoria assente" }
    check(removeHapticPreference(allHaptics, HapticCategory.ERRORE).haptics.size == 3 &&
        removeHapticPreference(appended.haptics, HapticCategory.CONFERMA).reason != null) { "rimozione haptics: presente rimossa, assente rifiutata" }

    val moved = moveHomeSection(HOME_SECTION_IDS, "diario", true)
    check(moved.reason == null && moved.order == listOf("stato", "hero", "bilancio", "diario", "passi-corpo", "trend")) { "sezione spostata su nell'ordine dichiarato: ${moved.order}" }
    check(moveHomeSection(HOME_SECTION_IDS, "stato", true).reason != null && moveHomeSection(HOME_SECTION_IDS, "trend", false).reason != null &&
        moveHomeSection(HOME_SECTION_IDS, "assente", true).reason != null) { "spostamenti al bordo o di sezione assente rifiutati" }

    check(parseDensitySamples(serializeDensitySamples(samples)) == samples) { "roundtrip campioni densita' esatto" }
    check(parseDensitySamples("Rotto|x\nZero|0\nNegativo|-5").isEmpty()) { "parse campioni tollerante: corrotti/non positivi saltati" }
    check(parseDensitySamples("Gap riga|10.0\nGAP RIGA|99") == listOf(DensitySample("Gap riga", 10.0))) { "parse campioni tollerante: duplicato saltato, vale il primo" }

    val mem = object : PersonalizationStore {
        var theme: String? = null; var density: String? = null; var haptics: String? = null; var samplesRaw: String? = null; var order: String? = null
        override fun readThemeRaw() = theme; override fun writeThemeRaw(raw: String) { theme = raw }
        override fun readDensityRaw() = density; override fun writeDensityRaw(raw: String) { density = raw }
        override fun readHapticsRaw() = haptics; override fun writeHapticsRaw(raw: String) { haptics = raw }
        override fun readSamplesRaw() = samplesRaw; override fun writeSamplesRaw(raw: String) { samplesRaw = raw }
        override fun readOrderRaw() = order; override fun writeOrderRaw(raw: String) { order = raw }
    }
    val saved = persistPersonalizationData(mem, ThemePreference.SISTEMA, DensityMode.DENSA, allHaptics, samples, reordered)
    check(saved.savedMessage != null && parseThemePreference(mem.theme) == ThemePreference.SISTEMA && parseDensityMode(mem.density) == DensityMode.DENSA &&
        parseHaptics(mem.haptics) == allHaptics && parseDensitySamples(mem.samplesRaw) == samples && parseHomeOrder(mem.order) == reordered) { "salvataggio via store con rilettura esatta di tema, densita', haptics, campioni e ordine" }

    println("PersonalizationCheck OK (schermata): stato schermata con personalizzazione derivata dai soli dati dichiarati e applicazioni reali dichiarate non collegate, campioni con duplicato/non positivo/senza nome rifiutati senza modifiche, haptics impostati senza duplicati con rimozione assente rifiutata, spostamenti di sezione con bordo/assente rifiutati, salvataggio via store con rilettura esatta")
}
