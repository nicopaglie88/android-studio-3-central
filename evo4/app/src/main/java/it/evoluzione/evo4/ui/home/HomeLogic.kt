package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Logica pura della Home (SPEC-HOME) — nessuna dipendenza Compose/Android,
 * verificabile su host. Regole trasversali §3: fonte+ora sempre visibili,
 * zero != N/D, nessun numero inventato, delta = fabbisogno - introite (segno unico I-DAT-05, lotto 788).
 */

// ---------- Formattazione IT (SPEC §1: migliaia ".", decimali ",") ----------
fun fmtIntIT(v: Double): String =
    String.format(Locale.ITALIAN, "%,d", v.roundToLong()).replace('\u00A0', '.').replace(',', '.')

fun fmtDecIT(v: Double, decimals: Int = 1): String =
    String.format(Locale.ITALIAN, "%,.${decimals}f", v)

/**
 * Lotto 966 (E110, ricollaudo 1167 oss. 4c): durata in minuti con
 * singolare corretto — «1 minuto», altrimenti «N minuti» (0 incluso:
 * in italiano lo zero vuole il plurale). Prima le sedi utente
 * interpolavano «$n minuti» senza singolare («1 minuti» in Oggi).
 * Sede unica per tutte le formattazioni «minuti» a parola intera.
 */
fun minutiLabelIT(min: Int): String = if (min == 1) "1 minuto" else "$min minuti"

/** Lotto 804 (E68/V4-08): decimale con segno esplicito — «+» solo sul
 *  positivo, il negativo conserva il «-» di fmtDecIT, zero neutro. */
fun fmtSignedDecIT(v: Double, decimals: Int = 1): String =
    if (v > 0) "+" + fmtDecIT(v, decimals) else fmtDecIT(v, decimals)

fun fmtSignedKcal(v: Double): String {
    val s = fmtIntIT(abs(v))
    return when {
        v < 0 -> "−$s kcal"
        v > 0 -> "+$s kcal"
        else -> "0 kcal"
    }
}

fun fmtDurationMin(min: Double): String {
    val t = min.roundToLong(); return "${t / 60}h${(t % 60).toString().padStart(2, '0')}"
}

// ---------- Stati delle card ----------
enum class SyncKind { OK, STALE, ERROR, NOT_CONNECTED, NO_NEWS }
data class SyncStripState(val kind: SyncKind, val text: String)

enum class HeroKind { RESUME_WORKOUT, TODAY_WORKOUT, MISSING_MEAL, MISSING_WEIGHT, REST, CREATE_FIRST_PLAN, ERROR }
data class HeroState(
    val kind: HeroKind, val title: String, val subtitle: String?, val primaryAction: String, val secondaryAction: String?,
    /** Lotto 527: scheda e giornata proposte dalla logica di scelta
     *  (PlanDayChoiceLogic); null se la card non propone una giornata. */
    val planId: String? = null,
    val planDayPosition: Int? = null,
)

sealed interface BalanceState {
    data class Ready(val deltaKcal: Double, val intakeKcal: Double, val requirementKcal: Double, val isDeficit: Boolean, val label: String, val detail: String, val progress: Float) : BalanceState
    data class NotCalculable(val reason: String) : BalanceState
    data object Empty : BalanceState
    data class ProfileIncomplete(val reason: String = "Completa il profilo per il calcolo") : BalanceState
}

sealed interface StepsState {
    /** splitCardio/splitDaily null = split non disponibile dalla fonte: mai inventato. */
    data class Ready(val total: Double, val cardioSteps: Double?, val dailySteps: Double?, val cardioKcal: Double?, val dailyKcal: Double?, val sourceLabel: String, val sourceTime: String?) : StepsState
    data object NoSource : StepsState
    data class Waiting(val lastDataLabel: String) : StepsState
}

sealed interface BodyState {
    data class Ready(val weightKg: Double, val weightDateLabel: String, val delta7dKg: Double?, val stale: Boolean, val sleepLabel: String, val sourceLabel: String) : BodyState
    data object NoWeight : BodyState
}

data class DiaryHomeState(val mealCount: Int, val summary: String, val residualLabel: String?, val isEmpty: Boolean, val offline: Boolean = false)

sealed interface TrendState {
    data class Ready(val summary: String, val weights: List<Double?>, val sparkline: WeekSparkline? = null) : TrendState
    data class Insufficient(val daysWithData: Int) : TrendState
}

