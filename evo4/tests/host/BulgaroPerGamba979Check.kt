import it.evoluzione.evo4.data.model.ExerciseSetRecord
import it.evoluzione.evo4.data.model.SessionExerciseRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.data.model.defaultPerLeg
import it.evoluzione.evo4.data.model.defaultSingleDumbbell
import it.evoluzione.evo4.ui.seduta.buildSeduta
import it.evoluzione.evo4.ui.seduta.dumbbellMarkVisible
import it.evoluzione.evo4.ui.seduta.legMarkVisible

/**
 * Lotto 979 (scheda n. 35, fronte E118): «Squat bulgaro» — il peso
 * inserito e' inteso PER GAMBA e in seduta compare l'icona «una gamba»
 * (analoga al marcatore manubrio della scheda n. 9, ma distinta).
 * Semantica dichiarata in manifesto: il flag e' semantico/visivo —
 * il volume NON raddoppia (x1, invariato) e il dato salvato non cambia.
 */
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    // Regola per nome: sede unica defaultPerLeg.
    check(defaultPerLeg("Squat bulgaro")) { "Squat bulgaro per-gamba" }
    check(defaultPerLeg("Squat Bulgaro multipower")) { "variante con 'bulgaro' nel nome" }
    check(defaultPerLeg("BULGARO")) { "case-insensitive" }
    check(!defaultPerLeg("Panca piana con manubri")) { "Panca piana con manubri NON per-gamba" }
    check(!defaultPerLeg("Curl su panca inclinata")) { "Curl su panca inclinata NON per-gamba" }
    check(!defaultPerLeg("Squat")) { "Squat normale NON per-gamba" }
    check(!defaultPerLeg("Squat normale")) { "Squat normale (testo) NON per-gamba" }

    // Integrazione buildSeduta: blocco bulgaro perLeg, Curl no.
    fun ex(name: String, kg: Double = 20.0, done: Boolean = true) = SessionExerciseRecord(
        0, name, null, null,
        sets = listOf(ExerciseSetRecord(0, 10, kg, done, null)))
    val session = WorkoutSessionRecord(
        id = "s979", planId = null, planDayPosition = null, planDayLabel = "Gambe",
        sessionDate = "2026-12-30", startedAt = "2026-12-30T06:00:00Z",
        endedAt = null, status = SessionStatus.ACTIVE, notes = null,
        exercises = listOf(
            ex("Squat bulgaro"),
            ex("Curl su panca inclinata")))
    val state = buildSeduta(session)
    val bulgaro = state.exercises.first { it.name.contains("bulgaro", ignoreCase = true) }
    val curl = state.exercises.first { it.name.contains("Curl") }
    check(bulgaro.perLeg && legMarkVisible(bulgaro)) { "marcatore gamba visibile sul bulgaro" }
    check(!curl.perLeg && !legMarkVisible(curl)) { "nessun marcatore gamba sul Curl" }

    // Marcatori distinti e mutuamente esclusivi sul bulgaro: il
    // marcatore MANUBRIO resta assente (check 905 invariato), quello
    // GAMBA e' presente; il flag manubri resta false (multipower).
    check(!bulgaro.singleDumbbell && !dumbbellMarkVisible(bulgaro)) { "nessun marcatore manubrio sul bulgaro" }
    check(!defaultSingleDumbbell("Squat bulgaro")) { "defaultSingleDumbbell bulgaro resta false" }

    // Volume INVARIATO (dichiarato): serie 10 rip x 20 kg completata
    // = 200, NON 400 — a differenza dei due manubri nessuna x2.
    val bulgaroEx = session.exercises.first { it.exerciseName.contains("bulgaro", ignoreCase = true) }
    check(bulgaroEx.volumeKg == 200.0) { "volume bulgaro invariato 200, era ${bulgaroEx.volumeKg}" }
    check(!bulgaroEx.singleDumbbell) { "singleDumbbell resta false sul bulgaro" }
    check(session.totalVolumeKg == 400.0) { "volume totale seduta invariato (200+200)" }

    println("BulgaroPerGamba979 OK: per-gamba solo sul bulgaro, marcatore gamba distinto, volume x1 invariato")
}
