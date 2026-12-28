// Lotto 810 (E71, direttiva di Nicola 2026-12-28 06:24 + decisioni
// 05:54 e 06:25): DIARIO SEMPLIFICATO — la proposta Gemini e' pronta
// SENZA spunta di conferma (il tap/inserimento e' l'azione di Nicola);
// la sola spunta residua e' quella del DATABASE, PRE-ATTIVA di
// default; i valori corretti a mano hanno provenienza manuale
// (T6-16), mai «stima Gemini». Test scritto PRIMA della correzione.
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.applyGeminiTextItems
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.parseGeminiTextResponse
import it.evoluzione.evo4.ui.foodchat.GeminiTextStatus
import it.evoluzione.evo4.ui.foodchat.manualPer100Food
import it.evoluzione.evo4.ui.foodchat.withManualValues

private fun geminiJson(inner: String): String =
    "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"" +
        inner.replace("\\", "\\\\").replace("\"", "\\\"") + "\"}]}}]}"

fun main() {
    val resp = parseGeminiTextResponse(geminiJson(
        "{\"voci\":[{\"nome\":\"skyr lidl\",\"grammi\":200,\"kcal100\":62,\"proteine100\":11.0,\"carboidrati100\":4.0,\"grassi100\":0.2}]}"))
    check(resp.status == GeminiTextStatus.FOUND) { "stato: ${resp.status}" }
    val applied = applyGeminiTextItems(resp.items, emptyList())
    check(applied.lines.size == 1) { "righe: ${applied.lines.size}" }
    val line = applied.lines[0]
    check(line.geminiPer100 != null) { "valori Gemini in scheda" }
    // NUOVO MODELLO: pronta senza nessuna spunta di conferma.
    check(line.ready) { "riga Gemini pronta senza spunta di conferma (E71)" }
    check(line.caloriesKcal == 124.0) { "kcal scalate 200 g: ${line.caloriesKcal}" }
    check(!line.statusText.contains("spunta")) { "status senza richiesta di spunta: ${line.statusText}" }
    check(line.statusText.contains("stima Gemini")) { "provenienza stima dichiarata: ${line.statusText}" }
    // Spunta DATABASE pre-attiva di default (decisione 06:25).
    check(line.saveToDb) { "spunta database PRE-ATTIVA di default" }
    val saved = buildChatMeal("e71a", "2026-12-28", "breakfast", listOf(line))
    check(saved.meal != null && saved.meal!!.items.size == 1) { "pasto dalla riga Gemini senza conferme extra" }
    check(saved.newFoods.size == 1 && saved.newFoods[0].brand == "stima Gemini confermata") {
        "con spunta DB pre-attiva la voce entra nel database marcata: ${saved.newFoods}" }
    // Spunta DB tolta da Nicola: pasto si', database no.
    val noDb = buildChatMeal("e71b", "2026-12-28", "breakfast", listOf(line.copy(saveToDb = false)))
    check(noDb.meal != null && noDb.newFoods.isEmpty()) { "spunta DB off: pasto senza voce in database" }
    // T6-16: valori corretti a mano -> provenienza manuale, mai stima.
    val manual = manualPer100Food("skyr lidl", 63.0, 11.0, 4.0, 0.2)
    val corrected = withManualValues(line, manual)
    check(corrected.per100?.caloriesKcal == 63.0) { "valori manuali applicati: ${corrected.per100}" }
    check(corrected.statusText.contains("inserito a mano")) { "provenienza manuale: ${corrected.statusText}" }
    check(!corrected.statusText.contains("stima Gemini")) { "mai stima dopo correzione: ${corrected.statusText}" }
    println("DiarioSemplificatoE71Check OK: proposta Gemini pronta senza spunta, DB pre-attivo, correzione manuale con provenienza manuale")
}
