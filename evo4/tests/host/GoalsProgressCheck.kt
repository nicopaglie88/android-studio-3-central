import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Verifica host progresso obiettivi (passo 2026-12-19): gli EvoSettings
 * salvati in Impostazioni alimentano le righe Obiettivi della Home via
 * assembleHome. Fixture ancorata ai dati reali 2026-12-18 (passi 24110,
 * peso 82,4, 2 giorni allenamento in settimana).
 */
fun main() {
    val defaults = EvoSettings() // 10.000 passi, 3 allenamenti, peso non impostato

    // Passi reali sopra obiettivo: percentuale reale >100, mai tagliata.
    val p1 = buildGoalsProgress(defaults, stepsToday = 24110.0, weekWorkouts = 2, latestWeightKg = 82.4)
    check(p1.stepsPercent == 241 && p1.stepsReached) { "passi 24110/10000 = 241%: $p1" }
    check(p1.stepsLine.contains("24.110") && p1.stepsLine.contains("obiettivo raggiunto")) { "riga passi: ${p1.stepsLine}" }
    check(p1.workoutsLine.contains("2 su 3") && p1.workoutsReached == false) { "allenamenti 2/3: ${p1.workoutsLine}" }
    check(p1.weightLine == null && p1.lines.size == 2) { "peso non impostato = nessuna riga: $p1" }

    // Passi assenti: dichiarato non disponibile, mai 0%.
    val p2 = buildGoalsProgress(defaults, stepsToday = null, weekWorkouts = 0, latestWeightKg = null)
    check(p2.stepsPercent == null && !p2.stepsReached && p2.stepsLine.contains("non disponibile")) { "passi N/D onesto: $p2" }

    // Obiettivo settimanale 0: dichiarato non impostato, non «0 su 0».
    val p3 = buildGoalsProgress(EvoSettings(weeklyWorkoutsGoal = 0), stepsToday = 5000.0, weekWorkouts = 1, latestWeightKg = null)
    check(p3.workoutsReached == null && p3.workoutsLine.contains("nessun obiettivo settimanale")) { "settimanale 0: $p3" }
    check(p3.stepsPercent == 50 && !p3.stepsReached) { "passi 5000/10000 = 50%: $p3" }

    // Peso: distanza con segno, raggiunto entro ±0,05, senza pesata non calcolabile.
    val withGoal = EvoSettings(weightGoalKg = 80.0)
    val p4 = buildGoalsProgress(withGoal, stepsToday = 100.0, weekWorkouts = 3, latestWeightKg = 82.4)
    check(p4.weightLine!!.contains("+2,4 kg") && p4.weightLine.contains("80 kg")) { "distanza +2,4: ${p4.weightLine}" }
    check(p4.workoutsReached == true && p4.workoutsLine.contains("obiettivo raggiunto")) { "allenamenti 3/3: $p4" }
    val p5 = buildGoalsProgress(withGoal, stepsToday = 100.0, weekWorkouts = 0, latestWeightKg = 79.96)
    check(p5.weightLine!!.contains("raggiunto")) { "peso entro tolleranza: ${p5.weightLine}" }
    val p6 = buildGoalsProgress(withGoal, stepsToday = 100.0, weekWorkouts = 0, latestWeightKg = null)
    check(p6.weightLine!!.contains("non calcolabile")) { "peso senza pesata: ${p6.weightLine}" }
    val p7 = buildGoalsProgress(withGoal, stepsToday = 100.0, weekWorkouts = 0, latestWeightKg = 78.0)
    check(p7.weightLine!!.contains("−2 kg")) { "distanza sotto obiettivo: ${p7.weightLine}" }

    // Integrazione assembleHome: le righe finiscono nello stato Home.
    fun snap(date: String, vararg v: Pair<String, Double>) = DaySnapshot.from(
        v.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val today = snap("2026-12-18", "steps" to 24110.0, "cardio_training_min" to 179.0,
        "strength_training_min" to 51.0, "weight_kg" to 82.4, "total_calories_kcal" to 2270.0)
    val st = assembleHome(HomeWeekInput(today, DayDiary("2026-12-18", emptyList()),
        listOf(today), mapOf("2026-12-18" to DayDiary("2026-12-18", emptyList())),
        listOf("2026-12-18" to 82.4), hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x"),
        settings = EvoSettings(weightGoalKg = 80.0)))
    check(st.goalsLines.size == 3) { "home: 3 righe obiettivi: ${st.goalsLines}" }
    check(st.goalsLines[0].contains("241%") && st.goalsLines[1].contains("1 su 3") &&
        st.goalsLines[2].contains("+2,4 kg")) { "home righe: ${st.goalsLines}" }
    // Default (mai salvati): peso assente -> solo 2 righe, nessun obiettivo peso inventato.
    val stDef = assembleHome(HomeWeekInput(today, DayDiary("2026-12-18", emptyList()),
        listOf(today), mapOf("2026-12-18" to DayDiary("2026-12-18", emptyList())),
        listOf("2026-12-18" to 82.4), hasAnyPlan = true, inProgressWorkout = null,
        sync = SyncStripState(SyncKind.NOT_CONNECTED, "x")))
    check(stDef.goalsLines.size == 2) { "home default: ${stDef.goalsLines}" }

    println("GoalsProgressCheck OK: passi reali 24.110/10.000 = 241% raggiunto (mai tagliato), passi assenti = non disponibile mai 0%, allenamenti 2/3 e 3/3 raggiunto, settimanale 0 = nessun obiettivo dichiarato, peso +2,4 kg dall'obiettivo 80 / raggiunto entro ±0,05 / senza pesata non calcolabile / −2 kg sotto, assembleHome espone 3 righe con obiettivo peso e 2 senza")
}
