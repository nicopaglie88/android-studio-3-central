// Lotti 796+797 (E64 nuovo modello Diario + E63 T6-11, metodo N):
// test di regressione scritto PRIMA della correzione.
// E64 (aggiornato E71, lotto 810): Gemini propone la voce COMPLETA
// (nome, quantita', valori per 100 g come stima dichiarata); dal
// 2026-12-28 la spunta obbligatoria di conferma NON esiste piu'
// (decisioni di Nicola 05:54/06:24/06:25): la riga e' pronta e la
// spunta DB pre-attiva la porta nel database personale marcata
// «stima Gemini confermata». E63: proposta con TUTTI i cibi
// senza valori = blocco esplicito al salvataggio (mai pasto vuoto
// da 0 kcal); accordo singolare/plurale in «cibi senza valori».
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.FoodChatLine
import it.evoluzione.evo4.ui.foodchat.GeminiTextStatus
import it.evoluzione.evo4.ui.foodchat.applyGeminiTextItems
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.parseChatFoods
import it.evoluzione.evo4.ui.foodchat.parseGeminiTextResponse
import it.evoluzione.evo4.ui.foodchat.serializeChatFoods

private fun geminiJson(inner: String): String =
    "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" +
        inner.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}]}}]}"

fun main() {
    // --- E64: il parser legge ANCHE i valori per 100 g (stima) ---
    val resp = parseGeminiTextResponse(geminiJson(
        "{\"voci\":[{\"nome\":\"skyr lidl\",\"grammi\":200,\"kcal100\":62,\"proteine100\":11.0,\"carboidrati100\":4.0,\"grassi100\":0.2}]}"))
    check(resp.status == GeminiTextStatus.FOUND) { "stato: ${resp.status}" }
    check(resp.items.size == 1) { "voci: ${resp.items.size}" }
    val item = resp.items[0]
    check(item.name == "skyr lidl" && item.grams == 200.0) { "voce: $item" }
    check(item.kcal100 == 62.0 && item.protein100 == 11.0 && item.carbs100 == 4.0 && item.fat100 == 0.2) {
        "valori per 100 g dalla risposta: $item" }

    // Valori invalidi (kcal assente/negativa): la voce resta senza valori.
    val bad = parseGeminiTextResponse(geminiJson(
        "{\"voci\":[{\"nome\":\"cosa strana\",\"grammi\":100,\"kcal100\":-5}]}"))
    check(bad.items[0].kcal100 == null) { "kcal negativa scartata: ${bad.items[0]}" }

    // --- E64 aggiornato al modello E71 (lotto 810, decisioni di
    // Nicola 2026-12-28 05:54/06:24/06:25 che SUPERANO la spunta
    // obbligatoria del 22:27): la riga Gemini e' pronta da sola,
    // entra nel pasto all'inserimento; la spunta DB e' PRE-ATTIVA.
    val applied = applyGeminiTextItems(resp.items, emptyList())
    check(applied.lines.size == 1) { "righe: ${applied.lines.size}" }
    val line = applied.lines[0]
    check(line.geminiPer100 != null) { "valori Gemini in scheda" }
    check(line.ready) { "riga pronta senza spunta di conferma (E71)" }
    check(line.statusText.contains("stima Gemini")) { "provenienza dichiarata: ${line.statusText}" }
    val confirmed = line
    check(confirmed.caloriesKcal == 124.0) { "kcal scalate 200 g: ${confirmed.caloriesKcal}" }
    val saved = buildChatMeal("id2", "2026-12-27", "breakfast", listOf(confirmed))
    check(saved.meal != null && saved.meal!!.items.size == 1) { "pasto con la voce Gemini" }
    check(saved.newFoods.size == 1) { "spunta DB pre-attiva: la voce entra nel database" }
    val noDb = buildChatMeal("id2b", "2026-12-27", "breakfast", listOf(line.copy(saveToDb = false)))
    check(noDb.meal != null && noDb.newFoods.isEmpty()) { "spunta DB tolta: nessun ingresso nel database" }

    // --- E64: spunta DB = voce nel database marcata «stima Gemini confermata» ---
    val toDb = buildChatMeal("id3", "2026-12-27", "breakfast", listOf(confirmed.copy(saveToDb = true)))
    check(toDb.newFoods.size == 1) { "nuovi alimenti: ${toDb.newFoods.size}" }
    check(toDb.newFoods[0].brand == "stima Gemini confermata") { "marcatura stima: ${toDb.newFoods[0].brand}" }
    val roundTrip = parseChatFoods(serializeChatFoods(toDb.newFoods))
    check(roundTrip.size == 1 && roundTrip[0].brand == "stima Gemini confermata") {
        "marcatura stima sopravvive alla persistenza locale: $roundTrip" }
    // Retrocompatibilita': le righe vecchie a 6 campi si rileggono.
    val legacy = parseChatFoods("C|riso|130|2.7|28|0.3")
    check(legacy.size == 1 && legacy[0].foodName == "riso") { "formato legacy: $legacy" }

    // --- E64: il database personale vince sempre sulla stima Gemini ---
    val catalog = listOf(FoodItemRecord("skyr lidl", 100.0, "g", 70.0, 12.0, 4.0, 0.5, null, null))
    val fromDb = applyGeminiTextItems(resp.items, catalog).lines[0]
    check(fromDb.found && fromDb.geminiPer100 == null) { "match database prioritario" }
    check(fromDb.caloriesKcal == 140.0) { "valori dal database: ${fromDb.caloriesKcal}" }

    println("ALL696E64DONE")
}
