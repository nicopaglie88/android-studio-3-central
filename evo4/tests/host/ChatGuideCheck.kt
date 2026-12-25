import it.evoluzione.evo4.ui.guidachat.ChatGuideA11ySpec
import it.evoluzione.evo4.ui.guidachat.ChatGuideStepsSpec
import it.evoluzione.evo4.ui.guidachat.DeclaredChatProposal
import it.evoluzione.evo4.ui.guidachat.buildChatGuideState
import it.evoluzione.evo4.ui.guidachat.parseChatProposal
import it.evoluzione.evo4.ui.guidachat.parseDeclaredA11y
import it.evoluzione.evo4.ui.guidachat.serializeChatProposal
import it.evoluzione.evo4.ui.guidachat.serializeDeclaredA11y
import it.evoluzione.evo4.ui.guidachat.ChatGuideStore
import it.evoluzione.evo4.ui.guidachat.addDeclaredA11y
import it.evoluzione.evo4.ui.guidachat.buildChatGuideUiState
import it.evoluzione.evo4.ui.guidachat.parseDeclaredGuideNumber
import it.evoluzione.evo4.ui.guidachat.persistChatGuideData
import it.evoluzione.evo4.ui.guidachat.removeDeclaredA11y
import it.evoluzione.evo4.ui.guidachat.setDeclaredChatProposal

