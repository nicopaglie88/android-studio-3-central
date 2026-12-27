import it.evoluzione.evo4.ui.foodchat.*
import it.evoluzione.evo4.ui.ocrlabel.parseLabelLines

/** Lotto 585 (Nicola 2026-12-25 15:39): foto etichetta nella chat —
 *  (a) tabella riconosciuta -> SOLO proposta pulita per 100 g, mai
 *  testo grezzo; (b) «200 grammi di questo» si lega senza nome: voce
 *  nel pasto, prodotto NON nel database; (c) quantita'+nome: prodotto
 *  nel database; (d) due foto (confezione+tabella) = un prodotto;
 *  (e) foto senza tabella -> testo libero, stato senza testo grezzo. */
fun main() {
    val table = listOf(
        "Valori nutrizionali",
        "Energia 450 kcal",
        "Proteine 12 g",
        "Carboidrati 60 g",
        "di cui zuccheri 5 g",
        "Grassi 18 g",
        "Fibre 4 g",
        "Sale 0,5 g",
    )
    // (a) classificazione tabella e proposta pulita
    val cls = classifyPhotoBlocks(table)
    check(cls.kind == PhotoPhotoKind.LABEL) { "tabella -> LABEL: ${cls.kind}" }
    val prop = cls.label!!
    check(prop.nutrients.kcalPer100 == 450.0 && prop.nutrients.proteinG == 12.0 &&
        prop.nutrients.carbsG == 60.0 && prop.nutrients.fatG == 18.0) { "valori per 100 g: ${prop.nutrients}" }
    check(!prop.hasRealName && prop.displayName == LABEL_PLACEHOLDER_NAME) {
        "intestazione tabella non e' un nome: ${prop.name}" }
    val text = prop.proposalText()
    check(text.contains("450") && text.contains("per 100 g")) { "proposta pulita: $text" }
    check(!text.contains("Valori nutrizionali")) { "mai testo grezzo in proposta: $text" }

    // riga pronta coi valori, quantita' proposta dichiarata
    var line = labelChatLine(prop)
    check(line.ready && line.labelPer100 != null && line.quantityWasProposed) { "riga etichetta pronta: $line" }
    check(line.caloriesKcal == 450.0) { "kcal su 100 g proposti: ${line.caloriesKcal}" }

    // (b) legame solo quantita': «200 grammi di questo»
    val bind = parseQuantityBinding("200 grammi di questo")
    check(bind != null && bind.grams == 200.0 && bind.name == null) { "legame quantita': $bind" }
    line = bindLabelLine(line, bind.grams, bind.name)
    check(line.quantityG == 200.0 && !line.quantityWasProposed && !line.labelHasRealName) {
        "riga legata senza nome: $line" }
    check(line.caloriesKcal == 900.0) { "kcal scalate su 200 g: ${line.caloriesKcal}" }
    val mealAnon = buildChatMeal("m1", "2026-12-25", "lunch", listOf(line))
    check(mealAnon.meal != null && mealAnon.meal!!.items.single().foodName == LABEL_PLACEHOLDER_NAME) {
        "voce nel diario senza nome: ${mealAnon.meal}" }
    check(mealAnon.newFoods.isEmpty()) { "senza nome: NON salvato nel database: ${mealAnon.newFoods}" }

    // (c) legame quantita' + nome: prodotto nel database
    val bind2 = parseQuantityBinding("200 grammi di farina avena")
    check(bind2 != null && bind2.grams == 200.0 && bind2.name == "farina avena") { "legame nome: $bind2" }
    val named = bindLabelLine(labelChatLine(prop), bind2.grams, bind2.name)
    check(named.labelHasRealName && named.requestedName == "farina avena") { "riga con nome: $named" }
    val mealNamed = buildChatMeal("m2", "2026-12-25", "lunch", listOf(named.copy(saveToDb = true))) // lotto 748: creazione in DB solo con spunta
    check(mealNamed.newFoods.singleOrNull()?.foodName == "farina avena") {
        "con nome: salvato nel database: ${mealNamed.newFoods}" }

    // solo nome senza quantita' = legame valido
    val bind3 = parseQuantityBinding("farina avena")
    check(bind3 != null && bind3.grams == null && bind3.name == "farina avena") { "legame solo nome: $bind3" }
    // testo strutturato non e' un legame
    check(parseQuantityBinding("oggi ho corso tanto e sono stanco morto") == null) { "non-legame rifiutato" }

    // (d) due foto = un prodotto: confezione + tabella in entrambi gli ordini
    val pack = listOf("Farina di avena", "Gusto neutro", "500 g")
    val merged1 = mergeTwoPhotos(pack, table)
    val merged2 = mergeTwoPhotos(table, pack)
    check(merged1 != null && merged1.name == "Farina di avena" && merged1.nutrients.kcalPer100 == 450.0) {
        "fusione confezione->tabella: $merged1" }
    check(merged2 != null && merged2.name == "Farina di avena") { "fusione tabella->confezione: $merged2" }
    check(classifyPhotoBlocks(pack).kind == PhotoPhotoKind.PACKAGING) { "confezione classificata" }
    check(mergeTwoPhotos(pack, pack) == null) { "senza tabella: nessuna fusione" }

    // (e) screen con pasto+quantita' resta testo libero; stato OCR senza grezzo
    val screen = classifyPhotoBlocks(listOf("postworkout 50g farina avena"))
    check(screen.kind == PhotoPhotoKind.FREE_TEXT) { "screen -> testo libero: ${screen.kind}" }
    check(!ocrChatStatusText(listOf("parole senza senso xyz")).contains("xyz")) {
        "stato OCR: testo grezzo mai in chat" }
    check(ocrChatStatusText(listOf("abc")) == "Foto letta e analizzata.") { "stato OCR breve" }

    // il parser etichette resta la fonte unica dei valori
    check(parseLabelLines(table).candidate?.nutrients?.saltG == 0.5) { "sale dal parser condiviso" }
    println("ChatLabel585Check OK")
}
