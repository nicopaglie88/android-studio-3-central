import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*
import it.evoluzione.evo4.ui.sessioni.ManualControlState
import it.evoluzione.evo4.ui.sessioni.ManualSessionType
import it.evoluzione.evo4.ui.sessioni.liveSessionLines

/**
 * Lotto 822+823 (E75, specifiche di Nicola 2026-12-28 07:59-08:10 +
 * fuga T6-26): test di regressione scritti PRIMA della correzione.
 * - salta esercizio: nextExercisePosition avanza al prossimo aperto;
 * - cancella esercizio: removeExercise rimuove e persiste nel modello,
 *   seduta chiusa invariata;
 * - verde eseguiti: ExerciseBlock.done solo con tutte le serie fatte;
 * - riepilogo/analisi: sessionAnalysisLines con durata, serie, volume
 *   totale e per esercizio, solo dati veri (niente kcal inventate);
 * - stato attivo chiaro: liveSessionLines dice come terminare.
 */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "11111111-2222-3333-4444-555555555555",
        name = "Forza A/B", notes = null, isActive = true,
        createdAt = "2026-12-19T08:00:00Z", updatedAt = "2026-12-19T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Giorno A", listOf(
            PlanExerciseRecord(0, "Panca piana", 4, "8-10", 60.0, 90, null),
            PlanExerciseRecord(1, "Squat", 3, "5", 80.0, 120, null)))),
    )
    var s = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-19", "2026-12-19T10:00:00Z")

    // SALTA: dal corrente (0, aperto) il prossimo aperto e' 1; da 1 si torna a 0.
    check(GymSessionLogic.nextExercisePosition(s, 0) == 1) { "salta da 0: ${GymSessionLogic.nextExercisePosition(s, 0)}" }
    check(GymSessionLogic.nextExercisePosition(s, 1) == 0) { "salta da 1 (wrap): ${GymSessionLogic.nextExercisePosition(s, 1)}" }

    // Completa tutta la Panca: done solo su Panca; salta da 0 -> null (resta solo Squat aperto, diverso da 0 -> 1)
    s = toggleSet(s, 0, 0); s = toggleSet(s, 0, 1); s = toggleSet(s, 0, 2); s = toggleSet(s, 0, 3)
    val st = buildSeduta(s)
    check(st.exercises[0].done) { "panca deve essere done: ${st.exercises[0]}" }
    check(!st.exercises[1].done) { "squat non done" }
    check(GymSessionLogic.nextExercisePosition(s, 0) == 1) { "salta da esercizio done -> 1" }
    check(GymSessionLogic.currentExercisePosition(s) == 1) { "corrente dopo done = squat" }

    // CANCELLA esercizio: Squat rimosso, restano 4 serie di Panca; id invariato.
    val removed = removeExercise(s, 1)
    check(removed.exercises.size == 1 && removed.exercises[0].exerciseName == "Panca piana") { "remove: ${removed.exercises}" }
    check(removed.totalSets == 4 && removed.completedSets == 4) { "totali dopo remove: ${removed.totalSets}/${removed.completedSets}" }
    check(removeExercise(s, 99) == s) { "remove posizione assente = invariata" }

    // ANALISI: 2 serie Panca (60x8 = 480 l'una) + 1 Squat (80x5 = 400).
    var a = WorkoutSessionRecord.fromPlanDay(
        "aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee", plan, plan.days[0], "2026-12-19", "2026-12-19T10:00:00Z")
    a = toggleSet(a, 0, 0); a = toggleSet(a, 0, 1); a = toggleSet(a, 1, 0)
    a = closeSession(a, "2026-12-19T11:30:00Z")
    val lines = sessionAnalysisLines(a)
    check(lines.any { it == "Durata 1 h 30 min" }) { "durata analisi: $lines" }
    check(lines.any { it == "Serie completate: 3/7" }) { "serie analisi: $lines" }
    check(lines.any { it == "Volume totale: 1.360 kg" }) { "volume analisi: $lines" }
    check(lines.any { it == "Panca piana: 2/4 serie · volume 960 kg" }) { "riga panca: $lines" }
    check(lines.any { it == "Squat: 1/3 serie · volume 400 kg" }) { "riga squat: $lines" }
    check(lines.none { it.contains("kcal", ignoreCase = true) }) { "kcal mai inventate: $lines" }
    // Lotto 831 (E78): CON peso corporeo (88,8 kg) e durata vera (90 min)
    // compaiono le presunte MET dichiarate e la densita di sforzo;
    // volume 1.360 kg, dominanti pesanti 400/1.360 <50% -> MET 3,5:
    // 3,5*3,5*88,8/200*90 = 489,5 -> ~490 kcal presunte +/-30%.
    val linesW = sessionAnalysisLines(a, bodyWeightKg = 88.8)
    check(linesW.any { it.contains("presunte ±30%") && it.contains("~490 kcal") }) { "presunte MET: $linesW" }
    check(linesW.any { it.contains("densità") && it.contains("kg/min") }) { "densita sforzo: $linesW" }
    check(linesW.none { it.contains("bruciate", ignoreCase = true) }) { "mai bruciate: $linesW" }
    // Seduta chiusa: removeExercise NON deve modificarla.
    check(removeExercise(a, 0) == a) { "chiusa immutabile a removeExercise" }

    // STATO ATTIVO CHIARO: le righe live dicono tipo, avvio, durata e COME terminarla.
    val live = liveSessionLines(
        ManualControlState(activeType = ManualSessionType.CARDIO, activeStartSec = 25_200L), 28_800L)
    check(live.size == 3) { "live lines: $live" }
    check(live[2] == "Tocca il quadrato CARDIO per terminarla") { "riga stop: $live" }

    println("AllenamentoSeduteE75Check OK")
}
