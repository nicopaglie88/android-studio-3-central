package it.evoluzione.evo4.ui.allenamento

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.SessionStatus
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.WorkoutSessionRecord
import it.evoluzione.evo4.ui.home.fmtDecIT
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Logica pura della sezione Allenamento — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole oneste (SPEC-HOME §3):
 * - nessuna scheda/seduta locale = stato vuoto dichiarato, mai dati inventati;
 * - la seduta ACTIVE (in corso) ha sempre la precedenza in testata;
 * - le bozze DRAFT scadute (>7 giorni, regola EVO 3.0 LAB) NON sono proposte
 *   per la ripresa: restano nello storico solo le sedute completate;
 * - progresso e volume contano solo le serie completate.
 */
data class StartableDay(val planId: String, val planName: String, val day: PlanDayRecord) {
    val targetSets: Int get() = day.exercises.sumOf { it.targetSets }
    val summary: String get() = "${day.exercises.size} esercizi · $targetSets serie target"
}

data class PlanRow(
    val plan: WorkoutPlanRecord,
    val days: List<StartableDay>,
)

data class SessionRow(
    val session: WorkoutSessionRecord,
    val title: String,
    val progressText: String,
    val volumeText: String?,
)

/**
 * Lotto 528: scheda teorica della giornata proposta dalla scheda
 * attiva (anteprima di sola lettura) + giornate tra cui Nicola puo'
 * cambiare. Null se la scheda attiva non ha giornate.
 */
data class TheoreticalDayView(
    val planId: String,
    val planName: String,
    val proposed: PlanDayRecord,
    val lines: List<String>,
    val summary: String,
    val dayChoices: List<PlanDayRecord>,
)

data class AllenamentoState(
    val header: String,
    /** Seduta in corso da riprendere, se esiste. */
    val active: SessionRow?,
    /** Bozze non scadute da riprendere (mai le scadute). */
    val resumableDrafts: List<SessionRow>,
    val plans: List<PlanRow>,
    /** Ultime sedute completate, dalla piu' recente (max 5). */
    val recentCompleted: List<SessionRow>,
    /** Stato vuoto onesto quando non c'e' nulla da mostrare. */
    val emptyText: String?,
    /** Lotto 528: teorica della giornata proposta; null = nessuna. */
    val theoretical: TheoreticalDayView? = null,
    /** Lotto 535: opzioni di avvio PESI in un unico punto (libera o giornata di scheda). */
    val pesiStartOptions: List<PesiStartOption> = emptyList(),
)

/**
 * «Prossima azione» (lotto 583, decisione di Nicola 2026-12-25 15:04):
 * la card esce dalla Home/Oggi e vive qui in Allenamento. Testo dalla
 * seduta in corso, dalla giornata teorica proposta o, in assenza,
 * dall'intestazione di stato — mai un'azione inventata.
 */
fun nextActionText(state: AllenamentoState): String = when {
    state.active != null -> "Riprendi la seduta in corso: ${state.active.title}"
    state.theoretical != null -> "Oggi: ${state.theoretical.proposed.label} (${state.theoretical.planName}) — avvio dalla scheda teorica qui sotto"
    state.plans.isEmpty() -> "Crea la tua prima scheda per iniziare"
    else -> state.header
}

/**
 * Lotto 597 (S1, collaudo 2026-12-25 19:24): le card in testa ad
 * Allenamento (intestazione «Seduta in corso» e «Prossima azione»)
 * devono essere TOCCABILI e portare alla seduta in corso, come la card
 * in lista. Id della seduta da riprendere, o null se non ce n'e' una
 * attiva (le card restano testo, mai un tocco morto che promette).
 */
fun resumeTargetId(state: AllenamentoState): String? = state.active?.session?.id

/**
 * Lotto 597 (S4, collaudo 2026-12-25 19:24): su Neon risultavano DUE
 * sedute ACTIVE della stessa giornata nello stesso giorno. All'avvio
 * di una giornata, se esiste gia' una seduta ACTIVE (o DRAFT non
 * scaduta) per quella giornata e quella data, si RIPRENDE quella —
 * mai crearne una seconda.
 */
