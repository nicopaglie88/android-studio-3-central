import it.evoluzione.evo4.ui.carico.AnimationKind
import it.evoluzione.evo4.ui.carico.AnimationSpec
import it.evoluzione.evo4.ui.carico.MAX_BRIEF_ANIMATION_MS
import it.evoluzione.evo4.ui.carico.SkeletonPlaceholder
import it.evoluzione.evo4.ui.carico.buildPerceivedLoadState
import it.evoluzione.evo4.ui.carico.parseAnimations
import it.evoluzione.evo4.ui.carico.parsePlaceholders
import it.evoluzione.evo4.ui.carico.serializeAnimations
import it.evoluzione.evo4.ui.carico.serializePlaceholders
import it.evoluzione.evo4.ui.carico.PerceivedLoadStore
import it.evoluzione.evo4.ui.carico.addAnimationSpec
import it.evoluzione.evo4.ui.carico.addSkeletonPlaceholder
import it.evoluzione.evo4.ui.carico.buildPerceivedLoadUiState
import it.evoluzione.evo4.ui.carico.parseLoadingDeclared
import it.evoluzione.evo4.ui.carico.parseScreenId
import it.evoluzione.evo4.ui.carico.persistPerceivedLoadData
import it.evoluzione.evo4.ui.carico.removeAnimationSpec
import it.evoluzione.evo4.ui.carico.removeSkeletonPlaceholder

