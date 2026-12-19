import it.evoluzione.evo4.data.local.InMemoryWatermarkStore
import it.evoluzione.evo4.data.local.LocalStore
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord

/**
 * Host check con dati REALI letti dal backend il 2026-12-19 (sola lettura):
 * pranzo 2026-12-14, id 3446f8cd-f6b6-44f2-9773-e3dea54d12c5, source chat,
 * external_request_id NULL, 4 voci, totale server 472.00 kcal / 35.90 g proteine.
 */
fun main() {
    val lunch = FoodMealRecord(
        backendId = "3446f8cd-f6b6-44f2-9773-e3dea54d12c5",
        mealDate = "2026-12-14", mealType = "lunch", source = "chat", externalRequestId = null,
        items = listOf(
            FoodItemRecord("Riso precotto (variante non visibile)", 125.0, "g", 166.0, 3.1, 37.8, 0.2, null, null),
            FoodItemRecord("Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0, null, null),
            FoodItemRecord("Uova intere", 100.0, "g", 128.0, 12.4, null, 8.7, null, null),
            FoodItemRecord("Olio di oliva", 10.0, "g", 90.0, 0.0, 0.0, 10.0, null, null),
        ),
    )
    check(Math.abs(lunch.totalCaloriesKcal - 472.0) < 0.001) { "totale kcal: ${lunch.totalCaloriesKcal}" }
    check(Math.abs(lunch.totalProteinG - 35.9) < 0.001) { "totale proteine: ${lunch.totalProteinG}" }

    val store = LocalStore(InMemoryWatermarkStore())
    val first = store.applyFoodMeals(listOf(lunch))
    check(first.inserted == 1 && store.mealCount() == 1) { "prima passata: $first" }
    val replay = store.applyFoodMeals(listOf(lunch))
    check(replay.skipped == 1 && store.mealCount() == 1) { "replay deve essere skipped, niente duplicati: $replay" }

    // Pasto creato dal client: stesso externalRequestId, backendId provvisorio poi definitivo.
    val draft = FoodMealRecord("local-1", "2026-12-19", "dinner", "app", externalRequestId = "req-1",
        items = listOf(FoodItemRecord("Petto di pollo", 200.0, "g", 220.0, 46.0, 0.0, 3.6, null, null)))
    val confirmed = draft.copy(backendId = "server-uuid-1")
    check(store.applyFoodMeals(listOf(draft)).inserted == 1)
    val merged = store.applyFoodMeals(listOf(confirmed))
    check(merged.updated == 1 && store.mealCount() == 2) { "dedup per externalRequestId fallita: $merged count=${store.mealCount()}" }

    val diary = store.diary("2026-12-14")
    check(diary.meals.size == 1 && Math.abs(diary.totalCaloriesKcal - 472.0) < 0.001) { "diario: $diary" }
    check(Math.abs(diary.residualKcal(2500.0) - 2028.0) < 0.001) { "residuo: ${diary.residualKcal(2500.0)}" }

    // Watermark persistito nello store: avanza solo in avanti.
    store.advanceWatermark(14660L, "2026-12-19 11:07:59+00")
    store.advanceWatermark(14000L, "vecchio")
    check(store.watermark.lastId == 14660L) { "watermark: ${store.watermark}" }

    println("FoodStoreCheck OK: pranzo reale 2026-12-14 = 472.0 kcal / 35.9 g proteine, replay senza duplicati, dedup externalRequestId, watermark persistito id=14660")
}
