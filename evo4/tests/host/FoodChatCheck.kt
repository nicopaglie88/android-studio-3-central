import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*

/**
 * Verifica host CHAT ALIMENTI (passo 354, obiettivo serale punto 3):
 * catalogo integrato per-100g dagli storici reali (fixture pranzo
 * 2026-12-14: riso precotto 125 g/166 kcal, albume 200 g/88 kcal),
 * parsing testo libero (quantita' testa/coda/kg/proposta), proposta
 * trovata scalata, non trovato dichiarato con inserimento a mano,
 * pasto source chat con totali, nuovi alimenti salvati e riusati,
 * persistenza tollerante. Nessuna rete.
 */
fun main() {
    val risoHist = FoodItemRecord("Riso precotto", 125.0, "g", 166.0, 3.1, 37.8, 0.2, null, null)
    val albumeHist = FoodItemRecord("Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0, null, null)
    val noQty = FoodItemRecord("Insalata", null, null, 20.0, null, null, null, null, null)
    val meal = FoodMealRecord("m1", "2026-12-14", "lunch", "chat", null, "m1", listOf(risoHist, albumeHist, noQty))
    val catalog = buildIntegratedCatalog(listOf(meal), emptyList())
    check(catalog.size == 2) { "catalogo: voci senza quantita' escluse onestamente: $catalog" }
    val riso100 = catalog.first { it.foodName == "Riso precotto" }
    check(Math.abs(riso100.caloriesKcal!! - 132.8) < 0.01) { "per100 riso: ${riso100.caloriesKcal}" }

    // Parsing: quantita' in testa e in coda, piu' segmenti
    val parse = parseFoodChat("200 g riso precotto, albume esselunga 300 g", catalog)
    check(parse.lines.size == 2 && parse.lines.all { it.found }) { "parse trovati: $parse" }
    check(Math.abs(parse.lines[0].quantityG - 200.0) < 0.001 && Math.abs(parse.lines[0].caloriesKcal!! - 265.6) < 0.1) { "scalatura riso: ${parse.lines[0]}" }
    check(Math.abs(parse.lines[1].quantityG - 300.0) < 0.001) { "quantita' in coda: ${parse.lines[1]}" }

    // kg convertiti, quantita' assente = proposta dichiarata
    val parse2 = parseFoodChat("0,1 kg riso precotto e riso precotto", catalog)
    check(parse2.lines.size == 2 && Math.abs(parse2.lines[0].quantityG - 100.0) < 0.001) { "kg: ${parse2.lines}" }
    check(parse2.lines[1].quantityWasProposed && parse2.lines[1].quantityG == 100.0) { "proposta dichiarata: ${parse2.lines[1]}" }

    // Non trovato: dichiarato, nessun valore inventato, fuori dal pasto finche' senza valori
    val parse3 = parseFoodChat("150 g quinoa andina", catalog)
    check(parse3.lines.size == 1 && !parse3.lines[0].found && parse3.lines[0].caloriesKcal == null) { "non trovato onesto: $parse3" }
    check(parse3.statusText.contains("Open Food Facts")) { "riserva rete dichiarata (correzione 361): ${parse3.statusText}" }
    val emptyMeal = buildChatMeal("c1", "2026-12-23", "lunch", parse3.lines)
    check(emptyMeal.meal == null && emptyMeal.excludedLines.size == 1) { "pasto senza valori non salvato: $emptyMeal" }

    // Inserimento a mano: valori per 100 g validati, poi il pasto si chiude e il cibo e' nuovo da salvare
    check(manualPer100Food("Quinoa andina", null, null, null, null) == null) { "kcal obbligatoria" }
    check(manualPer100Food("Quinoa andina", -5.0, null, null, null) == null) { "kcal negativa rifiutata" }
    val manual = manualPer100Food("Quinoa andina", 368.0, 14.0, 64.0, 6.0)!!
    val lineManual = withManualValues(parse3.lines[0], manual)
    check(lineManual.ready && Math.abs(lineManual.caloriesKcal!! - 552.0) < 0.1) { "riga a mano scalata: $lineManual" }
    val built = buildChatMeal("c2", "2026-12-23", "lunch", listOf(parse.lines[0], lineManual.copy(saveToDb = true))) // lotto 748: creazione in DB solo con spunta
    check(built.meal != null && built.meal!!.source == "chat" && built.meal!!.items.size == 2) { "pasto chat: $built" }
    check(Math.abs(built.meal!!.totalCaloriesKcal - (265.6 + 552.0)) < 0.2) { "totale pasto: ${built.meal!!.totalCaloriesKcal}" }
    check(built.newFoods.size == 1 && built.newFoods[0].foodName == "Quinoa andina") { "nuovo alimento da salvare: ${built.newFoods}" }
    check(buildChatMeal("c3", "2026-12-23", "brunch", parse.lines).meal == null) { "tipo pasto invalido rifiutato" }

    // Quantita' modificabile; quantita' invalida = invariata
    check(withQuantity(parse.lines[0], 50.0).quantityG == 50.0) { "quantita' modificata" }
    check(withQuantity(parse.lines[0], 0.0) == parse.lines[0]) { "quantita' 0 rifiutata" }

    // Persistenza database locale chat: round-trip e riuso nel catalogo
    val merged = mergeChatFoods(emptyList(), built.newFoods)
    val raw = serializeChatFoods(merged)
    val back = parseChatFoods(raw)
    check(back.size == 1 && Math.abs(back[0].caloriesKcal!! - 368.0) < 0.01) { "round-trip db chat: $raw -> $back" }
    check(parseChatFoods("C|Rotto|abc").isEmpty() && parseChatFoods(null).isEmpty()) { "persistenza tollerante" }
    val catalog2 = buildIntegratedCatalog(listOf(meal), back)
    val parse4 = parseFoodChat("100 g quinoa andina", catalog2)
    check(parse4.lines[0].found && Math.abs(parse4.lines[0].caloriesKcal!! - 368.0) < 0.1) { "nuovo alimento riusato dalla chat successiva: $parse4" }

    // Testo vuoto onesto
    check(parseFoodChat("  ", catalog).lines.isEmpty()) { "testo vuoto" }

    println("FoodChatCheck OK: catalogo per-100g da storici (riso 132,8 kcal/100g), parsing testa/coda/kg/proposta, scalatura, non trovato dichiarato no-rete, a mano validato, pasto chat 817,6 kcal con 1 nuovo alimento salvato e riusato, persistenza tollerante")
}
