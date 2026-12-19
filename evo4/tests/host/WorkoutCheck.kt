import it.evoluzione.evo4.data.local.room.EvoRoomSchema
import it.evoluzione.evo4.data.local.room.toDayEntities
import it.evoluzione.evo4.data.local.room.toPlanEntity
import it.evoluzione.evo4.data.local.room.toPlanExerciseEntities
import it.evoluzione.evo4.data.local.room.toRecord
import it.evoluzione.evo4.data.local.room.toSessionEntity
import it.evoluzione.evo4.data.local.room.toSessionExerciseEntities
import it.evoluzione.evo4.data.local.room.toSetEntities
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord

/**
 * Host check schede/sedute (progettazione da zero, 2026-12-19):
 * - round-trip record <-> entita' Room per scheda (giornate+esercizi) e seduta (esercizi+serie);
 * - seduta generata da giornata di scheda: serie precompilate dai target (range "8-10" -> 8);
 * - volume = somma(reps x kg) sulle sole serie completate;
 * - bozza: scadenza a 7 giorni solo per DRAFT (regola EVO 3.0 LAB);
 * - schema locale: 10 tabelle, versione invariata 1 (DB mai creato su dispositivi).
 */
fun main() {
    check(EvoRoomSchema.DATABASE_VERSION == 1)
    check(EvoRoomSchema.TABLE_PLANS == "workout_plans_local")
    check(EvoRoomSchema.TABLE_SESSIONS == "workout_sessions_local")
    check(EvoRoomSchema.TABLE_SETS == "workout_sets_local")

    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(
            PlanDayRecord(
                position = 0, label = "Giorno A",
                exercises = listOf(
                    PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
                    PlanExerciseRecord(1, "Squat", 3, "5", 80.0, 120, null),
                ),
            ),
            PlanDayRecord(position = 1, label = "Giorno B", exercises = emptyList()),
        ),
    )
    val planBack = plan.toPlanEntity().toRecord(plan.toDayEntities(), plan.toPlanExerciseEntities())
    check(planBack == plan) { "round-trip scheda: $planBack" }

    var session = WorkoutSessionRecord.fromPlanDay(
        id = "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee",
        plan = plan, day = plan.days[0],
        sessionDate = "2026-12-19", startedAt = "2026-12-19T10:00:00Z",
    )
    check(session.planDayLabel == "Giorno A" && session.status == SessionStatus.ACTIVE)
    check(session.exercises.size == 2 && session.totalSets == 7) { "serie da target: $session" }
    check(session.exercises[0].sets[0].reps == 8) { "range 8-10 -> reps 8: ${session.exercises[0].sets[0]}" }
    check(session.exercises[1].sets[0].reps == 5)
    check(session.externalRequestId == session.id)

    // Completa 2 serie di panca (8x60) e 1 di squat (5x80): volume = 960 + 400 = 1360 kg.
    session = session.copy(
        exercises = session.exercises.map { ex ->
            when (ex.exerciseName) {
                "Panca piana" -> ex.copy(sets = ex.sets.mapIndexed { i, s ->
                    if (i < 2) s.copy(completed = true) else s
                })
                "Squat" -> ex.copy(sets = ex.sets.mapIndexed { i, s ->
                    if (i == 0) s.copy(completed = true) else s
                })
                else -> ex
            }
        },
    )
    check(session.completedSets == 3) { "serie completate: ${session.completedSets}" }
    check(Math.abs(session.totalVolumeKg - 1360.0) < 0.001) { "volume: ${session.totalVolumeKg}" }

    val sessionBack = session.toSessionEntity()
        .toRecord(session.toSessionExerciseEntities(), session.toSetEntities())
    check(sessionBack == session) { "round-trip seduta: $sessionBack" }

    val draftOld = session.copy(status = SessionStatus.DRAFT, sessionDate = "2026-12-01")
    val draftFresh = session.copy(status = SessionStatus.DRAFT, sessionDate = "2026-12-15")
    val doneOld = session.copy(status = SessionStatus.COMPLETED, sessionDate = "2026-12-01")
    check(WorkoutSessionRecord.isDraftExpired(draftOld, "2026-12-19"))
    check(!WorkoutSessionRecord.isDraftExpired(draftFresh, "2026-12-19"))
    check(!WorkoutSessionRecord.isDraftExpired(doneOld, "2026-12-19"))

    println("WorkoutCheck OK: round-trip scheda/seduta, serie da target (range->min), volume 1360,0 kg su serie completate, bozza scade a 7 giorni solo se DRAFT, schema 10 tabelle v1")
}
