import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.*

/**
 * Passo 473 (B) — ricerca alimenti sul database piu' grande (Open Food
 * Facts completo): ordinamento prima completi+pertinenti, stati onesti
 * distinti (nessun risultato != rete non riuscita), lista fino a 10.
 */
fun main() {
    // Ordinamento: completo+pertinente prima di parziale/non pertinente.
    val completo = FoodItemRecord("Riso basmati", 100.0, "g", 360.0, 7.0, 78.0, 1.0, 1.0, "MarcaA")
    val parziale = FoodItemRecord("Riso snack", 100.0, "g", 450.0, 5.0, null, null, null, null)
    val fuoriTema = FoodItemRecord("Biscotti al cioccolato", 100.0, "g", 480.0, 6.0, 60.0, 20.0, 3.0, "MarcaB")
    val sorted = sortOffProposals(listOf(parziale, fuoriTema, completo), "riso")
    check(sorted[0] == completo) { "completo+pertinente primo: $sorted" }
    check(sorted[1] == parziale) { "pertinente ma parziale secondo: $sorted" }
    check(sorted[2] == fuoriTema) { "completo ma fuori tema ultimo: $sorted" }
    check(offRelevanceScore(completo, "riso") > offRelevanceScore(parziale, "riso")) { "punteggio completezza" }

    // Stati distinti: rete muta = NETWORK_ERROR, mai «non trovato».
    val noNet = parseOpenFoodFacts(null, "riso")
    check(noNet.status == OffSearchStatus.NETWORK_ERROR) { "rete: ${noNet.status}" }
    check(noNet.statusText.contains("non riuscita") && !noNet.statusText.contains("nessun prodotto")) {
        "il testo di rete non dice «non trovato»: ${noNet.statusText}" }
    val empty = parseOpenFoodFacts("""{"hits":[]}""", "riso")
    check(empty.status == OffSearchStatus.EMPTY && empty.proposals.isEmpty()) { "vuoto onesto: $empty" }
    check(empty.statusText.contains("nessun prodotto")) { "vuoto dichiarato: ${empty.statusText}" }
    val bad = parseOpenFoodFacts("<html></html>", "riso")
    check(bad.status == OffSearchStatus.UNREADABLE) { "illeggibile distinto: ${bad.status}" }

    // Parsing reale: l'ordinamento riordina anche i risultati API.
    val json = """{"hits":[
      {"product_name":"Snack riso","nutriments":{"energy-kcal_100g":450,"proteins_100g":5}},
      {"product_name":"Riso su Riso","brands":["xx:galbusera"],"nutriments":{"energy-kcal_100g":460,"proteins_100g":7.1,"carbohydrates_100g":64.9,"fat_100g":17.5,"fiber_100g":7}}
    ]}"""
    val res = parseOpenFoodFacts(json, "riso")
    check(res.status == OffSearchStatus.OK && res.proposals.size == 2) { "ok: $res" }
    check(res.proposals[0].foodName == "Riso su Riso") { "completo primo dopo il parsing: ${res.proposals}" }
    println("OpenFoodFacts473Check OK")
}
