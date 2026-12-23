import it.evoluzione.evo4.data.local.room.DailyValueDao
import it.evoluzione.evo4.data.local.room.DailyValueEntity
import it.evoluzione.evo4.data.local.room.FoodDao
import it.evoluzione.evo4.data.local.room.FoodItemEntity
import it.evoluzione.evo4.data.local.room.FoodMealEntity
import it.evoluzione.evo4.data.local.room.SyncStateDao
import it.evoluzione.evo4.data.local.room.SyncStateEntity
import it.evoluzione.evo4.data.local.room.toItemEntities
import it.evoluzione.evo4.data.local.room.toMealEntity
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.remote.RemoteDataSource
import it.evoluzione.evo4.data.repository.EvoRepository
import it.evoluzione.evo4.data.sync.ChangeLogEntry
import it.evoluzione.evo4.data.sync.Watermark
import kotlinx.coroutines.runBlocking

/** DAO finti in memoria: stessa semantica REPLACE/FK dei DAO Room reali. */
class FakeDailyDao : DailyValueDao {
    val rows = mutableMapOf<String, DailyValueEntity>()
    override suspend fun upsertAll(r: List<DailyValueEntity>) { r.forEach { rows["${it.parameterCode}|${it.recordDate}"] = it } }
    override suspend fun byDate(date: String) = rows.values.filter { it.recordDate == date }
    override suspend fun byDateRange(from: String, to: String) = rows.values.filter { it.recordDate in from..to }.sortedWith(compareBy({ it.recordDate }, { it.parameterCode }))
    override suspend fun byCode(code: String) = rows.values.filter { it.parameterCode == code }.sortedBy { it.recordDate }
    override suspend fun all() = rows.values.sortedWith(compareBy({ it.recordDate }, { it.parameterCode }))
    override suspend fun count() = rows.size
}

class FakeFoodDao : FoodDao {
    val meals = mutableMapOf<String, FoodMealEntity>()
    val items = mutableMapOf<String, MutableList<FoodItemEntity>>()
    override suspend fun upsertMeal(meal: FoodMealEntity) { meals[meal.backendId] = meal }
    override suspend fun upsertItems(i: List<FoodItemEntity>) { i.forEach { val l = items.getOrPut(it.mealBackendId) { mutableListOf() }; l.removeAll { x -> x.position == it.position }; l.add(it) } }
    override suspend fun deleteItemsOf(mealId: String) { items.remove(mealId) }
    override suspend fun deleteMeal(backendId: String) { meals.remove(backendId); items.remove(backendId) }
    override suspend fun mealById(backendId: String) = meals[backendId]
    override suspend fun mealByExternalRequestId(e: String) = meals.values.firstOrNull { it.externalRequestId == e }
    override suspend fun mealsByDate(date: String) = meals.values.filter { it.mealDate == date }.sortedBy { it.mealType }
    override suspend fun itemsOf(mealId: String) = (items[mealId] ?: emptyList()).sortedBy { it.position }
    override suspend fun mealCount() = meals.size
    override suspend fun mealsAll() = meals.values.sortedWith(compareBy({ it.mealDate }, { it.mealType }))
}

class FakeSyncStateDao : SyncStateDao {
    var state: SyncStateEntity? = null
    override suspend fun save(s: SyncStateEntity) { state = s }
    override suspend fun load() = state
}

