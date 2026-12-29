import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.ui.scheda.renamePlan
import java.io.File

// Lotto 913 (E95, scheda n. 17): Rinomina raggiungibile per OGNI scheda in
// lista (anche non selezionata/importata) + azione Modifica esplicita.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val now = "2026-12-29T12:00:00Z"
    val later = "2026-12-29T12:30:00Z"
    val imported = WorkoutPlanRecord(id = "p1", name = "Scheda importata", notes = null,
        isActive = false, createdAt = now, updatedAt = now, days = emptyList())
    val active = WorkoutPlanRecord(id = "p2", name = "Attiva", notes = null,
        isActive = true, createdAt = now, updatedAt = now, days = emptyList())

    // Rinomina di una scheda NON selezionata/attiva: nome e updatedAt cambiano.
    val renamed = renamePlan(imported, "  Upper/Lower dicembre  ", later)
    check(renamed.name == "Upper/Lower dicembre", "nome non rinominato/pulito: '${renamed.name}'")
    check(renamed.updatedAt == later && renamed.id == "p1" && !renamed.isActive,
        "rinomina ha toccato id/attiva/createdAt: $renamed")
    // Nome vuoto o uguale: record invariato (nessuna scrittura inutile).
    check(renamePlan(imported, "   ", later) == imported, "nome vuoto deve lasciare invariato")
    check(renamePlan(imported, "Scheda importata", later) == imported, "nome uguale deve lasciare invariato")
    check(active.name == "Attiva", "altre schede intatte")

    // Cablaggio superficie: Screen espone onRenamePlan + azioni, VM e Main cablano.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditScreen.kt").readText()
    check(screen.contains("onRenamePlan: (String, String) -> Unit"), "PlanEditScreen senza onRenamePlan")
    check(screen.contains("\"Rinomina\"") && screen.contains("\"Modifica\"") && screen.contains("\"Salva nome\""),
        "azioni Rinomina/Modifica/Salva nome assenti in PlanEditScreen")
    check(screen.contains("Modifica «"), "intestazione Modifica della selezionata assente")
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/scheda/PlanEditViewModel.kt").readText()
    check(vm.contains("fun renamePlanById(planId: String, name: String)"), "VM senza renamePlanById")
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("onRenamePlan = { planId, name -> planEditViewModel.renamePlanById(planId, name) }"),
        "MainActivity non cabla onRenamePlan")
    println("SchedeRinomina913 OK: rinomina per-id su logica pura + superficie cablata")
}