fun existingSessionForDay(
    sessions: List<WorkoutSessionRecord>, dayLabel: String, dateIso: String,
): WorkoutSessionRecord? = sessions
    .filter {
        it.planDayLabel == dayLabel && it.sessionDate == dateIso &&
            (it.status == SessionStatus.ACTIVE ||
                (it.status == SessionStatus.DRAFT && !WorkoutSessionRecord.isDraftExpired(it, dateIso)))
    }
    .sortedByDescending { it.startedAt ?: it.sessionDate }
    .firstOrNull()

data class AllenamentoInput(
    val plans: List<WorkoutPlanRecord>,
    val sessions: List<WorkoutSessionRecord>,
    val todayIso: String,
)

private fun sessionRow(s: WorkoutSessionRecord): SessionRow {
    val title = s.planDayLabel ?: "Seduta libera"
    val progress = "${s.completedSets}/${s.totalSets} serie"
    val volume = if (s.totalVolumeKg > 0.0) "volume ${fmtDecIT(s.totalVolumeKg, if (s.totalVolumeKg % 1.0 == 0.0) 0 else 1)} kg" else null
    return SessionRow(s, title, progress, volume)
}

fun buildAllenamento(input: AllenamentoInput): AllenamentoState {
    val active = input.sessions
        .filter { it.status == SessionStatus.ACTIVE }
        .sortedByDescending { it.startedAt ?: it.sessionDate }
        .firstOrNull()?.let { sessionRow(it) }

    val drafts = input.sessions
        .filter { it.status == SessionStatus.DRAFT && !WorkoutSessionRecord.isDraftExpired(it, input.todayIso) }
        .sortedByDescending { it.sessionDate }
        .map { sessionRow(it) }

    // Scheda attiva prima, poi le altre per nome: ordine stabile e prevedibile.
    val orderedPlans = input.plans.sortedWith(
        compareByDescending<WorkoutPlanRecord> { it.isActive }.thenBy { it.name })
    val planRows = orderedPlans.map { plan ->
        PlanRow(plan, plan.days.sortedBy { it.position }.map { StartableDay(plan.id, plan.name, it) })
    }

    val recent = input.sessions
        .filter { it.status == SessionStatus.COMPLETED }
        .sortedWith(compareByDescending<WorkoutSessionRecord> { it.sessionDate }.thenByDescending { it.endedAt ?: "" })
        .take(5)
        .map { sessionRow(it) }

    val header = when {
        active != null -> "Seduta in corso: ${active.title} · ${active.progressText}"
        input.plans.isEmpty() -> "Nessuna scheda: crea la prima scheda per iniziare"
        else -> {
            val activePlan = orderedPlans.firstOrNull { it.isActive } ?: orderedPlans.first()
            val nextDay = activePlan.days.minByOrNull { it.position }
            if (nextDay != null) "Prossima: ${activePlan.name} · ${nextDay.label}"
            else "${fmtIntIT(input.plans.size.toDouble())} schede · nessuna giornata definita"
        }
    }

    val emptyText = if (input.plans.isEmpty() && active == null && drafts.isEmpty() && recent.isEmpty())
        "Nessuna scheda e nessuna seduta su questo telefono: le schede si creano qui, le sedute restano locali finche' la sync server non e' approvata"
    else null

    // Lotto 528: teorica della giornata proposta dalla scheda attiva
    // (stessa proposta della Home, PlanDayChoiceLogic lotto 527).
    val theoretical = orderedPlans.firstOrNull()?.let { plan ->
        PlanDayChoiceLogic.proposedDay(plan, input.sessions, input.todayIso)?.let { proposed ->
            TheoreticalDayView(
                planId = plan.id,
                planName = plan.name,
                proposed = proposed,
                lines = PlanDayChoiceLogic.theoreticalLines(proposed),
                summary = PlanDayChoiceLogic.theoreticalSummary(proposed),
                dayChoices = PlanDayChoiceLogic.orderedDays(plan),
            )
        }
    }

    // Lotto 535: opzioni di avvio PESI dalla stessa scheda della
    // teorica (attiva prima nell'ordinamento): libera + sue giornate.
    val pesiStartOptions = PesiStartChoiceLogic.options(
        orderedPlans.firstOrNull(), input.sessions, input.todayIso)

    return AllenamentoState(header, active, drafts, planRows, recent, emptyText, theoretical, pesiStartOptions)
}
