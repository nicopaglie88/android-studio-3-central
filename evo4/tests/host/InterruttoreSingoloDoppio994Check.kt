import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.model.defaultPerLeg
import it.evoluzione.evo4.data.model.defaultSingleDumbbell
import it.evoluzione.evo4.ui.scheda.addDay
import it.evoluzione.evo4.ui.scheda.addExercise
import it.evoluzione.evo4.ui.scheda.createPlan
import it.evoluzione.evo4.ui.scheda.perSideLabel
import it.evoluzione.evo4.ui.scheda.setExercisePerSide

/**
 * Lotto 994 (scheda n. 39): interruttore singolo/doppio per esercizio
 * nella scheda allenamento. ON = peso inserito per lato, volume x2
 * (manubri, per gamba, cavo a un braccio); OFF = peso unico x1.
 * L'impostazione vive nel record della scheda (persistenza esistente
 * del flag singleDumbbell) e si eredita in seduta via fromPlanDay.
 * Scostamento dichiarato in manifesto: il bulgaro NON e' preimpostato
 * x2 (semantica scheda 35/lotto 979: volume x1, marcatore per-gamba).
 */
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

private fun basePlan(): WorkoutPlanRecord {
    var plan = createPlan("p994", "Scheda 994", "2026-12-31T10:00:00Z", true)!!
    plan = addDay(plan, "Giorno A", "2026-12-31T10:01:00Z")
    plan = addExercise(plan, 0, "Squat con bilanciere", 4, "5", 100.0, 120, "2026-12-31T10:02:00Z")
    plan = addExercise(plan, 0, "Panca piana con manubri", 3, "8-10", 24.0, 90, "2026-12-31T10:03:00Z")
    plan = addExercise(plan, 0, "Cavo singolo al petto", 3, "12", 15.0, 60, "2026-12-31T10:04:00Z")
    plan = addExercise(plan, 0, "Squat bulgaro", 3, "8", 20.0, 90, "2026-12-31T10:05:00Z")
    return plan
}

fun main() {
    val plan = basePlan()
    val ex = plan.days[0].exercises
    check(ex.size == 4) { "4 esercizi attesi, erano ${ex.size}" }

    // Default dai tipi noti (vigenti): bilanciere OFF, manubri ON,
    // cavo singolo OFF finche' Nicola non lo dichiara, bulgaro OFF
    // sul x2 (scheda 35: volume x1) ma per-gamba riconosciuto.
    check(!ex[0].singleDumbbell) { "bilanciere deve partire OFF (x1)" }
    check(ex[1].singleDumbbell) { "panca piana con manubri deve partire ON (x2 vigente)" }
    check(!ex[2].singleDumbbell) { "cavo singolo parte OFF: lo dichiara l'interruttore" }
    check(!ex[3].singleDumbbell && !defaultSingleDumbbell("Squat bulgaro")) {
        "bulgaro NON preimpostato x2 (regressione scheda 35)" }
    check(defaultPerLeg("Squat bulgaro")) { "bulgaro resta per-gamba (marcatore scheda 35)" }

    // Toggle ON sul cavo singolo: flag salvato nel record scheda,
    // updatedAt aggiornato, gli altri esercizi invariati.
    val on = setExercisePerSide(plan, 0, 2, true, "2026-12-31T11:00:00Z")
    check(on.days[0].exercises[2].singleDumbbell) { "toggle ON deve salvare il flag nella scheda" }
    check(on.updatedAt == "2026-12-31T11:00:00Z") { "toggle deve aggiornare updatedAt" }
    check(!on.days[0].exercises[0].singleDumbbell && on.days[0].exercises[1].singleDumbbell) {
        "toggle su un esercizio non deve toccare gli altri" }

    // Eredita' in seduta: fromPlanDay porta il flag e il volume
    // conta il doppio SOLO per l'esercizio ON (15 kg x 12 rip x 3
    // serie completate in target: volume atteso cavo = 15*12*3*2).
    val day = on.days[0]
    val session = WorkoutSessionRecord.fromPlanDay("s994", on, day, "2026-12-31", "2026-12-31T11:05:00Z")
    val cavo = session.exercises.first { it.exerciseName.contains("Cavo") }
    check(cavo.singleDumbbell) { "la seduta deve ereditare il flag ON dalla scheda" }
    val cavoDone = cavo.copy(sets = cavo.sets.map { it.copy(completed = true) })
    check(cavoDone.volumeKg == 15.0 * 12 * 3 * 2) { "volume cavo ON deve essere x2, era ${cavoDone.volumeKg}" }
    val squat = session.exercises.first { it.exerciseName.contains("bilanciere") }
    val squatDone = squat.copy(sets = squat.sets.map { it.copy(completed = true) })
    check(squatDone.volumeKg == 100.0 * 5 * 4) { "volume bilanciere OFF deve restare x1, era ${squatDone.volumeKg}" }

    // Toggle OFF sui manubri: torna x1 (nessun raddoppio residuo).
    val off = setExercisePerSide(plan, 0, 1, false, "2026-12-31T11:10:00Z")
    check(!off.days[0].exercises[1].singleDumbbell) { "toggle OFF deve spegnere il flag" }

    // No-op: stesso valore o posizioni assenti = record invariato
    // (nessuna scrittura, updatedAt fermo).
    check(setExercisePerSide(plan, 0, 1, true, "2026-12-31T11:20:00Z") == plan) {
        "toggle allo stesso valore deve essere no-op" }
    check(setExercisePerSide(plan, 9, 0, true, "2026-12-31T11:20:00Z") == plan) {
        "giornata assente deve essere no-op" }
    check(setExercisePerSide(plan, 0, 9, true, "2026-12-31T11:20:00Z") == plan) {
        "esercizio assente deve essere no-op" }

    // Descrizione breve su una riga (dossier scheda 39).
    check(perSideLabel(ex[1]) == "Peso per lato · volume ×2") { "label ON errata: ${perSideLabel(ex[1])}" }
    check(perSideLabel(ex[0]) == "Peso unico · volume ×1") { "label OFF errata: ${perSideLabel(ex[0])}" }

    // Regressione bulgaro (lotto 979): volume x1 anche in seduta.
    val bulgaro = session.exercises.first { it.exerciseName.contains("bulgaro", ignoreCase = true) }
    val bulgaroDone = bulgaro.copy(sets = bulgaro.sets.map { it.copy(completed = true) })
    check(bulgaroDone.volumeKg == 20.0 * 8 * 3) { "volume bulgaro deve restare x1, era ${bulgaroDone.volumeKg}" }

    println("InterruttoreSingoloDoppio994 OK: default noti, toggle persistente nella scheda, volume x2/x1 coerente, bulgaro x1 invariato")
}
