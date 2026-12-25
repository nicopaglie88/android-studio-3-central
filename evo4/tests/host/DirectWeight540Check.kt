import it.evoluzione.evo4.ui.seduta.parseDirectWeight
import it.evoluzione.evo4.ui.scheda.plansAfterDelete
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord

/**
 * Lotto 540 (2026-12-25, collaudo sul campo): peso DIRETTO numerico in
 * seduta (parse: virgola/punto, intervallo 0..1000, invalidi = null, mai
 * valori inventati) ed eliminazione scheda dalla LISTA (stessa logica
 * pura plansAfterDelete del lotto 533, applicata a un id qualsiasi).
 */
fun main() {
    check(parseDirectWeight("80") == 80.0)
    check(parseDirectWeight("62,5") == 62.5) { "virgola: ${parseDirectWeight("62,5")}" }
    check(parseDirectWeight("62.5") == 62.5)
    check(parseDirectWeight("  100  ") == 100.0)
    check(parseDirectWeight("0") == 0.0)
    check(parseDirectWeight("") == null)
    check(parseDirectWeight("abc") == null)
    check(parseDirectWeight("12a") == null)
    check(parseDirectWeight("-5") == null) { "negativi rifiutati" }
    check(parseDirectWeight("1001") == null) { "oltre 1000 rifiutato" }
    check(parseDirectWeight("1.2.3") == null)

    fun plan(id: String, active: Boolean) = WorkoutPlanRecord(
        id = id, name = id, notes = null, isActive = active,
        createdAt = "2026-12-25T00:00:00Z", updatedAt = "2026-12-25T00:00:00Z",
        days = listOf(PlanDayRecord(0, "G", listOf(PlanExerciseRecord(0, "Ex", 3, "10", null, null, null)))),
    )
    val a = plan("A", true); val b = plan("B", false); val c = plan("C", false)
    // Dalla lista: elimino una NON selezionata/attiva (B) — A resta attiva e selezionata
    val out = plansAfterDelete(listOf(a, b, c), "B", "2026-12-25T08:00:00Z")
    check(out.found && out.remaining.map { it.id } == listOf("A", "C") && out.newSelectedId == "A" && out.changedToSave.isEmpty())
    // Dalla lista: elimino la attiva (A) — la prima restante (B) viene promossa
    val out2 = plansAfterDelete(listOf(a, b, c), "A", "2026-12-25T08:00:00Z")
    check(out2.deletedWasActive && out2.remaining[0].id == "B" && out2.remaining[0].isActive && out2.newSelectedId == "B")
    println("DirectWeight540Check OK")
}