fun main() {
    check(ChatGuideStepsSpec.size == 5 && ChatGuideStepsSpec.map { it.id }.distinct().size == 5) { "struttura: 5 passi guida a id univoci" }
    check(ChatGuideA11ySpec.size == 3 && ChatGuideA11ySpec.map { it.id }.distinct().size == 3) { "struttura: 3 requisiti accessibilita' a id univoci" }
    val allA11y = listOf("etichette_campi", "target_48dp", "conferma_esplicita")

    val fullProposal = DeclaredChatProposal(
        mealType = "lunch", foodName = "Pasta al pomodoro", quantity = 200.0, quantityUnit = "g",
        caloriesKcal = 650.0, proteinG = 22.0, carbohydrateG = 90.0, fatG = 18.0, reviewConfirmed = true,
    )
    val full = buildChatGuideState(fullProposal, allA11y)
    check(full.complete && !full.diaryInsertionConnected) { "scenario completo: ${full.statusText}" }
    check(full.draft != null && full.draft!!.mealType == "lunch" && full.draft!!.mealLabel == "Pranzo" &&
        full.draft!!.foodName == "Pasta al pomodoro" && full.draft!!.quantity == 200.0 &&
        full.draft!!.caloriesKcal == 650.0 && full.draft!!.proteinG == 22.0) { "bozza esatta dai soli dati dichiarati" }
    check(full.steps.all { it.complete } && full.missingA11y.isEmpty() && full.draftBlockedReason == null) { "tutti i passi e i requisiti dichiarati" }

    val noReview = buildChatGuideState(fullProposal.copy(reviewConfirmed = false), allA11y)
    check(!noReview.complete && noReview.draft == null &&
        noReview.draftBlockedReason!!.contains("conferma esplicita")) { "senza conferma dichiarata nessuna bozza: mai presunta dall'arrivo in chat: ${noReview.statusText}" }

    val mixed = buildChatGuideState(
        DeclaredChatProposal(mealType = "brunch", foodName = "  ", quantity = -5.0, caloriesKcal = -10.0, proteinG = 10.0),
        listOf("etichette_campi", "etichette_campi", "boh"),
    )
    check(!mixed.complete && mixed.draft == null && mixed.unknownMealTypeRejected && mixed.invalidQuantityRejected &&
        mixed.invalidValuesRejected == 1) { "misto: pasto sconosciuto/quantita' non positiva/kcal negative rifiutati conteggiati: ${mixed.statusText}" }
    check(mixed.duplicateA11y == 1 && mixed.unknownA11y == 1 && mixed.missingA11y.size == 2) { "misto: duplicato e sconosciuto accessibilita' rifiutati, mancanti mai presunti" }
    check(mixed.steps.first { it.spec.id == "alimento" }.complete == false) { "misto: nome vuoto = alimento non dichiarato, mai inventato" }

    val empty = buildChatGuideState(DeclaredChatProposal(), emptyList())
    check(!empty.complete && empty.draft == null && empty.steps.none { it.complete } && empty.missingA11y.size == 3) { "vuoto onesto: ${empty.statusText}" }
    check(empty.statusText.contains("guida non ancora completa")) { "vuoto: guida incompleta detta in chiaro" }

    val partial = buildChatGuideState(DeclaredChatProposal(mealType = "snack", foodName = "Yogurt"), emptyList())
    check(partial.draft == null && partial.steps.count { it.complete } == 2 &&
        partial.steps.first { it.spec.id == "valori" }.statusText.contains("kcal non indicate")) { "parziale onesto: 2/5 passi, valori mancanti detti in chiaro" }

    val noMacro = buildChatGuideState(fullProposal.copy(proteinG = null, carbohydrateG = null, fatG = null), allA11y)
    check(noMacro.complete && noMacro.draft != null && noMacro.draft!!.proteinG == null) { "macro assenti restano N/D onesti e non bloccano: le sole kcal dichiarate completano il passo valori" }

    check(parseChatProposal(serializeChatProposal(fullProposal)) == fullProposal) { "roundtrip proposta esatto" }
    check(parseChatProposal("brunch|X|-5|g|-10||||1") == DeclaredChatProposal(foodName = "X", quantityUnit = "g", reviewConfirmed = true)) {
        "parse tollerante: pasto sconosciuto/quantita' non positiva/kcal negative lasciati non dichiarati mai corretti, unita' e conferma dichiarate lette esatte" }
    check(parseChatProposal(null) == DeclaredChatProposal() && parseChatProposal("").reviewConfirmed == false) { "parse vuoto onesto" }
    check(parseDeclaredA11y(serializeDeclaredA11y(allA11y)) == allA11y) { "roundtrip requisiti accessibilita' esatto" }
    check(parseDeclaredA11y(null).isEmpty() && parseDeclaredA11y("  \n\n").isEmpty()) { "parse requisiti vuoto onesto" }

    println("ChatGuideCheck OK: struttura 5 passi guida e 3 requisiti accessibilita', bozza solo con tutti i passi dichiarati validi e conferma esplicita dichiarata (mai presunta dalla chat), pasto sconosciuto/quantita' non positiva/valori negativi rifiutati conteggiati mai corretti, valori assenti mai inventati con macro N/D onesti, requisiti sconosciuti/duplicati rifiutati e mancanti mai presunti, inserimento reale dichiarato non collegato, vuoto e parziale onesti, roundtrip e parse tollerante")

    // --- Passo 177: stato schermata, operazioni dichiarate, store ---
    val uiFull = buildChatGuideUiState(fullProposal, allA11y)
    check(uiFull.guide.complete && uiFull.guide.draft != null && !uiFull.diaryInsertionConnected) { "stato schermata completo dai soli dati dichiarati: ${uiFull.statusText}" }
    val uiEmpty = buildChatGuideUiState(DeclaredChatProposal(), emptyList())
    check(uiEmpty.guide.draft == null && uiEmpty.guide.missingA11y.size == 3 && !uiEmpty.diaryInsertionConnected) { "stato schermata vuoto onesto: bozza mai inventata, requisiti mai presunti" }

    val setOk = setDeclaredChatProposal(DeclaredChatProposal(), fullProposal)
    check(setOk.reason == null && setOk.proposal == fullProposal) { "proposta dichiarata accettata" }
    val setSep = setDeclaredChatProposal(setOk.proposal, fullProposal.copy(foodName = "a|b"))
    check(setSep.reason != null && setSep.proposal == fullProposal) { "campo con separatore rifiutato senza modifiche, mai riscritto" }
    val setUnknownMeal = setDeclaredChatProposal(DeclaredChatProposal(), fullProposal.copy(mealType = "brunch"))
    check(setUnknownMeal.reason == null && buildChatGuideUiState(setUnknownMeal.proposal, allA11y).guide.unknownMealTypeRejected) { "pasto sconosciuto resta dichiarato e viene rifiutato conteggiato dalla guida, mai mappato" }

    val addOk = addDeclaredA11y(emptyList(), "etichette_campi")
    check(addOk.reason == null && addOk.declared == listOf("etichette_campi")) { "requisito dichiarato accettato" }
    val addDup = addDeclaredA11y(addOk.declared, "etichette_campi")
    check(addDup.reason != null && addDup.declared == addOk.declared) { "requisito duplicato rifiutato senza modifiche" }
    val addUnknown = addDeclaredA11y(addOk.declared, "boh")
    check(addUnknown.reason != null && addUnknown.declared == addOk.declared) { "requisito sconosciuto rifiutato senza modifiche, mai mappato" }
    val remAbsent = removeDeclaredA11y(addOk.declared, "target_48dp")
    check(remAbsent.reason != null && remAbsent.declared == addOk.declared) { "rimozione assente rifiutata" }
    val remOk = removeDeclaredA11y(addOk.declared, "etichette_campi")
    check(remOk.reason == null && remOk.declared.isEmpty()) { "rimozione dichiarata accettata" }

    check(parseDeclaredGuideNumber("200") == 200.0 && parseDeclaredGuideNumber("1,5") == 1.5 && parseDeclaredGuideNumber("") == null && parseDeclaredGuideNumber("abc") == null && parseDeclaredGuideNumber(null) == null) { "numeri dichiarati: vuoto = non dichiarato, non numerico = rifiutato, mai corretto" }

    val mem = object : ChatGuideStore {
        var p: String? = null; var a: String? = null
        override fun readProposalRaw(): String? = p
        override fun writeProposalRaw(raw: String) { p = raw }
        override fun readA11yRaw(): String? = a
        override fun writeA11yRaw(raw: String) { a = raw }
    }
    val persisted = persistChatGuideData(mem, fullProposal, allA11y, "salvato di prova")
    check(persisted.savedMessage == "salvato di prova" && parseChatProposal(mem.readProposalRaw()) == fullProposal &&
        parseDeclaredA11y(mem.readA11yRaw()) == allA11y) { "salvataggio via store con rilettura esatta" }

    println("ChatGuideCheck OK (passo 177): stato schermata con guida derivata dai soli dati dichiarati e inserimento reale dichiarato non collegato, proposta con separatore rifiutata senza modifiche, requisiti con sconosciuto/duplicato rifiutati senza modifiche, rimozione con assente rifiutata, salvataggio via store con rilettura esatta")
}
