package it.evoluzione.evo4.ui.impostazioni

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Progresso verso gli obiettivi personali di [EvoSettings] (logica pura,
 * verificabile su host). Prima di questo passo gli obiettivi salvati in
 * Impostazioni non erano usati da nessuna schermata: ora alimentano le
 * righe «Obiettivi» della Home.
 * Regole oneste:
 * - passi di oggi assenti (null) = dato non disponibile dichiarato, mai 0%;
 * - percentuale passi = valore reale/obiettivo, può superare 100 (il dato
 *   non viene tagliato; solo l'eventuale barra grafica si ferma a 1);
 * - obiettivo allenamenti 0 = nessun obiettivo settimanale impostato,
 *   dichiarato come tale (non «0 su 0»);
 * - peso: riga presente SOLO se l'obiettivo peso è impostato; senza
 *   pesata la distanza non è calcolabile e viene detto; distanza con
 *   segno (+ = sopra l'obiettivo, − = sotto), raggiunta entro ±0,05 kg.
 */
data class GoalsProgress(
    val stepsLine: String,
    val stepsPercent: Int?,
    val stepsReached: Boolean,
    val workoutsLine: String,
    val workoutsReached: Boolean?,
    val weightLine: String?,
) {
    /** Righe da mostrare in ordine: passi, allenamenti, peso (se presente). */
    val lines: List<String> get() = listOfNotNull(stepsLine, workoutsLine, weightLine)
}

fun buildGoalsProgress(
    settings: EvoSettings,
    stepsToday: Double?,
    weekWorkouts: Int,
    latestWeightKg: Double?,
): GoalsProgress {
    val stepsLine: String
    val stepsPercent: Int?
    val stepsReached: Boolean
    if (stepsToday == null) {
        stepsLine = "Obiettivo passi: dato di oggi non disponibile (obiettivo ${formatIntIt(settings.stepGoal)})"
        stepsPercent = null
        stepsReached = false
    } else {
        val pct = (stepsToday / settings.stepGoal * 100).roundToLong().toInt()
        stepsPercent = pct
        stepsReached = stepsToday >= settings.stepGoal
        stepsLine = "Passi oggi ${formatIntIt(stepsToday.roundToLong().toInt())} su ${formatIntIt(settings.stepGoal)} ($pct%)" +
            if (stepsReached) " · obiettivo raggiunto" else ""
    }

    val workoutsLine: String
    val workoutsReached: Boolean?
    if (settings.weeklyWorkoutsGoal == 0) {
        workoutsLine = "Allenamenti questa settimana: $weekWorkouts (nessun obiettivo settimanale impostato)"
        workoutsReached = null
    } else {
        workoutsReached = weekWorkouts >= settings.weeklyWorkoutsGoal
        workoutsLine = "Allenamenti questa settimana: $weekWorkouts su ${settings.weeklyWorkoutsGoal}" +
            if (workoutsReached) " · obiettivo raggiunto" else ""
    }

    val weightLine: String? = settings.weightGoalKg?.let { goal ->
        when {
            latestWeightKg == null ->
                "Obiettivo peso ${formatKgIt(goal)} kg: nessuna pesata registrata, distanza non calcolabile"
            abs(latestWeightKg - goal) <= 0.05 ->
                "Obiettivo peso raggiunto: ${formatKgIt(latestWeightKg)} kg (obiettivo ${formatKgIt(goal)} kg)"
            else -> {
                val dist = latestWeightKg - goal
                val signed = (if (dist > 0) "+" else "−") + formatKgIt(abs(dist))
                "Peso ${formatKgIt(latestWeightKg)} kg · distanza dall'obiettivo $signed kg (obiettivo ${formatKgIt(goal)} kg)"
            }
        }
    }

    return GoalsProgress(stepsLine, stepsPercent, stepsReached, workoutsLine, workoutsReached, weightLine)
}
