import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.buildSeduta
import it.evoluzione.evo4.ui.seduta.fillNextFromCompleted

/**
 * Lotto 982 (E120/T6-47, ricollaudo chat 6 sulla 1182) — test di
 * regressione scritto PRIMA della correzione (metodo N).
 * Caso del campo: Stacco rumeno con storico 100/120/140 — dopo la
 * spunta della serie 1 (100 kg) la serie 2 pre-compilata dallo storico
 * (120 kg) veniva sovrascritta a 100 kg dal fillNextFromCompleted del
 * lotto 890. Semantica dichiarata nel manifesto 982: il pre-riempimento
 * storico per-serie VINCE sulla riproposizione; la riproposizione
 * scheda n. 10 resta per le serie senza storico proprio.
 */
private fun set(pos: Int, reps: Int?, kg: Double?, done: Boolean) =
    ExerciseSetRecord(pos, reps, kg, done, null)

private fun session(ex: SessionExerciseRecord, id: String = "cur") =
    WorkoutSessionRecord(
        id = id, planId = null, planDayPosition = null, planDayLabel = "Gambe",
        sessionDate = "2026-12-30", startedAt = "2026-12-30T06:00:00Z",
        endedAt = null, status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(ex),
    )

fun main() {
    // --- Caso del campo: storico per-serie 100/120/140 ---
    val previous = session(
        SessionExerciseRecord(
            0, "Stacco rumeno", null, null,
            sets = listOf(set(0, 6, 100.0, true), set(1, 7, 120.0, true), set(2, 5, 140.0, true)),
        ), id = "prev",
    )
    // Seduta corrente dopo prefillFromPrevious + spunta della serie 1.
    val current = session(
        SessionExerciseRecord(
            0, "Stacco rumeno", null, null,
            sets = listOf(set(0, 6, 100.0, true), set(1, 7, 120.0, false), set(2, 5, 140.0, false)),
        ),
    )
    val filled = fillNextFromCompleted(current, 0, 0, previous)
    val f = filled.exercises[0].sets
    check(f[1].weightKg == 120.0) { "T6-47: serie 2 storica 120 kg sovrascritta: ${f[1].weightKg}" }
    check(f[1].reps == 7) { "T6-47: reps storiche serie 2 conservate: ${f[1].reps}" }
    check(f[2].weightKg == 140.0) { "serie 3 intatta: ${f[2].weightKg}" }
    // La serie protetta non e' marcata «proposta» (rossa).
    val rows = buildSeduta(filled).exercises[0].sets
    check(!rows[1].weightProposed) { "serie protetta dallo storico non deve risultare proposta" }

    // --- Senza storico (previous null): riproposizione 890 invariata ---
    val ex890 = SessionExerciseRecord(
        0, "Panca piana", null, null,
        sets = listOf(set(0, 8, 20.0, true), set(1, 8, 22.5, false), set(2, 8, 25.0, false)),
    )
    val filled890 = fillNextFromCompleted(session(ex890), 0, 0)
    check(filled890.exercises[0].sets[1].weightKg == 20.0) { "890 senza storico: riproposizione resta" }
    check(filled890.exercises[0].sets[2].weightKg == 25.0) { "890: oltre la prima aperta intatta" }

    // --- Storico presente ma esercizio diverso: riproposizione resta ---
    val otherPrev = session(
        SessionExerciseRecord(
            0, "Squat", null, null,
            sets = listOf(set(0, 8, 20.0, true), set(1, 8, 22.5, true)),
        ), id = "prev2",
    )
    val filledOther = fillNextFromCompleted(session(ex890), 0, 0, otherPrev)
    check(filledOther.exercises[0].sets[1].weightKg == 20.0) { "storico di altro esercizio: riproposizione resta" }

    // --- Valore manuale diverso dallo storico: riproposizione resta ---
    val manual = session(
        SessionExerciseRecord(
            0, "Stacco rumeno", null, null,
            sets = listOf(set(0, 6, 100.0, true), set(1, 7, 115.0, false), set(2, 5, 140.0, false)),
        ),
    )
    val filledManual = fillNextFromCompleted(manual, 0, 0, previous)
    check(filledManual.exercises[0].sets[1].weightKg == 100.0) {
        "valore diverso dallo storico (manuale/target): riproposizione 890, ottenuto ${filledManual.exercises[0].sets[1].weightKg}"
    }

    // --- Successiva vuota: eredita kg+reps anche con storico senza peso a quella posizione ---
    val prevNoWeight = session(
        SessionExerciseRecord(
            0, "Panca piana", null, null,
            sets = listOf(set(0, 8, 20.0, true), set(1, null, null, true)),
        ), id = "prev3",
    )
    val exEmpty = SessionExerciseRecord(
        0, "Panca piana", null, null,
        sets = listOf(set(0, 8, 20.0, true), set(1, null, null, false)),
    )
    val filledEmpty = fillNextFromCompleted(session(exEmpty), 0, 0, prevNoWeight)
    check(filledEmpty.exercises[0].sets[1].weightKg == 20.0 && filledEmpty.exercises[0].sets[1].reps == 8) {
        "successiva vuota eredita kg+reps"
    }

    // --- Conversione manubri 924 sullo storico ---
    // Storico senza flag: serie 2 totale 240 kg; seduta corrente col
    // flag singolo manubrio: storico atteso 120 kg (singolo).
    val prevTotal = session(
        SessionExerciseRecord(
            0, "Panca piana con manubri", null, null,
            sets = listOf(set(0, 8, 100.0, true), set(1, 8, 240.0, true)),
            singleDumbbell = false,
        ), id = "prev4",
    )
    val curSingle = session(
        SessionExerciseRecord(
            0, "Panca piana con manubri", null, null,
            sets = listOf(set(0, 8, 50.0, true), set(1, 8, 120.0, false)),
            singleDumbbell = true,
        ),
    )
    val filledConv = fillNextFromCompleted(curSingle, 0, 0, prevTotal)
    check(filledConv.exercises[0].sets[1].weightKg == 120.0) {
        "storico convertito (240 totale -> 120 singolo) protetto: ${filledConv.exercises[0].sets[1].weightKg}"
    }

    println("PrefillStorico982Check OK")
}
