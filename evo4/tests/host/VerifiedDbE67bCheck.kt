// Lotto 867 (E67-b): lettura vera di evoluzione.food_database.
// Catena provata end-to-end con HTTP falso: richiesta PostgREST ->
// parsing (valori per 100 g) -> trasporto -> catalogo integrato, dove
// la voce del database verificato (yogurt 61 kcal USDA) batte la
// stima storica (59 kcal) — il caso reale della chat 5 (Q2/E67).
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.remote.HttpGet
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.remote.NeonRestParsing
import it.evoluzione.evo4.data.remote.NeonRestRequests
import it.evoluzione.evo4.data.remote.NeonRestTransport
import it.evoluzione.evo4.data.remote.NEON_DATA_API_URL
import it.evoluzione.evo4.ui.foodchat.CATALOG_ORIGIN_DATABASE
import it.evoluzione.evo4.ui.foodchat.buildIntegratedCatalog
import kotlinx.coroutines.runBlocking

fun main() = runBlocking {
    val cfg = NeonRestConfig(apiKey = "test-key-non-reale")

    // Richiesta: endpoint food_database, ordine per nome, limite dichiarato, chiave mai in URL.
    val req = NeonRestRequests.verifiedFoods(cfg, 500)
    check(req.url.startsWith("$NEON_DATA_API_URL/food_database?")) { req.url }
    check(req.url.contains("order=name") && req.url.contains("limit=500")) { req.url }
    check(req.url.contains("calories_kcal")) { req.url }
    check(!req.url.contains("test-key")) { "la chiave non deve finire nell'URL" }
    check(runCatching { NeonRestRequests.verifiedFoods(cfg, 0) }.isFailure)
    check(runCatching { NeonRestRequests.verifiedFoods(NeonRestConfig(), 500) }.isFailure)

    // Parsing con payload nella forma reale della tabella (yogurt USDA 61 kcal/100 g).
    val dbJson = """[{"name":"Yogurt greco","brand":null,"barcode":null,"calories_kcal":61,"protein_g":10.3,"carbohydrate_g":3.64,"fat_g":0.37,"fiber_g":null},{"name":"Skyr naturale","brand":"Milbona","barcode":"123","calories_kcal":62,"protein_g":11,"carbohydrate_g":4,"fat_g":0.2,"fiber_g":0}]"""
    val db = NeonRestParsing.verifiedFoods(dbJson)
    check(db.size == 2) { "$db" }
    check(db[0].foodName == "Yogurt greco" && db[0].caloriesKcal == 61.0) { "${db[0]}" }
    check(db[0].quantity == 100.0 && db[0].quantityUnit == "g") { "valori per 100 g: ${db[0]}" }
    check(db[0].fiberG == null) { "null alla fonte resta null: ${db[0]}" }
    check(runCatching { NeonRestParsing.verifiedFoods("""[{"brand":"x"}]""") }.isFailure) {
        "riga senza name deve essere rifiutata" }

    // Trasporto end-to-end con HTTP falso.
    var seenUrl = ""
    val http = HttpGet { url, _ -> seenUrl = url; dbJson }
    val transport = NeonRestTransport(cfg, http)
    val fetched = transport.fetchVerifiedFoods(500)
    check(fetched.size == 2 && seenUrl.contains("/food_database")) { "$fetched / $seenUrl" }

    // Catalogo integrato alimentato dal trasporto: il database batte lo storico.
    val historyItem = FoodItemRecord("Yogurt greco", 100.0, "g", 59.0, 10.0, 4.0, 0.0, null, null)
    val meal = FoodMealRecord("m1", "2026-12-05", "breakfast", "chat", null, null, listOf(historyItem))
    val catalog = buildIntegratedCatalog(listOf(meal), emptyList(), fetched)
    val yogurt = catalog.single { it.foodName == "Yogurt greco" }
    check(yogurt.caloriesKcal == 61.0) { "vince il database verificato: ${yogurt.caloriesKcal}" }
    check(yogurt.origin == CATALOG_ORIGIN_DATABASE) { "origine database: ${yogurt.origin}" }
    println("VerifiedDbE67bCheck OK: richiesta/parsing/trasporto food_database e priorita' database sullo storico (61 vs 59)")
}