data class HomeState(
    val sync: SyncStripState, val hero: HeroState, val balance: BalanceState,
    val steps: StepsState, val body: BodyState, val diary: DiaryHomeState, val trend: TrendState,
    /** Righe progresso obiettivi personali (Impostazioni); vuote = non mostrate. */
    val goalsLines: List<String> = emptyList(),
    /**
     * Barra obiettivo proteine/kcal con residuo (P1-17, passo 112):
     * calcolata da [buildGoalBarState] sui pasti del giorno; null solo
     * per stati costruiti fuori da [buildHome] (mai renderizzata).
     */
    val goalBar: GoalBarState? = null,
    /**
     * Analisi tecnica del mattino (fronte 5, passo 348): baseline
     * personale 28 giorni da [buildMorningAnalysis]; null solo per
     * stati costruiti fuori da [assembleHome] (mai renderizzata).
     */
    val morning: MorningAnalysisState? = null,
    /**
     * Dashboard stile EVO 2.0 (passo 467): sezioni CORPO/ATTIVITA'/
     * SALUTE/SONNO/DIARIO con freschezza a colori, da
     * [buildDashboard]; null solo per stati costruiti fuori da
     * [assembleHome] (mai renderizzata).
     */
    val dashboard: HomeDashboard? = null,
    /**
     * Lotto 900 (E87): linea del giorno per la vista Oggi, da
     * [buildOggiLinea] in assembleHome; null solo per stati costruiti
     * fuori da [assembleHome] (la vista ricade sulle sezioni).
     */
    val oggiLinea: OggiLineaState? = null,
    /**
     * Orario «HH:mm» dell'ultimo aggiornamento dati esposto dal
     * canale (lotto 911, E99; portato nello stato dal lotto 912 per
     * la classe detekt-firma): MainActivity lo inietta con copy dallo
     * stato Evoluzione; le schermate lo leggono da qui e lo passano
     * alla striscia Aggiorna. Null = nessun orario noto.
     */
    val refreshLastUpdateText: String? = null,
)

/** Input per la prossima azione (precedenza SPEC §2.2). */
data class NextActionInput(
    val inProgressWorkout: String? = null,
    val todayWorkout: String? = null,
    val todayWorkoutMeta: String? = null,
    val hasAnyPlan: Boolean = true,
    val planReadable: Boolean = true,
    val missingMainMeal: String? = null,
    val daysSinceWeight: Int? = null,
    val isPlannedRestDay: Boolean = false,
    /** Lotto 519: la Home sta mostrando un giorno diverso da oggi. */
    val viewingPastDay: Boolean = false,
    /** Lotto 519: etichetta del giorno mostrato (es. «mer 23 dic 2026»). */
    val selectedDayLabel: String? = null,
    /** Lotto 527: scheda/giornata proposte (rotazione o giorno della
     *  settimana) da PlanDayChoiceLogic; il consiglio non vincola. */
    val todayPlanId: String? = null,
    val todayPlanDayPosition: Int? = null,
    /** Lotto 527: la scheda attiva esiste ma non ha giornate. */
    val planHasNoDays: Boolean = false,
)

fun heroFrom(input: NextActionInput): HeroState = when {
    // Lotto 519: per un giorno passato la card non parla di «oggi»:
    // si riferisce al giorno selezionato.
    input.viewingPastDay -> HeroState(HeroKind.REST, "Stai guardando un giorno passato",
        input.selectedDayLabel?.let { "Giorno selezionato: $it" }, "Vedi programma", null)
    !input.planReadable -> HeroState(HeroKind.ERROR, "Programma non disponibile", "I tuoi dati sono al sicuro: apri Allenamento per riprovare", "Apri Allenamento", null)
    input.inProgressWorkout != null -> HeroState(HeroKind.RESUME_WORKOUT, input.inProgressWorkout, input.todayWorkoutMeta, "▶ Riprendi", "Cambia programma")
    input.todayWorkout != null -> HeroState(HeroKind.TODAY_WORKOUT, input.todayWorkout, input.todayWorkoutMeta, "▶ Inizia", "Cambia programma",
        planId = input.todayPlanId, planDayPosition = input.todayPlanDayPosition)
    !input.hasAnyPlan -> HeroState(HeroKind.CREATE_FIRST_PLAN, "Crea la tua prima scheda", null, "Crea scheda", null)
    input.planHasNoDays -> HeroState(HeroKind.REST, "Scheda senza giornate", "Aggiungi le giornate in Schede", "Apri Schede", null)
    input.missingMainMeal != null -> HeroState(HeroKind.MISSING_MEAL, "Registra ${input.missingMainMeal}", null, "+ Pasto", null)
    (input.daysSinceWeight ?: 0) > 3 -> HeroState(HeroKind.MISSING_WEIGHT, "Pesata mancante", "Ultima pesata ${input.daysSinceWeight} giorni fa", "Registra misura", null)
    input.isPlannedRestDay -> HeroState(HeroKind.REST, "Giorno di riposo programmato", null, "Vedi programma", null)
    else -> HeroState(HeroKind.REST, "Nessuna azione prevista oggi", null, "Vedi programma", null)
}

