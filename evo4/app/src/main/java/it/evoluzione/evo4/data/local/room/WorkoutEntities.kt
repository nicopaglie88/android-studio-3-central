package it.evoluzione.evo4.data.local.room

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord

/**
 * Entita' Room schede/sedute (progettazione 2026-12-19, vedi
 * hidden_files/schede-sedute-design.md). Il DB non e' mai stato creato su
 * alcun dispositivo (prima build ancora da fare): le tabelle entrano nella
 * v1 iniziale, nessuna migrazione. PK ovunque = UUID client o posizione
 * stabile nel contenitore, come per pasti/voci: replay = REPLACE, mai duplicati.
 */
@Entity(tableName = EvoRoomSchema.TABLE_PLANS)
data class WorkoutPlanEntity(
    @androidx.room.PrimaryKey val id: String,
    val name: String,
    val notes: String?,
    val isActive: Boolean,
    val createdAt: String,
    val updatedAt: String,
)

@Entity(
    tableName = EvoRoomSchema.TABLE_PLAN_DAYS,
    primaryKeys = ["planId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutPlanEntity::class,
            parentColumns = ["id"],
            childColumns = ["planId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["planId"])],
)
data class PlanDayEntity(
    val planId: String,
    val position: Int,
    val label: String,
)

@Entity(
    tableName = EvoRoomSchema.TABLE_PLAN_EXERCISES,
    primaryKeys = ["planId", "dayPosition", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlanDayEntity::class,
            parentColumns = ["planId", "position"],
            childColumns = ["planId", "dayPosition"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["planId", "dayPosition"])],
)
data class PlanExerciseEntity(
    val planId: String,
    val dayPosition: Int,
    val position: Int,
    val exerciseName: String,
    val targetSets: Int,
    val targetReps: String?,
    val targetWeightKg: Double?,
    val restSeconds: Int?,
    val notes: String?,
    /** Lotto 889 (scheda n. 9): flag singolo-manubrio (migrazione 2->3). */
    val singleDumbbell: Boolean = false,
)

@Entity(
    tableName = EvoRoomSchema.TABLE_SESSIONS,
    indices = [Index(value = ["externalRequestId"], unique = true), Index(value = ["sessionDate"])],
)
data class WorkoutSessionEntity(
    @androidx.room.PrimaryKey val id: String,
    val planId: String?,
    val planDayPosition: Int?,
    val planDayLabel: String?,
    val sessionDate: String,
    val startedAt: String?,
    val endedAt: String?,
    /** SessionStatus.name: DRAFT / ACTIVE / COMPLETED. */
    val status: String,
    val notes: String?,
    /** Per le sedute create dal client = id (dedup sync, pattern pasti). */
    val externalRequestId: String?,
    /** Lotto 845 (E78): presunte Pesi salvate alla chiusura (migrazione 1→2). */
    val presunteKcal: Double? = null,
    val presunteTesto: String? = null,
)

@Entity(
    tableName = EvoRoomSchema.TABLE_SESSION_EXERCISES,
    primaryKeys = ["sessionId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId"])],
)
data class SessionExerciseEntity(
    val sessionId: String,
    val position: Int,
    val exerciseName: String,
    val restSeconds: Int?,
    val notes: String?,
    /** Lotto 889 (scheda n. 9): flag singolo-manubrio ereditato (migrazione 2->3). */
    val singleDumbbell: Boolean = false,
)

