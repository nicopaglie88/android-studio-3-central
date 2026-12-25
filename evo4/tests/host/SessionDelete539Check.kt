import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.scheda.removeDay
import it.evoluzione.evo4.ui.seduta.sessionsAfterDelete

/**
 * Lotto 539 (2026-12-25, collaudo sul campo): eliminazione SESSIONE ed
 * eliminazione GIORNATA esplicita. Logica pura: la lista senza la seduta
 * indicata (id assente = invariata, mai duplicati) e la rimozione giornata
 * con rinumerazione contigua delle posizioni restanti.
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "p1", name = "Scheda", notes = null, isActive = true,
        createdAt = "2026-12-25T00:00:00Z", updatedAt = "2026-12-25T00:00:00Z",
        days = listOf(
            PlanDayRecord(0, "Lunedi A", listOf(PlanExerciseRecord(0, "Panca", 4, "8", 60.0, 90, null))),
            PlanDayRecord(1, "Mercoledi", listOf(PlanExerciseRecord(0, "Squat", 3, "5", 80.0, 120, null))),
            PlanDayRecord(2, "Venerdi B", listOf(PlanExerciseRecord(0, "Stacco", 3, "5", 100.0, 120, null))),
        ),
    )
    val s1 = WorkoutSessionRecord.fromPlanDay("s1", plan, plan.days[0], "2026-12-24", "2026-12-24T07:00:00Z")
    val s2 = WorkoutSessionRecord.fromPlanDay("s2", plan, plan.days[2], "2026-12-25", "2026-12-25T07:00:00Z")

    val after = sessionsAfterDelete(listOf(s1, s2), "s1")
    check(after.size == 1 && after[0].id == "s2") { "eliminazione sessione: $after" }
    check(sessionsAfterDelete(listOf(s1, s2), "zz") == listOf(s1, s2)) { "id assente = invariata" }
    check(sessionsAfterDelete(listOf(s1), "s1").isEmpty()) { "unica sessione eliminata = vuoto" }
    check(sessionsAfterDelete(emptyList(), "s1").isEmpty()) { "lista vuota resta vuota" }

    // Giornata centrale rimossa: le restanti si rinumerano 0..n-1 contigue
    val cut = removeDay(plan, 1, "2026-12-25T08:00:00Z")
    check(cut.days.map { it.label } == listOf("Lunedi A", "Venerdi B")) { "giornate restanti: ${cut.days}" }
    check(cut.days.map { it.position } == listOf(0, 1)) { "posizioni rinumerate: ${cut.days.map { it.position }}" }
    check(removeDay(plan, 9, "2026-12-25T08:00:00Z") == plan) { "posizione assente = scheda invariata" }
    println("SessionDelete539Check OK")
}
