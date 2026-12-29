import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.remote.NeonRestConfig
import it.evoluzione.evo4.data.sync.MealDeleteLogic
import it.evoluzione.evo4.data.sync.MealDeleteOp
import it.evoluzione.evo4.data.sync.MealDeleteOutcome
import it.evoluzione.evo4.data.sync.MealTombstone

// Lotto 918 (E102, A2): tombstone pasti — filtro anti-resurrezione,
// piano DELETE gemello sedute, richieste e sintesi onesta.
fun main() {
    fun meal(id: String, ext: String? = null) =
        FoodMealRecord(backendId = id, mealDate = "2026-12-29", mealType = "Pranzo", source = "chat", externalRequestId = ext)

    val tombstones = listOf(MealTombstone("m1", "ext-1"), MealTombstone("m2"))
    val incoming = listOf(meal("m1"), meal("mx", "ext-1"), meal("m2"), meal("m3"))
    val kept = MealDeleteLogic.filterIncoming(incoming, tombstones).map { it.backendId }
    check(kept == listOf("m3")) { "filtro tombstone (id + externalRequestId): atteso [m3], ottenuto $kept" }
    check(MealDeleteLogic.filterIncoming(incoming, emptyList()).size == 4) { "senza tombstone nessun filtro" }

    // Piano: solo id presenti sul server, voci prima dei pasti, ordine stabile.
    val ops = MealDeleteLogic.plan(listOf("m2", "m1", "m9"), setOf("m1", "m2"))
    check(ops == listOf(
        MealDeleteOp("food_items", "m1"), MealDeleteOp("food_items", "m2"),
        MealDeleteOp("food_meals", "m1"), MealDeleteOp("food_meals", "m2"),
    )) { "piano DELETE errato: $ops" }
    check(MealDeleteLogic.plan(listOf("m9"), setOf("m1")).isEmpty()) { "id assente sul server: nessuna DELETE" }

    // Richieste PostgREST: DELETE con filtro sulla colonna giusta; senza JWT nessuna richiesta.
    val cfg = NeonRestConfig(baseUrl = "https://example.test/rest", schema = "evoluzione", bearerToken = "jwt")
    val rItems = MealDeleteLogic.buildDeleteRequest(cfg, MealDeleteOp("food_items", "m1"))!!
    check(rItems.method == "DELETE" && rItems.url == "https://example.test/rest/food_items?meal_id=eq.m1") { "richiesta voci: ${rItems.url}" }
    val rMeal = MealDeleteLogic.buildDeleteRequest(cfg, MealDeleteOp("food_meals", "m1"))!!
    check(rMeal.url == "https://example.test/rest/food_meals?id=eq.m1") { "richiesta pasto: ${rMeal.url}" }
    check(MealDeleteLogic.buildDeleteRequest(cfg.copy(bearerToken = ""), MealDeleteOp("food_meals", "m1")) == null) { "senza JWT deve tornare null" }

    // Sintesi onesta.
    check(MealDeleteLogic.summarize(0, 0, null, null).outcome == MealDeleteOutcome.NONE) { "0/0 = NONE" }
    check(MealDeleteLogic.summarize(4, 4, null, 200).outcome == MealDeleteOutcome.DELETED) { "4/4 = DELETED" }
    check(MealDeleteLogic.summarize(2, 4, "food_meals", 403).outcome == MealDeleteOutcome.PARTIAL) { "2/4 = PARTIAL" }
    check(MealDeleteLogic.summarize(0, 4, "food_items", 403).outcome == MealDeleteOutcome.FAILED) { "0/4 = FAILED" }
    val failedText = MealDeleteLogic.statusText(MealDeleteLogic.summarize(0, 4, "food_items", 403))
    check(failedText.contains("NON riuscite") && failedText.contains("tombstone")) { "testo FAILED onesto: $failedText" }

    println("PastiTombstone918Check OK")
}