/**
 * Costruisce lo stato Home da dati reali locali.
 * requirementKcal: fabbisogno del giorno (dal lotto 699 = presunto
 * del motore energia calcolato da assembleHome, mai il totale);
 * se null (motore non calcolabile) -> ProfileIncomplete, mai un delta inventato.
 * stepsSplit: (cardio, quotidiani) solo se una fonte lo fornisce davvero.
 */
fun buildHome(
    today: DaySnapshot,
    diary: DayDiary,
    sync: SyncStripState,
    nextAction: NextActionInput,
    requirementKcal: Double?,
    stepsSplit: Pair<Double, Double>? = null,
    stepsSourceLabel: String? = null,
    stepsSourceTime: String? = null,
    weightHistory: List<Pair<String, Double>> = emptyList(), // (date, kg) crescente
    weightDateLabel: String? = null,
    weightStale: Boolean = false,
    weekDeltas: List<Double> = emptyList(),
    weekWorkouts: Int = 0,
    goalsLines: List<String> = emptyList(),
    /**
     * Obiettivo proteine dichiarato (g); null = nessuna fonte dichiarata.
     * EvoSettings oggi NON ha un obiettivo proteine (solo passi,
     * allenamenti settimanali, peso): finche' non esiste una fonte
     * dichiarata la barra proteine resta NON calcolabile con motivo
     * dichiarato da [buildGoalBarState], mai un default inventato.
     * L'obiettivo kcal della barra e' [requirementKcal] (fabbisogno
     * dichiarato del giorno), stessa fonte del Bilancio.
     */
    proteinTargetG: Double? = null,
): HomeState {
    val intake = diary.totalCaloriesKcal
    val balance: BalanceState = when {
        diary.meals.isEmpty() && today.values.isEmpty() -> BalanceState.Empty
        requirementKcal == null -> BalanceState.ProfileIncomplete()
        intake <= 0.0 && today.steps == null -> BalanceState.NotCalculable("manca la lettura passi di oggi")
        else -> {
            // Lotto 788 (E60): segno unico I-DAT-05 = presunto − assunte,
            // positivo = deficit, come Oggi/Dashboard (lotto 786).
            val delta = requirementKcal - intake
            BalanceState.Ready(delta, intake, requirementKcal, delta > 0,
                if (delta > 0) "deficit" else if (delta < 0) "surplus" else "in pari",
                "Introite ${fmtIntIT(intake)} · Fabbisogno ${fmtIntIT(requirementKcal)} (BMR + base + cardio)",
                if (requirementKcal > 0) (intake / requirementKcal).toFloat().coerceIn(0f, 1f) else 0f)
        }
    }
    val steps: StepsState = when {
        stepsSourceLabel == null -> StepsState.NoSource
        today.steps == null -> StepsState.Waiting("in attesa della fonte")
        else -> StepsState.Ready(today.steps!!, stepsSplit?.first, stepsSplit?.second, null, null, stepsSourceLabel, stepsSourceTime)
    }
    val weight = today.value("weight_kg") ?: weightHistory.lastOrNull()?.second
    val body: BodyState = if (weight == null) BodyState.NoWeight else {
        val delta7 = if (weightHistory.size >= 2) weight - weightHistory.first().second else null
        val sleep = today.value("sleep_duration_min")
        BodyState.Ready(weight, weightDateLabel ?: today.recordDate, delta7, weightStale,
            if (sleep != null) "Sonno ${fmtDurationMin(sleep)}" else "Sonno N/D",
            today.values["weight_kg"]?.source ?: "Health Connect")
    }
    val diaryState = if (diary.meals.isEmpty()) DiaryHomeState(0, "Nessun pasto oggi", null, true)
        else DiaryHomeState(diary.meals.size,
            "${diary.meals.size} pasti · P ${fmtIntIT(diary.totalProteinG)}g · C ${fmtIntIT(diary.totalCarbohydrateG)}g · G ${fmtIntIT(diary.totalFatG)}g",
            requirementKcal?.let { "Prossimo pasto · mancano ~${fmtIntIT(it - intake)} kcal" }, false)
    val trendWeights = weightHistory.map { it.second as Double? }
    val trend: TrendState = if (weightHistory.size < 3 && weekDeltas.isEmpty())
        TrendState.Insufficient(weightHistory.size)
    else TrendState.Ready(
        "Andamento 7 giorni: delta medio ${if (weekDeltas.isEmpty()) "—" else fmtSignedKcal(weekDeltas.average())} · $weekWorkouts/7 allenamenti",
        trendWeights)
    return HomeState(sync, heroFrom(nextAction), balance, steps, body, diaryState, trend, goalsLines,
        goalBar = buildGoalBarState(diary, requirementKcal, proteinTargetG))
}
