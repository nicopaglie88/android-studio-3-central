package it.evoluzione.evo4.ui.allenamento

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord

/**
 * Scelta di avvio PESI in UN UNICO PUNTO (Nicola, collaudo in palestra
 * sulla 837, 2026-12-25 07:27): toccando il quadrato PESI, prima di
 * avviare qualsiasi cosa, Nicola sceglie tra:
 * - SESSIONE LIBERA (manuale): la sessione manuale PESI di sempre;
 * - una GIORNATA della scheda attiva da eseguire (quella proposta per
 *   oggi e' marcata «proposta di oggi», le altre restano scegliibili).
 * Logica pura, verificabile su host; la schermata rende solo questa
 * lista e instrada la scelta (manuale -> onManualStart, giornata ->
 * onStartDay). Senza scheda attiva o senza giornate, resta solo la
 * sessione libera: mai giornate inventate.
 */
enum class PesiStartKind { MANUAL, PLAN_DAY }

data class PesiStartOption(
    val kind: PesiStartKind,
    val label: String,
    val detail: String,
    val planId: String? = null,
    val dayPosition: Int? = null,
    val isProposed: Boolean = false,
)

object PesiStartChoiceLogic {

    fun options(
        activePlan: WorkoutPlanRecord?,
        sessions: List<WorkoutSessionRecord>,
        todayIso: String,
    ): List<PesiStartOption> {
        val out = mutableListOf(
            PesiStartOption(
                kind = PesiStartKind.MANUAL,
                label = "Sessione libera (manuale)",
                detail = "Pesi senza scheda: registri durata e battito, nessun esercizio guidato",
            ),
        )
        if (activePlan == null) return out
        val days = PlanDayChoiceLogic.orderedDays(activePlan)
        if (days.isEmpty()) return out
        val proposed = PlanDayChoiceLogic.proposedDay(activePlan, sessions, todayIso)
        days.forEach { day ->
            val isProposed = proposed != null && day.position == proposed.position
            out += PesiStartOption(
                kind = PesiStartKind.PLAN_DAY,
                label = day.label,
                detail = "${activePlan.name} · ${PlanDayChoiceLogic.theoreticalSummary(day)}" +
                    if (isProposed) " · proposta di oggi" else "",
                planId = activePlan.id,
                dayPosition = day.position,
                isProposed = isProposed,
            )
        }
        return out
    }

    /** Vero se la scelta include almeno una giornata di scheda. */
    fun hasPlanChoice(options: List<PesiStartOption>): Boolean =
        options.any { it.kind == PesiStartKind.PLAN_DAY }

    /** Giornata proposta, se presente tra le opzioni. */
    fun proposedOption(options: List<PesiStartOption>): PesiStartOption? =
        options.firstOrNull { it.isProposed }
}
