import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.scheda.exerciseRowText
import it.evoluzione.evo4.ui.scheda.historyFor
import it.evoluzione.evo4.ui.scheda.historyLine

/** Lotto 536: riga esercizio con pausa + storico per esercizio dalle sedute completate. */
fun main() {
    // Riga completa: serie x reps, pausa, peso, note.
    val full = exerciseRowText(PlanExerciseRecord(0, "Panca piana", 4, "6-8", 80.0, 120, "lento"))
    check(full == "Panca piana — 4×6-8 · pausa 120s · 80 kg · lento") { "536: riga completa: $full" }
    // Senza pausa/peso/note: nessuna parte inventata.
    val bare = exerciseRowText(PlanExerciseRecord(0, "Croci", 3, null, null, null, null))
    check(bare == "Croci — 3×N/D") { "536: riga essenziale: $bare" }
    // Peso decimale in formato italiano.
    val dec = exerciseRowText(PlanExerciseRecord(0, "Curl", 3, "12", 17.5, 60, null))
    check(dec.contains("17,5 kg") && dec.contains("pausa 60s")) { "536: riga decimale: $dec" }

    fun session(id: String, date: String, status: SessionStatus, weight: Double?, reps: Int = 8): WorkoutSessionRecord =
        WorkoutSessionRecord(
            id = id, planId = "p1", planDayPosition = 0, planDayLabel = "Giorno A",
            sessionDate = date, startedAt = "${date}T07:00:00Z", endedAt = "${date}T08:00:00Z",
            status = status, notes = null,
            exercises = listOf(SessionExerciseRecord(0, "Panca piana", 120, null,
                listOf(ExerciseSetRecord(0, reps, weight, true, null),
                       ExerciseSetRecord(1, reps, weight, false, null)))),
        )

    val sessions = listOf(
        session("s1", "2026-12-18", SessionStatus.COMPLETED, 75.0),
        session("s2", "2026-12-22", SessionStatus.COMPLETED, 82.5),
        session("s3", "2026-12-24", SessionStatus.ACTIVE, 200.0), // non completata: esclusa
        session("s4", "2026-12-20", SessionStatus.DRAFT, 200.0),   // bozza: esclusa
    )
    val hist = historyFor("panca piana", sessions) // nome con maiuscole diverse: combacia
    check(hist.size == 2) { "536: storico solo completate: ${hist.size}" }
    check(hist[0].dateIso == "2026-12-22" && hist[0].bestWeightKg == 82.5 && hist[0].completedSets == 1) {
        "536: piu' recente prima, solo serie completate: ${hist[0]}" }
    check(hist[0].volumeKg == 8 * 82.5) { "536: volume solo completate: ${hist[0].volumeKg}" }
    val line = historyLine(hist[0])
    check(line == "22/12 · max 82,5 kg · 1 serie · vol 660 kg") { "536: riga storico: $line" }

    // Esercizio mai eseguito: storico vuoto (nulla da mostrare, nulla inventato).
    check(historyFor("Leg press", sessions).isEmpty()) { "536: mai eseguito -> vuoto" }
    check(historyFor("  ", sessions).isEmpty()) { "536: nome vuoto -> vuoto" }
    // Tetto alle voci.
    val many = (1..6).map { session("m$it", "2026-12-0$it", SessionStatus.COMPLETED, 50.0) }
    check(historyFor("Panca piana", many).size == 3) { "536: max 3 voci di default" }
    println("ExerciseHistory536Check OK")
}
