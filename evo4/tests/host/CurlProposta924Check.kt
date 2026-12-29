import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*

/**
 * Lotto 924 (A5/T6-40, dossier unico 2026-12-29; rilievo chat 6 sulla
 * 1118, sessione 20261229-1400-scheda23): in una seduta nuova il Curl
 * su panca inclinata veniva proposto a 32 kg invece di 16.
 *
 * Caso reale: la seduta precedente (mattina 2026-12-29) e' stata
 * registrata PRIMA della classificazione singolo-manubrio (lotto 905):
 * flag false, set 12x32 + 8x32 = peso TOTALE dei due manubri, volume
 * reale 640 kg. La seduta nuova ha il flag true (peso per manubrio):
 * ogni lettura del peso precedente deve convertirlo (32 -> 16),
 * altrimenti il volume raddoppia (640 -> 1.280).
 */
fun main() {
    fun session(id: String, date: String, status: SessionStatus, single: Boolean, kg: Double?) =
        WorkoutSessionRecord(
            id = id, planId = null, planDayPosition = null, planDayLabel = "Giorno A",
            sessionDate = date, startedAt = null, endedAt = null, status = status, notes = null,
            exercises = listOf(SessionExerciseRecord(
                position = 7, exerciseName = "Curl su panca inclinata", restSeconds = 90,
                notes = null, singleDumbbell = single,
                sets = listOf(
                    ExerciseSetRecord(0, 12, kg, completed = status == SessionStatus.COMPLETED, rpe = null),
                    ExerciseSetRecord(1, 8, kg, completed = status == SessionStatus.COMPLETED, rpe = null),
                ))),
        )

    val prev = session("prev", "2026-12-29", SessionStatus.COMPLETED, single = false, kg = 32.0)
    val cur = session("cur", "2026-12-30", SessionStatus.ACTIVE, single = true, kg = null)

    // Conversione pura: i quattro casi di convenzione.
    check(previousWeightInCurrentConvention(32.0, previousSingleDumbbell = false, currentSingleDumbbell = true) == 16.0) { "conv: totale->singolo dimezza" }
    check(previousWeightInCurrentConvention(16.0, previousSingleDumbbell = true, currentSingleDumbbell = false) == 32.0) { "conv: singolo->totale raddoppia" }
    check(previousWeightInCurrentConvention(32.0, previousSingleDumbbell = false, currentSingleDumbbell = false) == 32.0) { "conv: flag uguali (false) invariato" }
    check(previousWeightInCurrentConvention(32.0, previousSingleDumbbell = true, currentSingleDumbbell = true) == 32.0) { "conv: flag uguali (true) invariato" }

    // 1) Prefill della seduta nuova: propone 16, non 32.
    val filled = prefillFromPrevious(cur, prev)
    val weights = filled.exercises[0].sets.map { it.weightKg }
    check(weights == listOf(16.0, 16.0)) { "prefill T6-40: atteso [16.0, 16.0], trovato $weights" }
    check(filled.exercises[0].sets.map { it.reps } == listOf(12, 8)) { "prefill: reps precedenti invariati" }

    // Invariante volume: proposta confermata = volume reale precedente (640).
    val confirmed = filled.copy(exercises = filled.exercises.map { ex ->
        ex.copy(sets = ex.sets.map { it.copy(completed = true) })
    })
    check(confirmed.totalVolumeKg == 640.0) { "volume proposta: atteso 640, trovato ${confirmed.totalVolumeKg}" }
    check(prev.totalVolumeKg == 640.0) { "volume precedente (suo flag): 640, trovato ${prev.totalVolumeKg}" }

    // 2) «Ultima volta» nella convenzione corrente: 16 kg, non 32.
    check(GymSessionLogic.lastTimeText("Curl su panca inclinata", prev, currentSingleDumbbell = true) ==
        "Ultima volta: 16 kg × 12") { "lastTimeText T6-40: ${GymSessionLogic.lastTimeText("Curl su panca inclinata", prev, true)}" }
    // Senza flag corrente dichiarato (chiamata storica): lettura grezza invariata.
    check(GymSessionLogic.lastTimeText("Curl su panca inclinata", prev) ==
        "Ultima volta: 32 kg × 12") { "lastTimeText default: invariata" }

    // 3) Riga «Prec.» e peso rapido, con la seduta corrente passata.
    check(previousLine("Curl su panca inclinata", prev, cur) == "Prec. 29/12: 16 · 16 kg") {
        "previousLine T6-40: ${previousLine("Curl su panca inclinata", prev, cur)}" }
    check(previousWeightFor("Curl su panca inclinata", 1, prev, cur) == 16.0) { "previousWeightFor T6-40" }
    check(previousLine("Curl su panca inclinata", prev) == "Prec. 29/12: 32 · 32 kg") {
        "previousLine default: invariata" }

    // 4) buildSeduta: la vista della seduta nuova porta i testi convertiti.
    val state = buildSeduta(cur, prev)
    check(state.exercises[0].lastTimeText == "Ultima volta: 16 kg × 12") {
        "buildSeduta lastTimeText: ${state.exercises[0].lastTimeText}" }
    check(state.exercises[0].previousText == "Prec. 29/12: 16 · 16 kg") {
        "buildSeduta previousText: ${state.exercises[0].previousText}" }

    // 5) Controllo inverso: precedente gia' per-manubrio, corrente senza flag.
    val prevSingle = session("prev2", "2026-12-29", SessionStatus.COMPLETED, single = true, kg = 16.0)
    val curTotal = session("cur2", "2026-12-30", SessionStatus.ACTIVE, single = false, kg = null)
    val filled2 = prefillFromPrevious(curTotal, prevSingle)
    check(filled2.exercises[0].sets.map { it.weightKg } == listOf(32.0, 32.0)) {
        "prefill inverso: atteso [32.0, 32.0], trovato ${filled2.exercises[0].sets.map { it.weightKg }}" }

    println("CurlProposta924Check OK: proposta precedente convertita nella convenzione corrente (32 totale -> 16 per manubrio; volume invariante 640 kg)")
}
