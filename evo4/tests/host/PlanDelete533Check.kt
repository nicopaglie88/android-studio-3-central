import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.ui.scheda.planSummary
import it.evoluzione.evo4.ui.scheda.plansAfterDelete

private fun plan(id: String, active: Boolean, days: Int, exPerDay: Int, sets: Int = 3) = WorkoutPlanRecord(
    id = id, name = id, notes = null, isActive = active, createdAt = "2026-12-25T00:00:00Z", updatedAt = "2026-12-25T00:00:00Z",
    days = (0 until days).map { d -> PlanDayRecord(d, "G$d", (0 until exPerDay).map { e -> PlanExerciseRecord(e, "Ex$e", sets, "10", null, null, null) }) },
)

fun main() {
    val a = plan("A", true, 4, 8, 3)   // 4 giornate, 32 esercizi... conteggi espliciti sotto
    val b = plan("B", false, 4, 7, 2)
    check(planSummary(a) == "4 giornate · 32 esercizi · 96 serie") { planSummary(a) }
    check(planSummary(b) == "4 giornate · 28 esercizi · 56 serie") { planSummary(b) }
    // eliminazione della attiva: la prima restante viene promossa
    val out = plansAfterDelete(listOf(a, b), "A", "2026-12-25T08:00:00Z")
    check(out.found && out.deletedWasActive && out.remaining.size == 1 && out.remaining[0].id == "B" && out.remaining[0].isActive)
    check(out.changedToSave.size == 1 && out.changedToSave[0].id == "B" && out.newSelectedId == "B")
    // eliminazione di una non attiva: nessuna promozione
    val out2 = plansAfterDelete(listOf(a, b), "B", "2026-12-25T08:00:00Z")
    check(out2.found && !out2.deletedWasActive && out2.changedToSave.isEmpty() && out2.remaining[0].isActive && out2.newSelectedId == "A")
    // id assente: nessun cambiamento
    val out3 = plansAfterDelete(listOf(a, b), "ZZ", "2026-12-25T08:00:00Z")
    check(!out3.found && out3.remaining.size == 2 && out3.changedToSave.isEmpty())
    // eliminazione dell'unica scheda: resta vuoto, nessuna selezione
    val out4 = plansAfterDelete(listOf(a), "A", "2026-12-25T08:00:00Z")
    check(out4.found && out4.remaining.isEmpty() && out4.newSelectedId == null && out4.changedToSave.isEmpty())
    println("PlanDelete533Check OK")
}
