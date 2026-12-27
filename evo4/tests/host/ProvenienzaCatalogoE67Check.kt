// Lotto 802 (E67, chat 5 Q2, classe DATI): provenienza onesta del
// catalogo proposte Diario. Regressione provata alla fonte: la voce
// «yogurt greco» da 59 kcal veniva dallo STORICO pasti (stima
// ChatGPT 2026-12-05) e l'app diceva «trovato nel database», mentre
// il database verificato ha la voce da 61 kcal (USDA).
// Regole: (1) priorita' database verificato > catalogo locale >
// storico; (2) la voce dallo storico si dichiara dallo storico
// (possibile stima), mai «nel database»; (3) il riepilogo Gemini
// distingue le provenienze.
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.foodchat.CATALOG_ORIGIN_DATABASE
import it.evoluzione.evo4.ui.foodchat.CATALOG_ORIGIN_HISTORY
import it.evoluzione.evo4.ui.foodchat.buildIntegratedCatalog
import it.evoluzione.evo4.ui.foodchat.catalogProvenanceSummary
import it.evoluzione.evo4.ui.foodchat.parseFoodChat

private fun item(name: String, kcal: Double, p: Double? = null, c: Double? = null, g: Double? = null) =
    FoodItemRecord(name, 100.0, "g", kcal, p, c, g, null, null)

private fun meal(items: List<FoodItemRecord>) = FoodMealRecord(
    backendId = "m1", mealDate = "2026-12-05", mealType = "breakfast",
    source = "chat", externalRequestId = null, items = items)

fun main() {
    // Caso reale chat 5: storico con stima 59 (piu' macro note),
    // database verificato con 61 (meno macro): vince il DATABASE.
    val history = listOf(meal(listOf(item("Yogurt greco", 59.0, 10.0, 4.0, 0.0))))
    val db = listOf(item("Yogurt greco bianco 0% grassi", 61.0, 10.3).copy(foodName = "Yogurt greco"))
    val catalog = buildIntegratedCatalog(history, emptyList(), db)
    check(catalog.size == 1) { "una voce: ${catalog.size}" }
    check(catalog[0].caloriesKcal == 61.0) { "vince il database verificato: ${catalog[0].caloriesKcal}" }
    check(catalog[0].origin == CATALOG_ORIGIN_DATABASE) { "origine database: ${catalog[0].origin}" }

    // Solo storico: la voce resta utilizzabile ma si dichiara storica.
    val onlyHistory = buildIntegratedCatalog(history, emptyList())
    check(onlyHistory.size == 1 && onlyHistory[0].origin == CATALOG_ORIGIN_HISTORY) {
        "origine storico: ${onlyHistory.map { it.origin }}" }
    val parsed = parseFoodChat("yogurt greco 100g", onlyHistory)
    check(parsed.lines.size == 1 && parsed.lines[0].matched != null) { "match storico" }
    check(parsed.lines[0].statusText.contains("storico pasti")) {
        "provenienza storica dichiarata: ${parsed.lines[0].statusText}" }
    check(!parsed.lines[0].statusText.contains("trovato nel database")) {
        "mai «database» per lo storico: ${parsed.lines[0].statusText}" }

    // Locale batte storico anche con meno macro.
    val local = listOf(item("Yogurt greco", 62.0))
    val withLocal = buildIntegratedCatalog(history, local)
    check(withLocal[0].caloriesKcal == 62.0) { "vince il locale: ${withLocal[0].caloriesKcal}" }

    // Riepilogo provenienze onesto.
    check(catalogProvenanceSummary(listOf(catalog[0])).contains("database")) { "riepilogo db" }
    check(catalogProvenanceSummary(onlyHistory).contains("storico")) { "riepilogo storico" }
    println("ProvenienzaCatalogoE67 OK")
}
