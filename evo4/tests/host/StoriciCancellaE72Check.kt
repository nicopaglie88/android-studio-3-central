// Lotto 811 (E72, specifica di Nicola 2026-12-28 06:25): le righe
// Allenamenti in Storici portano id seduta e flag cancellabile (tap
// prolungato + conferma in UI); durata visibile da startedAt/endedAt
// (T6-23). Misure e Pasti NON sono cancellabili da qui.
// Test scritto PRIMA della correzione.
import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.storici.*

fun main() {
    val session = WorkoutSessionRecord(
        "sess-1", null, null, "Lunedì - gambe a", "2026-12-28",
        "2026-12-28T07:00:00Z", "2026-12-28T08:05:00Z", SessionStatus.COMPLETED, null,
        listOf(SessionExerciseRecord(0, "Hack squat", null, null,
            listOf(ExerciseSetRecord(0, 8, 100.0, true, null)))))
    val noTimes = WorkoutSessionRecord(
        "sess-2", null, null, "Seduta libera", "2026-12-27",
        null, null, SessionStatus.COMPLETED, null, emptyList())
    val state = buildStorici(emptyList(), emptyMap(), listOf(session, noTimes))
    val all = state.sections[2].rows
    check(all.size == 2) { "righe allenamenti: $all" }
    val first = all.first { it.id == "sess-1" }
    check(first.deletable) { "riga seduta cancellabile" }
    check(first.note!!.contains("durata 1 h 05 min")) { "durata in nota: ${first.note}" }
    val second = all.first { it.id == "sess-2" }
    check(second.deletable && !second.note!!.contains("durata")) { "senza orari niente durata inventata: ${second.note}" }
    check(state.sections[0].rows.all { !it.deletable && it.id == null }) { "misure non cancellabili" }
    check(state.sections[1].rows.all { !it.deletable && it.id == null }) { "pasti non cancellabili" }
    check(sessionDurationText("2026-12-28T07:00:00Z", "2026-12-28T07:45:00Z") == "durata 45 min") {
        "durata sotto l'ora: ${sessionDurationText("2026-12-28T07:00:00Z", "2026-12-28T07:45:00Z")}" }
    check(sessionDurationText("ieri", "oggi") == null) { "orari non ISO: nessuna durata" }
    check(sessionDurationText("2026-12-28T08:00:00Z", "2026-12-28T07:00:00Z") == null) { "durata negativa: nessuna" }
    println("StoriciCancellaE72Check OK: righe seduta con id+cancellabile, durata onesta, altre sezioni intatte")
}
