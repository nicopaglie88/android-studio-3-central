import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.model.defaultSingleDumbbell
import it.evoluzione.evo4.ui.pianificazione.ExerciseLoad
import it.evoluzione.evo4.ui.pianificazione.parseExerciseLoads
import it.evoluzione.evo4.ui.pianificazione.serializeExerciseLoads
import it.evoluzione.evo4.ui.pianificazione.volumeLoadKg
import it.evoluzione.evo4.ui.scheda.addExercise
import it.evoluzione.evo4.ui.seduta.buildSeduta
import it.evoluzione.evo4.ui.seduta.fillNextFromCompleted
import it.evoluzione.evo4.ui.seduta.presuntePesiRicalcolate
import kotlin.math.abs

/**
 * Lotti 889+890 (schede n. 9 e n. 10, 2026-12-29) — test scritti sul
 * comportamento deciso dalla principale:
 * - 889: il peso salvato e' del SINGOLO manubrio; volume/densita' e
 *   volume pianificato contano il DOPPIO solo col flag; seme per nome
 *   solo sui 3 esercizi espliciti (Rematore e Curl esclusi); il testo
 *   derivato delle sedute chiuse si ricalcola dai set.
 * - 890: al ✓ il peso appena confermato e' riproposto sulla serie
 *   successiva aperta (anche se gia' valorizzata) ed e' marcato
 *   PROPOSTO (rosso in schermata) finche' non viene confermato.
 */
private fun set(pos: Int, reps: Int?, kg: Double?, done: Boolean) =
    ExerciseSetRecord(pos, reps, kg, done, null)

private fun session(ex: SessionExerciseRecord, status: SessionStatus = SessionStatus.ACTIVE) =
    WorkoutSessionRecord(
        id = "s1", planId = null, planDayPosition = null, planDayLabel = "Gambe",
        sessionDate = "2026-12-29", startedAt = "2026-12-29T06:00:00Z",
        endedAt = if (status == SessionStatus.COMPLETED) "2026-12-29T07:00:00Z" else null,
        status = status, notes = null, exercises = listOf(ex),
    )