/** Remoto finto con dati REALI letti dal backend il 2026-12-19 (sola lettura). */
class FakeRemote : RemoteDataSource {
    val daily1812 = listOf(
        DailyValueRecord("steps", "2026-12-18", 24110.0, "count", "health_connect"),
        DailyValueRecord("cardio_training_min", "2026-12-18", 179.0, "min", "health_connect"),
        DailyValueRecord("strength_training_min", "2026-12-18", 51.0, "min", "health_connect"),
        DailyValueRecord("sleep_duration_min", "2026-12-18", 370.0, "min", "health_connect"),
    )
    val lunch = FoodMealRecord(
        backendId = "3446f8cd-f6b6-44f2-9773-e3dea54d12c5",
        mealDate = "2026-12-14", mealType = "lunch", source = "chat", externalRequestId = null,
        notes = "Pranzo; valori riso da etichetta, identificazione provvisoria; carboidrati uova non quantificati.",
        items = listOf(
            FoodItemRecord("Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0, null, "Esselunga"),
            FoodItemRecord("Uova intere", 100.0, "g", 128.0, 12.4, null, 8.7, null, null),
            FoodItemRecord("Riso precotto (variante non visibile)", 125.0, "g", 166.0, 3.1, 37.8, 0.2, null, null),
            FoodItemRecord("Olio di oliva", 10.0, "g", 90.0, 0.0, 0.0, 10.0, null, null),
        ),
    )
    var changeLog = listOf(ChangeLogEntry(14661L, "2026-12-19 12:00:00+00", "daily_values", "UPDATE", "row-x"))

    override suspend fun fetchDailyValues(recordDate: String) = daily1812.filter { it.recordDate == recordDate }
    override suspend fun fetchFoodMeals(mealDate: String) = listOf(lunch).filter { it.mealDate == mealDate }
    override suspend fun fetchAllFoodMeals(limit: Int) = listOf(lunch).take(limit)
    override suspend fun fetchChangeLogAfter(watermark: Watermark, limit: Int) =
        changeLog.filter { it.id > watermark.lastId }.take(limit)
}

fun main() = runBlocking {
    val dailyDao = FakeDailyDao(); val foodDao = FakeFoodDao(); val syncDao = FakeSyncStateDao()
    val remote = FakeRemote()
    val repo = EvoRepository(dailyDao, foodDao, syncDao, remote)

    // Daily reali 2026-12-18: prima passata inserisce, replay salta tutto.
    val d1 = repo.syncDaily("2026-12-18")
    check(d1.inserted == 4 && d1.updated == 0 && d1.skipped == 0) { "syncDaily 1: $d1" }
    val d2 = repo.syncDaily("2026-12-18")
    check(d2.inserted == 0 && d2.updated == 0 && d2.skipped == 4) { "syncDaily replay: $d2" }
    check(repo.snapshot("2026-12-18").steps == 24110.0) { "snapshot passi" }
    check(dailyDao.count() == 4)

    // Pasto reale 2026-12-14 (472 kcal): inserito una volta, replay senza duplicati.
    val m1 = repo.syncMeals("2026-12-14")
    check(m1.inserted == 1 && m1.skipped == 0) { "syncMeals 1: $m1" }
    val m2 = repo.syncMeals("2026-12-14")
    check(m2.inserted == 0 && m2.skipped == 1) { "syncMeals replay: $m2" }
    val diary = repo.diary("2026-12-14")
    check(Math.abs(diary.totalCaloriesKcal - 472.0) < 0.001) { "diario kcal: ${diary.totalCaloriesKcal}" }
    check(Math.abs(diary.totalProteinG - 35.9) < 0.001) { "diario proteine: ${diary.totalProteinG}" }
    check(foodDao.mealCount() == 1)

    // Dedup externalRequestId: bozza locale con id provvisorio, poi arriva l'UUID server.
    val draft = FoodMealRecord("local-draft-1", "2026-12-14", "dinner", "app", null, "req-xyz",
        listOf(FoodItemRecord("Pasta", 80.0, "g", 280.0, 10.0, 56.0, 1.0, null, null)))
    val serverMeal = draft.copy(backendId = "server-uuid-9")
    foodDao.upsertMeal(draft.toMealEntity())
    foodDao.upsertItems(draft.toItemEntities())
    val remote2 = object : RemoteDataSource by remote {
        override suspend fun fetchFoodMeals(mealDate: String) = listOf(serverMeal)
    }
    val repo2 = EvoRepository(dailyDao, foodDao, syncDao, remote2)
    val dm = repo2.syncMeals("2026-12-14")
    check(dm.updated == 1 && dm.inserted == 0) { "dedup ext: $dm" }
    check(foodDao.mealById("local-draft-1") == null && foodDao.mealById("server-uuid-9") != null) { "merge bozza->server" }
    check(foodDao.mealCount() == 2) { "conteggio dopo merge: ${foodDao.mealCount()}" }

    // Watermark: avanza sul change_log remoto e persiste; replay non avanza.
    check(repo.watermark().lastId == 0L)
    check(repo.advanceWatermarkFromRemote() == 1)
    check(repo.watermark().lastId == 14661L) { "watermark: ${repo.watermark()}" }
    check(repo.advanceWatermarkFromRemote() == 0)

    // Storico pasti completo (passo 361): syncMealsHistory su repo vuoto
    // inserisce il pasto storico fuori finestra 7 giorni; replay = skipped;
    // allLocalMeals lo restituisce tutto per il catalogo chat.
    val hDao = FakeDailyDao(); val hFood = FakeFoodDao(); val hSync = FakeSyncStateDao()
    val repoH = EvoRepository(hDao, hFood, hSync, FakeRemote())
    val h1 = repoH.syncMealsHistory()
    check(h1.inserted == 1 && h1.skipped == 0) { "syncMealsHistory 1: $h1" }
    val h2 = repoH.syncMealsHistory()
    check(h2.inserted == 0 && h2.skipped == 1) { "syncMealsHistory replay: $h2" }
    check(repoH.allLocalMeals().size == 1 && repoH.allLocalMeals()[0].items.size == 4) { "allLocalMeals: ${repoH.allLocalMeals()}" }
    // Remoto non collegato: sync storico dichiara zero e non scrive nulla.
    val repoNC = EvoRepository(hDao, FakeFoodDao(), hSync, it.evoluzione.evo4.data.remote.NotConnectedRemoteDataSource)
    val hNC = repoNC.syncMealsHistory()
    check(hNC.inserted == 0 && hNC.updated == 0 && hNC.skipped == 0) { "storico non collegato: $hNC" }

    println("RepositoryCheck OK: daily reali 2026-12-18 (passi 24110, replay skipped), pranzo reale 472,0 kcal senza duplicati, dedup externalRequestId bozza->server, watermark persistito id=14661, storico pasti completo 361 idempotente")
}
