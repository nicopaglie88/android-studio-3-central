import it.evoluzione.evo4.data.local.room.EvoRoomSchema
import it.evoluzione.evo4.data.local.room.toEntity
import it.evoluzione.evo4.data.local.room.toItemEntities
import it.evoluzione.evo4.data.local.room.toMealEntity
import it.evoluzione.evo4.data.local.room.toRecord
import it.evoluzione.evo4.data.local.room.toWatermark
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.Watermark

/**
 * Host check dello strato Room (entita'/DAO/Database compilati contro i jar Room 2.7.2
 * reali; il processore KSP gira solo nella build Gradle/Android):
 * - round-trip record <-> entita' senza perdita per daily, pasti+voci, watermark;
 * - dati REALI: pranzo 2026-12-14 (472,0 kcal) e snapshot daily 2026-12-18 (passi 24110);
 * - costanti schema allineate al contratto LocalStore.
 */
fun main() {
    check(EvoRoomSchema.TABLE_DAILY == "daily_values_local")
    check(EvoRoomSchema.TABLE_MEALS == "food_meals_local")
    check(EvoRoomSchema.TABLE_ITEMS == "food_items_local")
    check(EvoRoomSchema.TABLE_SYNC_STATE == "sync_state")
    check(EvoRoomSchema.DATABASE_VERSION == 1)

    val daily = DailyValueRecord("steps", "2026-12-18", 24110.0, "count", "health_connect")
    check(daily.toEntity().toRecord() == daily) { "round-trip daily: ${daily.toEntity()}" }
    check(daily.toEntity().parameterCode == "steps" && daily.toEntity().recordDate == "2026-12-18")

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
    val mealEntity = lunch.toMealEntity()
    val itemEntities = lunch.toItemEntities()
    check(itemEntities.map { it.position } == listOf(0, 1, 2, 3)) { "posizioni voci: $itemEntities" }
    check(itemEntities.all { it.mealBackendId == lunch.backendId })
    val back = mealEntity.toRecord(itemEntities.reversed()) // toRecord riordina per position
    check(back == lunch) { "round-trip pasto: $back" }
    check(Math.abs(back.totalCaloriesKcal - 472.0) < 0.001)

    val w = Watermark(14660L, "2026-12-19 11:07:59+00")
    check(w.toEntity().toWatermark() == w) { "round-trip watermark" }
    check(w.toEntity().id == EvoRoomSchema.SYNC_STATE_SINGLE_ROW_ID)

    println("RoomMappingCheck OK: round-trip daily/pasto reale 472,0 kcal/watermark id=14660, schema v1 (4 tabelle), posizioni voci stabili")
}