@Entity(
    tableName = EvoRoomSchema.TABLE_SETS,
    primaryKeys = ["sessionId", "exercisePosition", "position"],
    foreignKeys = [
        ForeignKey(
            entity = SessionExerciseEntity::class,
            parentColumns = ["sessionId", "position"],
            childColumns = ["sessionId", "exercisePosition"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionId", "exercisePosition"])],
)
data class ExerciseSetEntity(
    val sessionId: String,
    val exercisePosition: Int,
    val position: Int,
    val reps: Int?,
    val weightKg: Double?,
    val completed: Boolean,
    val rpe: Double?,
)

// --- Mapper scheda ---

fun WorkoutPlanRecord.toPlanEntity(): WorkoutPlanEntity =
    WorkoutPlanEntity(id, name, notes, isActive, createdAt, updatedAt)

fun WorkoutPlanRecord.toDayEntities(): List<PlanDayEntity> =
    days.map { PlanDayEntity(id, it.position, it.label) }

fun WorkoutPlanRecord.toPlanExerciseEntities(): List<PlanExerciseEntity> =
    days.flatMap { day ->
        day.exercises.map { ex ->
            PlanExerciseEntity(
                planId = id, dayPosition = day.position, position = ex.position,
                exerciseName = ex.exerciseName, targetSets = ex.targetSets,
                targetReps = ex.targetReps, targetWeightKg = ex.targetWeightKg,
                restSeconds = ex.restSeconds, notes = ex.notes,
                singleDumbbell = ex.singleDumbbell,
            )
        }
    }

fun WorkoutPlanEntity.toRecord(
    days: List<PlanDayEntity>,
    exercises: List<PlanExerciseEntity>,
): WorkoutPlanRecord = WorkoutPlanRecord(
    id = id, name = name, notes = notes, isActive = isActive,
    createdAt = createdAt, updatedAt = updatedAt,
    days = days.sortedBy { it.position }.map { day ->
        PlanDayRecord(
            position = day.position, label = day.label,
            exercises = exercises
                .filter { it.dayPosition == day.position }
                .sortedBy { it.position }
                .map {
                    PlanExerciseRecord(
                        it.position, it.exerciseName, it.targetSets, it.targetReps,
                        it.targetWeightKg, it.restSeconds, it.notes, it.singleDumbbell,
                    )
                },
        )
    },
)

// --- Mapper seduta ---

fun WorkoutSessionRecord.toSessionEntity(): WorkoutSessionEntity = WorkoutSessionEntity(
    id = id, planId = planId, planDayPosition = planDayPosition, planDayLabel = planDayLabel,
    sessionDate = sessionDate, startedAt = startedAt, endedAt = endedAt,
    status = status.name, notes = notes, externalRequestId = externalRequestId,
    presunteKcal = presunteKcal, presunteTesto = presunteTesto,
)

fun WorkoutSessionRecord.toSessionExerciseEntities(): List<SessionExerciseEntity> =
    exercises.map {
        SessionExerciseEntity(id, it.position, it.exerciseName, it.restSeconds, it.notes, it.singleDumbbell)
    }

fun WorkoutSessionRecord.toSetEntities(): List<ExerciseSetEntity> =
    exercises.flatMap { ex ->
        ex.sets.map { s ->
            ExerciseSetEntity(
                sessionId = id, exercisePosition = ex.position, position = s.position,
                reps = s.reps, weightKg = s.weightKg, completed = s.completed, rpe = s.rpe,
            )
        }
    }

fun WorkoutSessionEntity.toRecord(
    exercises: List<SessionExerciseEntity>,
    sets: List<ExerciseSetEntity>,
): WorkoutSessionRecord = WorkoutSessionRecord(
    id = id, planId = planId, planDayPosition = planDayPosition, planDayLabel = planDayLabel,
    sessionDate = sessionDate, startedAt = startedAt, endedAt = endedAt,
    status = SessionStatus.valueOf(status), notes = notes,
    presunteKcal = presunteKcal, presunteTesto = presunteTesto,
    exercises = exercises.sortedBy { it.position }.map { ex ->
        SessionExerciseRecord(
            position = ex.position, exerciseName = ex.exerciseName,
            restSeconds = ex.restSeconds, notes = ex.notes, singleDumbbell = ex.singleDumbbell,
            sets = sets
                .filter { it.exercisePosition == ex.position }
                .sortedBy { it.position }
                .map { ExerciseSetRecord(it.position, it.reps, it.weightKg, it.completed, it.rpe) },
        )
    },
)
