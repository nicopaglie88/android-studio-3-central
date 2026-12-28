// Lotto 816 (E74, T6-21): il catalogo personale della chat (chatFoods)
// e' GESTIBILE dall'app: rimozione e correzione delle voci, con
// persistenza round-trip e provenienza onesta (valori corretti a mano
// non restano «stima Gemini confermata», fratello di T6-16/E71).
// Test scritto PRIMA della correzione.
import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*

fun main() {
    fun food(name: String, kcal: Double, p: Double?, c: Double?, f: Double?, brand: String? = null) =
        FoodItemRecord(name, 100.0, "g", kcal, p, c, f, null, brand)

    val catalog = listOf(
        food("Skyr bianco", 62.0, 11.0, 4.0, 0.2, "stima Gemini confermata"),
        food("Farina di avena", 370.0, 13.0, 60.0, 7.0),
        food("Tonno al naturale", 110.0, 25.0, 0.0, 1.0),
    )

    // Rimozione per nome normalizzato (maiuscole/spazi non contano).
    val afterRemove = removeChatFood(catalog, "  skyr BIANCO ")
    check(afterRemove.map { it.foodName } == listOf("Farina di avena", "Tonno al naturale")) {
        "rimozione per nome normalizzato: $afterRemove" }
    // Rimozione di una voce assente: lista invariata, nessun errore.
    check(removeChatFood(catalog, "Alimento inesistente") == catalog) { "rimozione assente = invariata" }
    // Rimozione dell'unica voce: catalogo vuoto dichiarato.
    check(removeChatFood(listOf(catalog[1]), "Farina di avena").isEmpty()) { "rimozione ultima voce" }

    // Correzione valori: la voce cambia, le altre no; la marca Gemini
    // cade perche' i valori corretti a mano non sono piu' la sua stima.
    val corrected = updateChatFood(catalog, "Skyr bianco",
        food("Skyr bianco", 59.0, 10.5, 3.8, 0.2, "stima Gemini confermata"))
    val skyr = corrected.first { it.foodName == "Skyr bianco" }
    check(skyr.caloriesKcal == 59.0 && skyr.proteinG == 10.5) { "correzione applicata: $skyr" }
    check(skyr.brand == null) { "marca Gemini rimossa dopo correzione manuale: ${skyr.brand}" }
    check(corrected.size == 3 && corrected[1] == catalog[1]) { "altre voci intatte" }

    // Correzione senza cambio valori: marca conservata (nessun falso).
    val unchanged = updateChatFood(catalog, "Skyr bianco", catalog[0])
    check(unchanged.first { it.foodName == "Skyr bianco" }.brand == "stima Gemini confermata") {
        "stessi valori: marca conservata" }
    // Correzione di voce assente: invariata.
    check(updateChatFood(catalog, "Assente", food("Assente", 1.0, null, null, null)) == catalog) {
        "correzione assente = invariata" }

    // Round-trip di persistenza dopo rimozione + correzione.
    val roundTrip = parseChatFoods(serializeChatFoods(corrected))
    check(roundTrip.map { it.foodName } == corrected.map { it.foodName }) { "round-trip nomi: $roundTrip" }
    check(roundTrip.first { it.foodName == "Skyr bianco" }.caloriesKcal == 59.0) { "round-trip valori corretti" }
    check(parseChatFoods(serializeChatFoods(afterRemove)).size == 2) { "round-trip dopo rimozione" }

    // Righe di gestione per il pannello: nome, valori per 100 g, marca.
    val lines = personalCatalogLines(catalog)
    check(lines.size == 3) { "una riga per voce: $lines" }
    check(lines[0].contains("Skyr bianco") && lines[0].contains("62") && lines[0].contains("stima Gemini confermata")) {
        "riga con valori e marca: ${lines[0]}" }
    check(personalCatalogLines(emptyList<FoodItemRecord>()).isEmpty()) { "catalogo vuoto: nessuna riga" }

    println("CatalogoPersonaleE74Check OK: rimozione/correzione catalogo personale, marca onesta, round-trip")
}
