package it.evoluzione.evo4.data.local.room

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import it.evoluzione.evo4.data.model.DailyValueRecord
import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.data.sync.Watermark

/** Nomi tabella Room: unica fonte di verita', specchio del contratto in LocalStore.kt. */
object EvoRoomSchema {
    const val DATABASE_NAME = "evo4.db"
    const val DATABASE_VERSION = 5
    const val TABLE_DAILY = "daily_values_local"
    const val TABLE_MEALS = "food_meals_local"
    const val TABLE_DELETED_MEALS = "deleted_meals_local"
    const val TABLE_ITEMS = "food_items_local"
    const val TABLE_SYNC_STATE = "sync_state"
    const val TABLE_PLANS = "workout_plans_local"
    const val TABLE_PLAN_DAYS = "workout_plan_days_local"
    const val TABLE_PLAN_EXERCISES = "workout_plan_exercises_local"
    const val TABLE_SESSIONS = "workout_sessions_local"
    const val TABLE_SESSION_EXERCISES = "workout_session_exercises_local"
    const val TABLE_SETS = "workout_sets_local"
    const val SYNC_STATE_SINGLE_ROW_ID = 0
}

/**
 * Riga daily_values locale. PK composta = chiave naturale backend (parameter_id, record_date):
 * l'upsert Room su questa PK e' la stessa semantica idempotente di SyncEngine/LocalStore.
 */
@Entity(tableName = EvoRoomSchema.TABLE_DAILY, primaryKeys = ["parameterCode", "recordDate"])
data class DailyValueEntity(
    val parameterCode: String,
    val recordDate: String,
    val valueNumeric: Double?,
    val unit: String?,
    val source: String,
)

fun DailyValueRecord.toEntity(): DailyValueEntity =
    DailyValueEntity(parameterCode, recordDate, valueNumeric, unit, source)

fun DailyValueEntity.toRecord(): DailyValueRecord =
    DailyValueRecord(parameterCode, recordDate, valueNumeric, unit, source)

/**
 * Pasto locale. PK = UUID backend food_meals.id (mai externalRequestId: solo 9/38 pasti
 * reali lo hanno). Indice unico su externalRequestId: in SQLite un indice unico ammette
 * piu' NULL, quindi i pasti storici con NULL non collidono; i pasti creati dal client
 * deduplicano su externalRequestId come in LocalStore.applyFoodMeals.
 */
@Entity(
    tableName = EvoRoomSchema.TABLE_MEALS,
    indices = [Index(value = ["externalRequestId"], unique = true)],
)
data class FoodMealEntity(
    @androidx.room.PrimaryKey val backendId: String,
    val mealDate: String,
    val mealType: String,
    val source: String,
    val notes: String?,
    val externalRequestId: String?,
    /** Lotto 899 (E87): orario di registrazione alla fonte (created_at); null = non noto. */
    val createdAt: String? = null,
)

/** Voce di un pasto. PK (mealBackendId, position): ordine stabile, FK con delete a cascata. */
@Entity(
    tableName = EvoRoomSchema.TABLE_ITEMS,
    primaryKeys = ["mealBackendId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = FoodMealEntity::class,
            parentColumns = ["backendId"],
            childColumns = ["mealBackendId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["mealBackendId"])],
)
data class FoodItemEntity(
    val mealBackendId: String,
    val position: Int,
    val foodName: String,
    val quantity: Double?,
    val quantityUnit: String?,
    val caloriesKcal: Double?,
    val proteinG: Double?,
    val carbohydrateG: Double?,
    val fatG: Double?,
    val fiberG: Double?,
    val brand: String?,
)

fun FoodMealRecord.toMealEntity(): FoodMealEntity =
    FoodMealEntity(backendId, mealDate, mealType, source, notes, externalRequestId, createdAt)

fun FoodMealRecord.toItemEntities(): List<FoodItemEntity> =
    items.mapIndexed { i, item ->
        FoodItemEntity(
            mealBackendId = backendId, position = i, foodName = item.foodName,
            quantity = item.quantity, quantityUnit = item.quantityUnit,
            caloriesKcal = item.caloriesKcal, proteinG = item.proteinG,
            carbohydrateG = item.carbohydrateG, fatG = item.fatG,
            fiberG = item.fiberG, brand = item.brand,
        )
    }

fun FoodItemEntity.toRecord(): FoodItemRecord = FoodItemRecord(
    foodName, quantity, quantityUnit, caloriesKcal, proteinG,
    carbohydrateG, fatG, fiberG, brand,
)

fun FoodMealEntity.toRecord(items: List<FoodItemEntity>): FoodMealRecord = FoodMealRecord(
    backendId = backendId, mealDate = mealDate, mealType = mealType, source = source,
    notes = notes, externalRequestId = externalRequestId,
    items = items.sortedBy { it.position }.map { it.toRecord() },
    createdAt = createdAt,
)

/** Stato sync: una sola riga (id = SYNC_STATE_SINGLE_ROW_ID) con il watermark change_log. */
@Entity(tableName = EvoRoomSchema.TABLE_SYNC_STATE)
data class SyncStateEntity(
    @androidx.room.PrimaryKey val id: Int = EvoRoomSchema.SYNC_STATE_SINGLE_ROW_ID,
    val lastId: Long,
    val lastChangedAt: String,
)

/**
 * Tombstone pasto (lotto 918, E102): un pasto cancellato in app resta
 * registrato qui finche' la cancellazione non e' propagata su Neon e
 * verificata dai conteggi (ri-lettura: id assente sul server). Finche'
 * la tombstone esiste, la sync NON reimporta il pasto.
 */
@androidx.room.Entity(tableName = EvoRoomSchema.TABLE_DELETED_MEALS)
data class DeletedMealEntity(
    @androidx.room.PrimaryKey val backendId: String,
    val externalRequestId: String? = null,
    val deletedAt: String = "",
)

fun Watermark.toEntity(): SyncStateEntity = SyncStateEntity(lastId = lastId, lastChangedAt = lastChangedAt)
fun SyncStateEntity.toWatermark(): Watermark = Watermark(lastId, lastChangedAt)