fun main() {
    check(MAX_BRIEF_ANIMATION_MS == 300) { "limite animazioni brevi dichiarato" }
    val placeholders = listOf(
        SkeletonPlaceholder("hero", 328.0, 96.0, 328.0, 96.0),
        SkeletonPlaceholder("bilancio", 328.0, 120.0, 328.0, 120.0),
    )
    val animations = listOf(
        AnimationSpec("Apparizione card", AnimationKind.FADE, 200),
        AnimationSpec("Apertura foglio", AnimationKind.SLIDE, 300),
    )
    val full = buildPerceivedLoadState("home", true, placeholders, animations)
    check(full.complete && full.skeletonResults.all { it.stable } && full.animationResults.all { it.brief } && !full.renderingConnected) { "scenario completo: ${full.statusText}" }

    val mixed = buildPerceivedLoadState("home", true,
        placeholders + SkeletonPlaceholder("trend", 300.0, 80.0, 328.0, 80.0) + SkeletonPlaceholder("zero", 0.0, 10.0, 0.0, 10.0) + SkeletonPlaceholder("hero", 1.0, 1.0, 1.0, 1.0),
        animations + AnimationSpec("Lenta", AnimationKind.SCALE, 450) + AnimationSpec("apparizione CARD", AnimationKind.FADE, 100))
    check(!mixed.complete && mixed.unstablePlaceholders == 2 && mixed.duplicateSections == 1 && mixed.nonBriefAnimations == 1 && mixed.duplicateAnimations == 1) { "misto: instabili/duplicati/non brevi conteggiati: ${mixed.statusText}" }
    check(mixed.skeletonResults.first { it.placeholder.sectionId == "trend" }.statusText.contains("mai arrotondato")) { "dimensioni diverse mai corrette" }

    val undeclared = buildPerceivedLoadState(null, false, placeholders, animations)
    check(!undeclared.complete && undeclared.skeletonResults.none { it.stable } && undeclared.statusText.contains("caricamento non impostato")) { "vuoto onesto: ${undeclared.statusText}" }
    val empty = buildPerceivedLoadState("home", true, emptyList(), emptyList())
    check(!empty.complete && empty.skeletonResults.isEmpty()) { "nessun segnaposto/animazione dichiarati: mai inventati" }

    check(parsePlaceholders(serializePlaceholders(placeholders)) == placeholders) { "roundtrip segnaposto esatto" }
    check(parseAnimations(serializeAnimations(animations)) == animations) { "roundtrip animazioni esatto" }
    check(parsePlaceholders("Rotto|x\nZero|0|10|0|10\nhero|10|10|10|10\nhero|20|20|20|20") == listOf(SkeletonPlaceholder("hero", 10.0, 10.0, 10.0, 10.0))) { "parse segnaposto tollerante" }
    check(parseAnimations("Lenta|FADE|450") == listOf(AnimationSpec("Lenta", AnimationKind.FADE, 450))) { "parse animazione lunga conservata dichiarata, non accorciata" }
    check(parseAnimations("Rotta|VOLO|100\nZero|FADE|0\nOk|NONE|1") == listOf(AnimationSpec("Ok", AnimationKind.NONE, 1))) { "parse animazioni tollerante" }
    check(parsePlaceholders(null).isEmpty() && parseAnimations("").isEmpty()) { "parse vuoto onesto" }

    // --- Passo 162: stato schermata, operazioni dichiarate, store ---
    val uiFull = buildPerceivedLoadUiState("home", true, placeholders, animations)
    check(uiFull.perceived.complete && !uiFull.renderingConnected && uiFull.savedMessage == null) { "stato schermata completo: ${uiFull.statusText}" }
    val uiEmpty = buildPerceivedLoadUiState(null, false, emptyList(), emptyList())
    check(!uiEmpty.perceived.complete && uiEmpty.screenId == null && uiEmpty.statusText.contains("caricamento non impostato")) { "stato schermata vuoto onesto: ${uiEmpty.statusText}" }
    val addedP = addSkeletonPlaceholder(placeholders, SkeletonPlaceholder("trend", 328.0, 80.0, 328.0, 80.0))
    check(addedP.reason == null && addedP.placeholders.size == 3) { "aggiunta segnaposto valida" }
    check(addSkeletonPlaceholder(placeholders, SkeletonPlaceholder("hero", 1.0, 1.0, 1.0, 1.0)).reason != null) { "duplicato segnaposto rifiutato senza modifiche" }
    check(addSkeletonPlaceholder(placeholders, SkeletonPlaceholder("zero", 0.0, 1.0, 1.0, 1.0)).placeholders == placeholders) { "segnaposto non positivo rifiutato senza modifiche" }
    check(addSkeletonPlaceholder(placeholders, SkeletonPlaceholder(" ", 1.0, 1.0, 1.0, 1.0)).reason != null) { "segnaposto senza nome rifiutato" }
    check(removeSkeletonPlaceholder(placeholders, "assente").reason != null) { "rimozione segnaposto assente rifiutata" }
    check(removeSkeletonPlaceholder(placeholders, "hero").placeholders.size == 1) { "rimozione segnaposto presente" }
    val addedA = addAnimationSpec(animations, AnimationSpec("Lenta dichiarata", AnimationKind.SCALE, 450))
    check(addedA.reason == null && addedA.animations.size == 3 && !buildPerceivedLoadUiState("home", true, placeholders, addedA.animations).perceived.complete) { "animazione lunga aggiunta dichiarata esatta, mai accorciata, completezza negata" }
    check(addAnimationSpec(animations, AnimationSpec("apparizione card", AnimationKind.FADE, 100)).reason != null) { "duplicato animazione (maiuscole) rifiutato" }
    check(addAnimationSpec(animations, AnimationSpec("Zero", AnimationKind.FADE, 0)).reason != null) { "animazione non positiva rifiutata" }
    check(removeAnimationSpec(animations, "assente").reason != null) { "rimozione animazione assente rifiutata" }
    check(parseScreenId("  home ") == "home" && parseScreenId(" ") == null && parseScreenId(null) == null) { "parse schermata tollerante" }
    check(parseLoadingDeclared("true") && !parseLoadingDeclared("false") && !parseLoadingDeclared(null) && !parseLoadingDeclared("si")) { "parse caricamento: solo true esatto" }
    val mem = object : PerceivedLoadStore {
        var screen: String? = null; var loading: String? = null; var ph: String? = null; var an: String? = null
        override fun readScreenRaw(): String? = screen
        override fun writeScreenRaw(raw: String) { screen = raw }
        override fun readLoadingRaw(): String? = loading
        override fun writeLoadingRaw(raw: String) { loading = raw }
        override fun readPlaceholdersRaw(): String? = ph
        override fun writePlaceholdersRaw(raw: String) { ph = raw }
        override fun readAnimationsRaw(): String? = an
        override fun writeAnimationsRaw(raw: String) { an = raw }
    }
    val saved = persistPerceivedLoadData(mem, "home", true, placeholders, animations)
    check(saved.savedMessage != null && parseScreenId(mem.readScreenRaw()) == "home" && parseLoadingDeclared(mem.readLoadingRaw()) &&
        parsePlaceholders(mem.readPlaceholdersRaw()) == placeholders && parseAnimations(mem.readAnimationsRaw()) == animations) { "salvataggio via store con rilettura esatta" }

    println("PerceivedLoadCheck OK: skeleton solo con caricamento dichiarato e segnaposto uguali alle dimensioni finali dichiarate con instabili mai corretti, animazioni brevi solo entro 300 ms dichiarati con lunghe mai accorciate, duplicati rifiutati conteggiati, rendering reale dichiarato non collegato, persistenza roundtrip/tollerante")
    println("PerceivedLoadCheck OK (schermata): stato schermata con carico derivato dai soli dati dichiarati e rendering reale dichiarato non collegato, aggiunte con duplicato/non positivo/senza nome rifiutate senza modifiche, animazione lunga conservata dichiarata mai accorciata, rimozioni con assente rifiutato, salvataggio via store con rilettura esatta")
}