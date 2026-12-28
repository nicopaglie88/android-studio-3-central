import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.CardioProfileInput
import it.evoluzione.evo4.ui.seduta.presunteAtClosureFromTicks
import it.evoluzione.evo4.ui.sessioni.DetectionTick
import kotlin.math.abs

/**
 * Lotto 855 (E78 residuo — orchestratore puro di chiusura dai tick).
 * Test scritto PRIMA del codice.
 * - seduta CON esercizi (Pesi): via MET 845, tick ignorati anche se
 *   presenti (i Pesi MAI dalla FC);
 * - seduta SENZA esercizi (Cardio) + tick a 150 bpm per 60 min +
 *   profilo completo (38 anni, M, 169 cm) + peso 88,8: BMR Mifflin
 *   1759,25 calcolato dentro, risultato Keytel salvato (~930 kcal);
 * - profilo null / nessun tick / seduta non completata: invariata.
 */
private fun session(
    status: SessionStatus,
    exercises: List<SessionExerciseRecord>,
): WorkoutSessionRecord =
    WorkoutSessionRecord(
        id = "s-855", planId = null, planDayPosition = null, planDayLabel = null,
        sessionDate = "2026-12-28",
        startedAt = "2026-12-28T08:20:00Z",
        endedAt = "2026-12-28T09:20:00Z",
        status = status, notes = null,
        exercises = exercises,
    )

fun main() {
    val startSec = java.time.Instant.parse("2026-12-28T08:20:00Z").epochSecond
    val ticks = (0 until 120).map {
        DetectionTick(atSec = startSec + it * 30L, hrBpm = 150)
    }
    val profile = CardioProfileInput(ageYears = 38, male = true, heightCm = 169)

    // CARDIO: tick -> campioni -> serie -> Keytel, BMR Mifflin interno.
    val cardio = presunteAtClosureFromTicks(
        session(SessionStatus.COMPLETED, emptyList()), ticks, 88.8, profile)
    check(cardio.presunteKcal != null && abs(cardio.presunteKcal!! - 929.8) < 3.0) {
        "cardio kcal: ${cardio.presunteKcal}"
    }
    check(cardio.presunteTesto != null && cardio.presunteTesto!!.contains("Keytel")) {
        "cardio testo: ${cardio.presunteTesto}"
    }

    // PESI: esercizi presenti -> MET, tick ignorati (stesso esito 845:
    // dominante squat = MET 5,0 del metodo: 88,8 kg x 60 min = ~466 kcal,
    // testo MET non Keytel).
    val ex = SessionExerciseRecord(
        position = 0, exerciseName = "Hack squat", restSeconds = null, notes = null,
        sets = listOf(ExerciseSetRecord(0, 10, 260.0, true, null)))
    val pesi = presunteAtClosureFromTicks(
        session(SessionStatus.COMPLETED, listOf(ex)), ticks, 88.8, profile)
    check(pesi.presunteKcal != null && abs(pesi.presunteKcal!! - 466.2) < 3.0) {
        "pesi kcal: ${pesi.presunteKcal}"
    }
    check(pesi.presunteTesto != null && pesi.presunteTesto!!.contains("MET")) {
        "pesi testo: ${pesi.presunteTesto}"
    }

    // PROFILO ASSENTE: cardio invariata, mai BMR inventato.
    check(
        presunteAtClosureFromTicks(
            session(SessionStatus.COMPLETED, emptyList()), ticks, 88.8, null)
            .presunteKcal == null,
    ) { "profilo assente invariata" }

    // NESSUN TICK: invariata.
    check(
        presunteAtClosureFromTicks(
            session(SessionStatus.COMPLETED, emptyList()), emptyList(), 88.8, profile)
            .presunteKcal == null,
    ) { "senza tick invariata" }

    // NON COMPLETATA: invariata.
    check(
        presunteAtClosureFromTicks(
            session(SessionStatus.ACTIVE, emptyList()), ticks, 88.8, profile)
            .presunteKcal == null,
    ) { "attiva invariata" }

    println("SedutaPresunteClosureTicksE78Check OK")
}
