import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.seduta.*
import java.io.File

/** Lotto 608: Seduta palestra (mockup 15 approvato) + G4/G5. */
fun main() {
    val plan = WorkoutPlanRecord(
        id = "p1", name = "nuova", notes = null, isActive = true,
        createdAt = "2026-12-20T08:00:00Z", updatedAt = "2026-12-20T08:00:00Z",
        days = listOf(PlanDayRecord(0, "Venerdì - parte superiore b", listOf(
            PlanExerciseRecord(0, "Rematore con petto in appoggio", 3, "8-12", null, 150, null),
            PlanExerciseRecord(1, "Panca piana con manubri", 3, "6-10", null, 150, null)))),
    )
    // Seduta precedente completata: Rematore 40 kg x 10/10/8.
    var prev = WorkoutSessionRecord.fromPlanDay("s-prev", plan, plan.days[0], "2026-12-22", "2026-12-22T08:00:00Z")
    prev = prev.copy(status = SessionStatus.COMPLETED, endedAt = "2026-12-22T09:00:00Z",
        exercises = prev.exercises.map { ex ->
            if (ex.position == 0) ex.copy(sets = ex.sets.mapIndexed { i, s ->
                s.copy(completed = true, weightKg = 40.0, reps = if (i < 2) 10 else 8) })
            else ex.copy(sets = ex.sets.map { it.copy(weightKg = null, reps = null) })
        })
    // Seduta corrente SENZA valori (libera dai target): il precarico deve
    // riempire dal precedente, mai inventare per l'esercizio senza storia.
    var cur = WorkoutSessionRecord.fromPlanDay("s-cur", plan, plan.days[0], "2026-12-25", "2026-12-25T08:00:00Z")
    cur = cur.copy(exercises = cur.exercises.map { ex ->
        ex.copy(sets = ex.sets.map { it.copy(weightKg = null, reps = null) }) })

    check(GymSessionLogic.fmtDateIT("2026-12-25") == "25 dicembre") { "data IT: ${GymSessionLogic.fmtDateIT("2026-12-25")}" }
    check(GymSessionLogic.fmtDateIT("bozza") == "bozza") { "data non ISO invariata" }

    val filled = prefillFromPrevious(cur, prev)
    val rem = filled.exercises[0]
    check(rem.sets.map { it.weightKg } == listOf(40.0, 40.0, 40.0)) { "precarico kg dal precedente: ${rem.sets.map { it.weightKg }}" }
    check(rem.sets.map { it.reps } == listOf(10, 10, 8)) { "precarico reps dal precedente: ${rem.sets.map { it.reps }}" }
    check(filled.exercises[1].sets.all { it.weightKg == null && it.reps == null }) { "nessun valore inventato senza storia" }
    check(prefillFromPrevious(filled, prev) == filled) { "precarico idempotente, mai sovrascrive" }

    // Stato con target dalla scheda: righe del mockup 15.
    val targets = mapOf("rematore con petto in appoggio" to "8-12", "panca piana con manubri" to "6-10")
    val st = buildSeduta(filled, prev, targets)
    check(st.header == "Venerdì - parte superiore b · 25 dicembre") { "header IT: ${st.header}" }
    check(st.exercises[0].targetText == "Target 3 × 8-12 · pausa 150s") { "target: ${st.exercises[0].targetText}" }
    check(st.exercises[0].lastTimeText == "Ultima volta: 40 kg × 10") { "ultima volta: ${st.exercises[0].lastTimeText}" }
    check(st.exercises[1].lastTimeText == "Ultima volta: — (prima volta in EVO)") { "prima volta onesta: ${st.exercises[1].lastTimeText}" }
    check(st.exercises[0].sets[0].weightKg == 40.0 && st.exercises[0].sets[0].reps == 10) { "riga serie con valori per stepper" }

    // Esercizio corrente: primo con serie aperte; dopo il completamento
    // totale del primo, passa al secondo.
    check(GymSessionLogic.currentExercisePosition(filled) == 0) { "corrente iniziale" }
    var doneFirst = filled
    for (i in 0..2) doneFirst = toggleSet(doneFirst, 0, i)
    check(GymSessionLogic.currentExercisePosition(doneFirst) == 1) { "corrente dopo primo esercizio" }
    check(GymSessionLogic.progressFraction(doneFirst) == 0.5f) { "frazione progresso: ${GymSessionLogic.progressFraction(doneFirst)}" }

    // Completamento serie -> la successiva vuota eredita kg/reps.
    var s2 = cur.copy(exercises = cur.exercises.map { ex ->
        if (ex.position == 0) ex.copy(sets = ex.sets.mapIndexed { i, s ->
            if (i == 0) s.copy(weightKg = 42.5, reps = 9) else s.copy(weightKg = null, reps = null) })
        else ex })
    s2 = toggleSet(s2, 0, 0)
    val filledNext = fillNextFromCompleted(s2, 0, 0)
    check(filledNext.exercises[0].sets[1].weightKg == 42.5 && filledNext.exercises[0].sets[1].reps == 9) {
        "eredita dalla serie completata: ${filledNext.exercises[0].sets[1]}" }

    // Stepper reps e testi pausa/tempo.
    check(quickAdjustReps(10, +1) == 11 && quickAdjustReps(10, -1) == 9) { "stepper reps ±1" }
    check(quickAdjustReps(0, -1) == 0 && quickAdjustReps(null, +1) == null) { "stepper reps limiti onesti" }
    check(GymSessionLogic.restText(150) == "Pausa 2:30" && GymSessionLogic.restText(5) == "Pausa 0:05") { "testo pausa" }
    check(GymSessionLogic.elapsedText(760) == "12:40" && GymSessionLogic.elapsedText(4360) == "1:12:40") { "testo tempo seduta" }
    check(GymSessionLogic.SET_OK_BUTTON_DP >= 46) { "pulsante ✓ grande" }
    check(GymSessionLogic.FOOTER_SAFE_PADDING_DP >= 100) { "margine sicuro fondo pagina (G5)" }

    // Schermata: struttura del mockup 15 nel sorgente.
    val src = File("app/src/main/java/it/evoluzione/evo4/ui/seduta/SedutaScreen.kt").readText()
    check(src.contains("A SEGUIRE") && src.contains("currentExercisePosition")) { "esercizio corrente + a seguire" }
    check(src.contains("LinearProgressIndicator") && src.contains("serie")) { "barra progresso con n/N serie" }
    check(src.contains("restText") && src.contains("+30s") && src.contains("Salta")) { "pausa con +30s e Salta" }
    check(src.contains("FOOTER_SAFE_PADDING_DP")) { "margine sicuro usato in schermata (G5)" }
    check(src.contains("SetRowCompact") && src.contains("onQuickReps")) { "righe serie compatte con stepper reps" }
    check(!src.contains("Applica kg")) { "vecchio percorso a 3 tocchi rimosso" }
    println("GymSession608Check OK")
}
