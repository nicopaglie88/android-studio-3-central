import it.evoluzione.evo4.ui.foodchat.*

/**
 * Verifica host OPEN FOOD FACTS (passo 361): URL di ricerca sulla API
 * corrente (search.openfoodfacts.org — search.pl e api/v2/search sono
 * chiusi, prova dal vivo 2026-12-23), parsing della risposta nella forma
 * reale del servizio ({"hits":[...]}, nutriments per 100 g, brands come
 * lista con prefisso lingua), conversione kJ->kcal dichiarata quando
 * manca energy-kcal_100g, prodotti senza kcal scartati e contati, rete
 * muta dichiarata. Fixture con valori reali della risposta dal vivo
 * («Riso su Riso» Galbusera, 460 kcal/100g).
 */
fun main() {
    val url = openFoodFactsSearchUrl("riso basmati")
    check(url.startsWith("https://search.openfoodfacts.org/search?")) { url }
    check(url.contains("q=riso+basmati") && url.contains("page_size=20")) { url }

    val json = """{"hits":[
      {"product_name":"Riso su Riso","brands":["xx:galbusera"],"nutriments":{"energy-kcal_100g":460,"proteins_100g":7.1,"carbohydrates_100g":64.9,"fat_100g":17.5,"fiber_100g":7}},
      {"product_name":"Snack al riso","nutriments":{"energy_100g":2092,"proteins_100g":5}},
      {"product_name":"Prodotto senza valori","nutriments":{"proteins_100g":3}}
    ],"count":3}"""
    val res = parseOpenFoodFacts(json, "riso")
    check(res.proposals.size == 2) { "proposte: ${res.proposals}" }
    check(res.discarded == 1) { "senza kcal scartato e contato: ${res.discarded}" }
    val first = res.proposals[0]
    check(Math.abs(first.caloriesKcal!! - 460.0) < 0.001 && first.brand == "galbusera") { "primo (marca senza prefisso lingua): $first" }
    // 2092 kJ / 4,184 = 500 kcal dichiarate dalla conversione.
    check(Math.abs(res.proposals[1].caloriesKcal!! - 500.0) < 0.5) { "conversione kJ: ${res.proposals[1]}" }
    check(res.proposals[1].carbohydrateG == null) { "macro assenti restano null: ${res.proposals[1]}" }
    check(res.statusText.contains("da confermare")) { "stato onesto: ${res.statusText}" }

    // Forma storica {"products":[...]} con marca stringa: ancora accettata.
    val legacy = parseOpenFoodFacts("""{"products":[{"product_name":"Riso Basmati","brands":"MarcaX, Altra","nutriments":{"energy-kcal_100g":360}}]}""", "riso")
    check(legacy.proposals.size == 1 && legacy.proposals[0].brand == "MarcaX") { "forma storica: $legacy" }

    // Rete muta / risposta illeggibile (es. pagina HTML): dichiarato, resta l'inserimento a mano.
    val noNet = parseOpenFoodFacts(null, "riso")
    check(noNet.proposals.isEmpty() && noNet.statusText.contains("non ha risposto")) { "rete muta: $noNet" }
    val garbage = parseOpenFoodFacts("<!DOCTYPE html><html></html>", "riso")
    check(garbage.proposals.isEmpty() && garbage.statusText.contains("non leggibile")) { "illeggibile: $garbage" }

    println("OpenFoodFactsCheck OK: URL API corrente, parsing hits reale per-100g, marca senza prefisso, conversione kJ->kcal, scarti contati, rete muta dichiarata")
}
