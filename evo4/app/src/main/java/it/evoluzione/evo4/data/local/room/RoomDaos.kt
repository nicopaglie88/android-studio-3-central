package it.evoluzione.evo4.data.local.room

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/**
 * DAO Room EVO 4.0. Semantica volutamente allineata a LocalStore/SyncEngine:
 * - upsert con REPLACE sulla PK naturale (daily) e su backendId (pasti): mai duplicati;
 * - la decisione inserted/updated/skipped resta del motore sync puro (testato su host),
 *   i DAO fanno solo persistenza.
 */
@Dao
interface DailyValueDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<DailyValueEntity>)

    @Query("SELECT * FROM daily_values_local WHERE recordDate = :date")
    suspend fun byDate(date: String): List<DailyValueEntity>

    @Query("SELECT * FROM daily_values_local WHERE recordDate BETWEEN :from AND :to ORDER BY recordDate, parameterCode")
    suspend fun byDateRange(from: String, to: String): List<DailyValueEntity>

    @Query("SELECT * FROM daily_values_local WHERE parameterCode = :code ORDER BY recordDate")
    suspend fun byCode(code: String): List<DailyValueEntity>

    @Query("SELECT * FROM daily_values_local ORDER BY recordDate, parameterCode")
    suspend fun all(): List<DailyValueEntity>

    @Query("SELECT COUNT(*) FROM daily_values_local")
    suspend fun count(): Int
}

@Dao
interface FoodDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMeal(meal: FoodMealEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(items: List<FoodItemEntity>)

    @Query("DELETE FROM food_items_local WHERE mealBackendId = :mealId")
    suspend fun deleteItemsOf(mealId: String)

    /** Rimozione pasto (le voci seguono via FK CASCADE): serve al merge bozza locale -> UUID server. */
    @Query("DELETE FROM food_meals_local WHERE backendId = :backendId")
    suspend fun deleteMeal(backendId: String)

    // Tombstone pasti (lotto 918, E102): registrate alla cancellazione
    // in app, chiuse solo a propagazione Neon verificata dai conteggi.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTombstone(tombstone: DeletedMealEntity)

    @Query("SELECT * FROM deleted_meals_local")
    suspend fun tombstones(): List<DeletedMealEntity>

    @Query("DELETE FROM deleted_meals_local WHERE backendId = :backendId")
    suspend fun deleteTombstone(backendId: String)

    @Query("SELECT * FROM food_meals_local WHERE backendId = :backendId")
    suspend fun mealById(backendId: String): FoodMealEntity?

    @Query("SELECT * FROM food_meals_local WHERE externalRequestId = :externalRequestId")
    suspend fun mealByExternalRequestId(externalRequestId: String): FoodMealEntity?

    @Query("SELECT * FROM food_meals_local WHERE mealDate = :date ORDER BY mealType")
    suspend fun mealsByDate(date: String): List<FoodMealEntity>

    @Query("SELECT * FROM food_items_local WHERE mealBackendId = :mealId ORDER BY position")
    suspend fun itemsOf(mealId: String): List<FoodItemEntity>

    @Query("SELECT COUNT(*) FROM food_meals_local")
    suspend fun mealCount(): Int

    /** Tutti i pasti locali in ordine di data (catalogo storico chat, passo 361). */
    @Query("SELECT * FROM food_meals_local ORDER BY mealDate, mealType")
    suspend fun mealsAll(): List<FoodMealEntity>
}

@Dao
interface WorkoutDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: WorkoutPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDays(days: List<PlanDayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlanExercises(exercises: List<PlanExerciseEntity>)

    @Query("DELETE FROM workout_plan_days_local WHERE planId = :planId")
    suspend fun deleteDaysOf(planId: String)

    /** Eliminazione scheda (lotto 533): esercizi e riga scheda. */
    @Query("DELETE FROM workout_plan_exercises_local WHERE planId = :planId")
    suspend fun deletePlanExercisesOf(planId: String)

    @Query("DELETE FROM workout_plans_local WHERE id = :planId")
    suspend fun deletePlanRow(planId: String)

    @Query("SELECT * FROM workout_plans_local WHERE id = :planId")
    suspend fun planById(planId: String): WorkoutPlanEntity?

    @Query("SELECT * FROM workout_plan_days_local WHERE planId = :planId ORDER BY position")
    suspend fun daysOf(planId: String): List<PlanDayEntity>

    @Query("SELECT * FROM workout_plan_exercises_local WHERE planId = :planId ORDER BY dayPosition, position")
    suspend fun planExercisesOf(planId: String): List<PlanExerciseEntity>

    @Query("SELECT COUNT(*) FROM workout_plans_local")
    suspend fun planCount(): Int

    @Query("SELECT * FROM workout_plans_local ORDER BY isActive DESC, name")
    suspend fun plansAll(): List<WorkoutPlanEntity>

    @Query("SELECT * FROM workout_sessions_local ORDER BY sessionDate DESC, startedAt DESC")
    suspend fun sessionsAll(): List<WorkoutSessionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSession(session: WorkoutSessionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessionExercises(exercises: List<SessionExerciseEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSets(sets: List<ExerciseSetEntity>)

    @Query("DELETE FROM workout_session_exercises_local WHERE sessionId = :sessionId")
    suspend fun deleteExercisesOf(sessionId: String)

    /** Eliminazione seduta (lotto 539): serie e riga seduta. */
    @Query("DELETE FROM workout_sets_local WHERE sessionId = :sessionId")
    suspend fun deleteSetsOf(sessionId: String)

    @Query("DELETE FROM workout_sessions_local WHERE id = :sessionId")
    suspend fun deleteSessionRow(sessionId: String)

    @Query("SELECT * FROM workout_sessions_local WHERE id = :sessionId")
    suspend fun sessionById(sessionId: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions_local WHERE externalRequestId = :externalRequestId")
    suspend fun sessionByExternalRequestId(externalRequestId: String): WorkoutSessionEntity?

    @Query("SELECT * FROM workout_sessions_local WHERE sessionDate = :date ORDER BY startedAt")
    suspend fun sessionsByDate(date: String): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_sessions_local WHERE status = :status ORDER BY startedAt")
    suspend fun sessionsByStatus(status: String): List<WorkoutSessionEntity>

    @Query("SELECT * FROM workout_session_exercises_local WHERE sessionId = :sessionId ORDER BY position")
    suspend fun sessionExercisesOf(sessionId: String): List<SessionExerciseEntity>

    @Query("SELECT * FROM workout_sets_local WHERE sessionId = :sessionId ORDER BY exercisePosition, position")
    suspend fun setsOf(sessionId: String): List<ExerciseSetEntity>

    @Query("SELECT COUNT(*) FROM workout_sessions_local")
    suspend fun sessionCount(): Int
}

@Dao
interface SyncStateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(state: SyncStateEntity)

    @Query("SELECT * FROM sync_state WHERE id = 0")
    suspend fun load(): SyncStateEntity?
}
