import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.seduta.buildSeduta
import it.evoluzione.evo4.ui.seduta.dumbbellMarkVisible

/** Lotto 905 (E83, disposizione 2026-12-29 11:36): il marcatore
 *  manubrio in seduta segue il flag «singolo manubrio» del blocco —
 *  visibile solo sugli esercizi col flag, assente altrove. */
fun main() {
    fun ex(name: String, flag: Boolean) = SessionExerciseRecord(
        0, name, null, null,
        sets = listOf(ExerciseSetRecord(0, 10, 10.0, false, null)),
        singleDumbbell = flag)
    val session = WorkoutSessionRecord(
        id = "s905", planId = null, planDayPosition = null, planDayLabel = "Upper",
        sessionDate = "2026-12-29", startedAt = "2026-12-29T06:00:00Z",
        endedAt = null, status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(ex("Curl su panca inclinata", true), ex("Squat bulgaro", false)))
    val state = buildSeduta(session)
    val curl = state.exercises.first { it.name.contains("Curl") }
    val bulgaro = state.exercises.first { it.name.contains("Squat") }
    check(curl.singleDumbbell && dumbbellMarkVisible(curl)) { "marcatore visibile sul Curl col flag" }
    check(!bulgaro.singleDumbbell && !dumbbellMarkVisible(bulgaro)) { "nessun marcatore sul bulgaro" }
    println("SedutaIcona905Check OK: marcatore solo col flag attivo")
}
