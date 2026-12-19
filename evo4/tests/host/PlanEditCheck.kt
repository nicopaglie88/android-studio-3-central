import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.scheda.*

/**
 * Verifica host editor schede (Fase 4, 2026-12-19): creazione con UUID client,
 * validazioni oneste (nome/label vuoti e serie fuori range rifiutati, record
 * invariato), giornate/esercizi con posizioni contigue, rimozioni con
 * rinumerazione, singola scheda attiva, summary giornata.
 */
fun main() {
    val t0 = "2026-12-19T15:20:00Z"
    val t1 = "2026-12-19T15:21:00Z"

    check(createPlan("id-x", "   ", t0, true) == null) { "nome vuoto deve essere rifiutato" }
    var plan = createPlan("plan-1", "  Forza A/B ", t0, makeActive = true)!!
    check(plan.name == "Forza A/B" && plan.isActive && plan.days.isEmpty() && plan.createdAt == t0) { "creazione: $plan" }

    check(addDay(plan, "  ", t1) == plan) { "giornata senza label rifiutata" }
    plan = addDay(plan, "Giorno A", t1)
    plan = addDay(plan, "Giorno B", t1)
    check(plan.days.map { it.position } == listOf(0, 1) && plan.updatedAt == t1) { "giornate: ${plan.days}" }

    check(addExercise(plan, 0, " ", 4, "8-10", 60.0, 90, t1) == plan) { "esercizio senza nome rifiutato" }
    check(addExercise(plan, 0, "Panca", 0, "8-10", 60.0, 90, t1) == plan) { "0 serie rifiutate" }
    check(addExercise(plan, 0, "Panca", 21, "8-10", 60.0, 90, t1) == plan) { "21 serie rifiutate" }
    check(addExercise(plan, 0, "Panca", 4, "8-10", -1.0, 90, t1) == plan) { "peso negativo rifiutato" }
    check(addExercise(plan, 9, "Panca", 4, "8-10", 60.0, 90, t1) == plan) { "giornata inesistente rifiutata" }

    plan = addExercise(plan, 0, "Panca piana", 4, "8-10", 60.0, 90, t1)
    plan = addExercise(plan, 0, "Squat", 3, "5", 80.0, 120, t1)
    plan = addExercise(plan, 1, "Stacco", 3, "5", 100.0, null, t1)
    val dayA = plan.days[0]
    check(dayA.exercises.map { it.position } == listOf(0, 1)) { "posizioni esercizi: ${dayA.exercises}" }
    check(daySummary(dayA) == "2 esercizi · 7 serie target") { "summary: ${daySummary(dayA)}" }
    check(dayA.exercises[0].targetReps == "8-10" && dayA.exercises[0].targetWeightKg == 60.0) { "target: ${dayA.exercises[0]}" }

    // Rimozione esercizio: posizioni rinumerate contigue
    val removed = removeExercise(plan, 0, 0, t1)
    check(removed.days[0].exercises.size == 1 && removed.days[0].exercises[0].exerciseName == "Squat"
        && removed.days[0].exercises[0].position == 0) { "rinumerazione esercizi: ${removed.days[0].exercises}" }
    check(removeExercise(plan, 0, 9, t1) == plan) { "rimozione inesistente invariata" }

    // Rimozione giornata: posizioni rinumerate, esercizi della giornata rimossa spariti
    val noDayA = removeDay(plan, 0, t1)
    check(noDayA.days.size == 1 && noDayA.days[0].label == "Giorno B" && noDayA.days[0].position == 0
        && noDayA.days[0].exercises.size == 1) { "rinumerazione giornate: ${noDayA.days}" }

    // Rename: vuoto rifiutato, valido aggiorna updatedAt
    check(renamePlan(plan, " ", t1) == plan) { "rename vuoto rifiutato" }
    check(renamePlan(plan, "Forza 2026", t1).name == "Forza 2026") { "rename" }

    // Singola attiva: activateOnly ritorna solo le cambiate
    val other = createPlan("plan-2", "Ipertrofia", t0, makeActive = true)!!
    val changed = activateOnly(listOf(plan, other), "plan-2", t1)
    check(changed.size == 1 && changed[0].id == "plan-1" && !changed[0].isActive) { "activateOnly: $changed" }
    check(activateOnly(listOf(plan, other.copy(isActive = false)), "plan-1", t1).isEmpty()) { "gia' unica attiva: nessuna scrittura" }
    check(activateOnly(listOf(plan), "id-sconosciuto", t1).isEmpty()) { "id sconosciuto: nessuna scrittura" }

    println("PlanEditCheck OK: creazione UUID/nome ripulito, rifiuti vuoti/serie 0-21/peso negativo, giornate+esercizi posizioni contigue, summary 2 esercizi · 7 serie, rimozioni rinumerate, singola attiva con sole schede cambiate")
}
