import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Lotto 978 (scheda n. 36, metodo N — test PRIMA della correzione).
 * Difetto dal campo (Nicola, in seduta): la riga «Ultima volta» mostra
 * sempre peso/reps della PRIMA serie della volta precedente; alla
 * spunta della serie corrente deve passare alla serie SUCCESSIVA
 * della volta precedente. Causa alla fonte: GymSessionLogic
 * .lastTimeText selezionava sempre la prima serie precedente con
 * valori, senza indice; buildSeduta non passava il progresso.
 */
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

private fun session(id: String, date: String, status: SessionStatus, single: Boolean,
                    sets: List<ExerciseSetRecord>, name: String = "Panca piana") =
    WorkoutSessionRecord(
        id = id, planId = null, planDayPosition = null, planDayLabel = "Giorno A",
        sessionDate = date, startedAt = null, endedAt = null, status = status, notes = null,
        exercises = listOf(SessionExerciseRecord(
            position = 0, exerciseName = name, restSeconds = 90,
            notes = null, singleDumbbell = single, sets = sets)))

private fun set(pos: Int, reps: Int, kg: Double?, done: Boolean = true) =
    ExerciseSetRecord(pos, reps, kg, completed = done, rpe = null)

fun main() {
    // Volta precedente: 40x10, 42,5x8, 45x6 (tutte completate).
    val prev = session("prev", "2026-12-29", SessionStatus.COMPLETED, false, listOf(
        set(0, 10, 40.0), set(1, 8, 42.5), set(2, 6, 45.0)))

    // Selezione per indice: 0=prima, 1=seconda, 2=terza.
    check(GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 0) == "Ultima volta: 40 kg × 10") {
        "indice 0: ${GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 0)}" }
    check(GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 1) == "Ultima volta: 42,5 kg × 8") {
        "indice 1 (dopo la spunta della 1a): ${GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 1)}" }
    check(GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 2) == "Ultima volta: 45 kg × 6") {
        "indice 2: ${GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 2)}" }
    // Nessuna serie successiva: resta sull'ultima precedente (dichiarato in manifesto).
    check(GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 3) == "Ultima volta: 45 kg × 6") {
        "indice oltre: resta sull'ultima" }
    check(GymSessionLogic.lastTimeText("Panca piana", prev, setIndex = 99) == "Ultima volta: 45 kg × 6") {
        "indice molto oltre: resta sull'ultima" }
    // Chiamata storica senza indice: prima serie, invariata.
    check(GymSessionLogic.lastTimeText("Panca piana", prev) == "Ultima volta: 40 kg × 10") { "default invariato" }
    // Nessun precedente: testo storico invariato.
    check(GymSessionLogic.lastTimeText("Panca piana", null, setIndex = 1) == "Ultima volta: — (prima volta in EVO)") {
        "senza precedente" }
    check(GymSessionLogic.lastTimeText("Squat", prev, setIndex = 1) == "Ultima volta: — (prima volta in EVO)") {
        "esercizio assente la volta prima" }

    // Integrazione buildSeduta: il progresso della seduta corrente
    // guida l'indice (0 spunte -> 1a precedente; 1 spunta -> 2a; 2 -> 3a).
    fun current(doneCount: Int) = session("cur", "2026-12-30", SessionStatus.ACTIVE, false, listOf(
        set(0, 10, 40.0, done = doneCount > 0),
        set(1, 8, 42.5, done = doneCount > 1),
        set(2, 6, 45.0, done = doneCount > 2)))
    check(buildSeduta(current(0), prev).exercises[0].lastTimeText == "Ultima volta: 40 kg × 10") {
        "buildSeduta 0 spunte: ${buildSeduta(current(0), prev).exercises[0].lastTimeText}" }
    check(buildSeduta(current(1), prev).exercises[0].lastTimeText == "Ultima volta: 42,5 kg × 8") {
        "buildSeduta 1 spunta -> seconda serie precedente: ${buildSeduta(current(1), prev).exercises[0].lastTimeText}" }
    check(buildSeduta(current(2), prev).exercises[0].lastTimeText == "Ultima volta: 45 kg × 6") {
        "buildSeduta 2 spunte -> terza: ${buildSeduta(current(2), prev).exercises[0].lastTimeText}" }
    check(buildSeduta(current(3), prev).exercises[0].lastTimeText == "Ultima volta: 45 kg × 6") {
        "buildSeduta esercizio completato -> ultima precedente" }

    // Convenzione manubri (lotto 924) sulla serie SELEZIONATA: totale
    // precedente 32 letto come singolo = 16, reps della seconda serie.
    val prevCurl = session("prevC", "2026-12-29", SessionStatus.COMPLETED, false, listOf(
        set(0, 12, 32.0), set(1, 8, 32.0)), name = "Curl su panca inclinata")
    check(GymSessionLogic.lastTimeText("Curl su panca inclinata", prevCurl,
        currentSingleDumbbell = true, setIndex = 1) == "Ultima volta: 16 kg × 8") {
        "manubri 924 sulla seconda serie: ${GymSessionLogic.lastTimeText("Curl su panca inclinata", prevCurl, true, 1)}" }

    // Fratelli invariati (metodo K): «Prec.» elenca tutti i pesi;
    // previousWeightFor resta indicizzato per posizione.
    check(previousLine("Panca piana", prev, current(0)) == "Prec. 29/12: 40 · 42,5 · 45 kg") {
        "Prec. invariata: ${previousLine("Panca piana", prev, current(0))}" }
    check(previousWeightFor("Panca piana", 1, prev, current(0)) == 42.5) { "previousWeightFor pos 1" }
    check(previousWeightFor("Panca piana", 0, prev, current(0)) == 40.0) { "previousWeightFor pos 0" }

    println("UltimaVolta978 OK: Ultima volta avanza con le spunte (1a->1a, spunta->2a, oltre->ultima), 924 e fratelli invariati")
}