fun main() {
    // --- 889: seme per nome (solo i 3 espliciti) ---
    check(defaultSingleDumbbell("Panca inclinata con manubri")) { "seme panca inclinata" }
    check(defaultSingleDumbbell("Panca piana con manubri")) { "seme panca piana" }
    check(defaultSingleDumbbell("Alzate laterali con manubri")) { "seme alzate laterali" }
    check(defaultSingleDumbbell("Panca inclinata manubri")) { "seme nome catalogo senza 'con'" }
    check(!defaultSingleDumbbell("Rematore manubrio")) { "rematore singolo escluso" }
    // Lotto 905 (E83): Nicola ha classificato (2026-12-29 11:40) —
    // Curl su panca inclinata = due manubri (flag attivo, anche senza
    // «manubr» nel nome); Squat bulgaro = multipower (nessun flag).
    check(defaultSingleDumbbell("Curl su panca inclinata")) { "curl inclinata = due manubri" }
    check(!defaultSingleDumbbell("Squat bulgaro")) { "bulgaro multipower: escluso" }
    check(!defaultSingleDumbbell("Hack squat")) { "bilanciere/macchina escluso" }

    // --- 889: volume seduta x2 col flag, peso salvato intatto ---
    val exFlag = SessionExerciseRecord(
        0, "Alzate laterali con manubri", null, null,
        sets = listOf(set(0, 10, 12.5, true), set(1, 10, 12.5, true), set(2, 10, 12.5, false)),
        singleDumbbell = true,
    )
    check(abs(exFlag.volumeKg - 500.0) < 1e-9) { "volume x2: ${exFlag.volumeKg}" }
    check(exFlag.sets[0].weightKg == 12.5) { "peso salvato mai raddoppiato" }
    val exNoFlag = exFlag.copy(singleDumbbell = false)
    check(abs(exNoFlag.volumeKg - 250.0) < 1e-9) { "volume senza flag: ${exNoFlag.volumeKg}" }
    check(abs(session(exFlag).totalVolumeKg - 500.0) < 1e-9) { "totale seduta x2" }

    // --- 889: fromPlanDay eredita il flag e applica il seme ---
    val plan = WorkoutPlanRecord(
        "p1", "Scheda", null, true, "2026-12-29T00:00:00Z", "2026-12-29T00:00:00Z",
        days = listOf(
            PlanDayRecord(
                0, "Push",
                listOf(
                    PlanExerciseRecord(0, "Panca piana con manubri", 3, "8-10", null, 90, null),
                    PlanExerciseRecord(1, "Rematore manubrio", 3, "10", null, 90, null, singleDumbbell = true),
                ),
            ),
        ),
    )
    val fromPlan = WorkoutSessionRecord.fromPlanDay("s9", plan, plan.days[0], "2026-12-29", null)
    check(fromPlan.exercises[0].singleDumbbell) { "fromPlanDay: seme per nome" }
    check(fromPlan.exercises[1].singleDumbbell) { "fromPlanDay: flag di scheda ereditato" }

    // --- 889: addExercise in scheda semina il flag ---
    val grown = addExercise(plan, 0, "Alzate laterali con manubri", 3, "12", null, 60, "2026-12-29T01:00:00Z")
    check(grown.days[0].exercises.last().singleDumbbell) { "addExercise semina il flag" }
    val grown2 = addExercise(plan, 0, "Leg press", 3, "10", null, 60, "2026-12-29T01:00:00Z")
    check(!grown2.days[0].exercises.last().singleDumbbell) { "addExercise: altri esercizi senza flag" }

    // --- 889: volume pianificato x2 e serializzazione tollerante ---
    val load = ExerciseLoad("Alzate laterali con manubri", 12.5, 3, 10, false, 0, singleDumbbell = true)
    check(abs(volumeLoadKg(load) - 750.0) < 1e-9) { "volumeLoadKg x2: ${volumeLoadKg(load)}" }
    check(abs(volumeLoadKg(load.copy(singleDumbbell = false)) - 375.0) < 1e-9) { "volumeLoadKg senza flag" }
    val roundTrip = parseExerciseLoads(serializeExerciseLoads(listOf(load)))
    check(roundTrip.size == 1 && roundTrip[0].singleDumbbell) { "serializzazione conserva il flag" }
    val legacy = parseExerciseLoads("Panca|60|4|8|1|0")
    check(legacy.size == 1 && !legacy[0].singleDumbbell) { "righe vecchie a 6 campi lette, flag spento" }

    // --- 889: ricalcolo testo derivato seduta chiusa ---
    // Seduta Pesi 60 min, 88,8 kg: volume senza flag 250 kg (densita'
    // bassa), col flag 500 kg. Il ricalcolo deve produrre il testo
    // dalla regola corrente e restare invariato fuori dalle guardie.
    val closed = session(exFlag, SessionStatus.COMPLETED)
        .copy(presunteKcal = 200.0, presunteTesto = "Calorie presunte (MET 02054 · 3,5): ~200 kcal · presunte ±30%")
    val recalced = presuntePesiRicalcolate(closed, 88.8)
    check(recalced.presunteTesto != null && recalced.presunteTesto!!.startsWith("Calorie presunte (MET")) {
        "ricalcolo produce testo MET: ${recalced.presunteTesto}"
    }
    check(presuntePesiRicalcolate(closed.copy(status = SessionStatus.ACTIVE), 88.8) == closed.copy(status = SessionStatus.ACTIVE)) {
        "ricalcolo: seduta non chiusa invariata"
    }
    check(presuntePesiRicalcolate(closed, null) == closed) { "ricalcolo: senza peso invariata" }

    // --- 890: fillNext ripropone il peso confermato sulla successiva ---
    val ex = SessionExerciseRecord(
        0, "Panca piana", null, null,
        sets = listOf(set(0, 8, 20.0, true), set(1, 8, 22.5, false), set(2, 8, 25.0, false)),
    )
    val filled = fillNextFromCompleted(session(ex), 0, 0)
    val fSets = filled.exercises[0].sets
    check(fSets[1].weightKg == 20.0) { "successiva riproposta col peso confermato: ${fSets[1].weightKg}" }
    check(fSets[2].weightKg == 25.0) { "serie oltre la prima aperta intatta: ${fSets[2].weightKg}" }
    check(fSets[1].reps == 8) { "reps della successiva invariate" }
    // Serie successiva vuota: eredita kg e reps (comportamento precedente conservato).
    val exEmpty = SessionExerciseRecord(
        0, "Panca piana", null, null,
        sets = listOf(set(0, 8, 20.0, true), set(1, null, null, false)),
    )
    val filledEmpty = fillNextFromCompleted(session(exEmpty), 0, 0)
    check(filledEmpty.exercises[0].sets[1].weightKg == 20.0 && filledEmpty.exercises[0].sets[1].reps == 8) {
        "successiva vuota eredita kg+reps"
    }
    // Serie di partenza non completata: nessuna riproposizione.
    val exOpen = SessionExerciseRecord(
        0, "Panca piana", null, null,
        sets = listOf(set(0, 8, 20.0, false), set(1, 8, 22.5, false)),
    )
    check(fillNextFromCompleted(session(exOpen), 0, 0) == session(exOpen)) { "nessuna riproposizione senza conferma" }

    // --- 890: weightProposed in buildSeduta ---
    val st = buildSeduta(filled)
    val rows = st.exercises[0].sets
    check(!rows[0].weightProposed) { "serie confermata: colore naturale" }
    check(rows[1].weightProposed) { "serie riproposta: marcata proposta (rossa)" }
    check(!rows[2].weightProposed) { "serie con peso proprio diverso: non proposta" }
    // Predecessore non confermato: nessuna proposta (il precarico da
    // seduta precedente non diventa rosso).
    val stOpen = buildSeduta(session(exOpen))
    check(!stOpen.exercises[0].sets[1].weightProposed) { "predecessore aperto: non proposta" }
    // Stesso peso ma predecessore confermato su ALTRO esercizio: non conta.
    val two = WorkoutSessionRecord(
        id = "s2", planId = null, planDayPosition = null, planDayLabel = "Push",
        sessionDate = "2026-12-29", startedAt = null, endedAt = null,
        status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(
            SessionExerciseRecord(0, "A", null, null, sets = listOf(set(0, 8, 20.0, true))),
            SessionExerciseRecord(1, "B", null, null, sets = listOf(set(0, 8, 20.0, false))),
        ),
    )
    check(!buildSeduta(two).exercises[1].sets[0].weightProposed) { "proposta solo dentro lo stesso esercizio" }

    println("ManubriSeduta889890Check OK")
}
