package it.evoluzione.evo4.data.local.room

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Database Room EVO 4.0 (v1). Persistenza locale specchio di LocalStore:
 * daily su chiave naturale, pasti su UUID backend, watermark change_log su riga singola,
 * schede/sedute su UUID client (progettate da zero il 2026-12-19, mai esistite nel backend).
 * La creazione dell'istanza (Room.databaseBuilder) vive nel lotto repository/app, non qui.
 */
@Database(
    entities = [
        DailyValueEntity::class,
        FoodMealEntity::class,
        DeletedMealEntity::class,
        FoodItemEntity::class,
        SyncStateEntity::class,
        WorkoutPlanEntity::class,
        PlanDayEntity::class,
        PlanExerciseEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        ExerciseSetEntity::class,
    ],
    version = EvoRoomSchema.DATABASE_VERSION,
    exportSchema = false,
)
abstract class EvoDatabase : RoomDatabase() {
    abstract fun dailyValueDao(): DailyValueDao
    abstract fun foodDao(): FoodDao
    abstract fun syncStateDao(): SyncStateDao
    abstract fun workoutDao(): WorkoutDao
}
