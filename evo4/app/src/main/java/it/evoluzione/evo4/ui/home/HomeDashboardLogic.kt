package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToLong

/**
 * Dashboard Home stile EVO 2.0 (passo 467, richiesta di Nicola del
 * 2026-12-24 05:35 dal collaudo reale): sezioni divise da linee con
 * titolo e fonte, valori grandi + righe, freschezza a colori per dato.
 * Logica pura, verificabile su host; la schermata rende solo questo.
 *
 * Regole (dal disegno approvato «03-Home-dashboard-EVO4»):
 * - valore mostrato = ULTIMO dato reale disponibile per quella fonte,
 *   anche di giorni prima: mai zeri finti presentati come dati di oggi;
 * - freschezza per dato: FRESH (verde) se il dato e' di oggi, STALE
 *   (rosso) se e' di un giorno precedente («fermo da ieri» / «fermo
 *   da N giorni»), MISSING (rosso) se non e' mai arrivato («mai
 *   arrivato», una riga breve, mai paragrafi tecnici);
 * - nessun paragrafo dell'analisi del mattino o dei trend in Home:
 *   l'analisi tecnica resta calcolata e consultabile in Evoluzione;
 * - temperature notturna: nessun codice parametro esiste nel backend
 *   (schema 39 parametri) ne' nei mapping app -> la riga NON viene
 *   inventata e non compare; comparira' quando una fonte reale la
 *   portera' (derivazioni fetcher lato server).
 * - passi cardio/quotidiani: compaiono solo se uno split reale viene
 *   passato dal chiamante; mai derivati o inventati.
 */
enum class FreshKind { FRESH, STALE, MISSING }

data class DashMetric(
    val label: String,
    /** Testo valore gia' formattato IT; «N/D» se il dato non e' mai arrivato. */
    val valueText: String,
    /** Testo breve di freschezza: «oggi», «fermo da ieri», «mai arrivato»... */
    val freshText: String,
    val fresh: FreshKind,
)

data class DashSection(
    val title: String,
    val sourceLabel: String,
    /** Celle grandi in testa alla sezione (fino a 3). */
    val big: List<DashMetric> = emptyList(),
    /** Righe label/valore sotto le celle grandi. */
    val rows: List<DashMetric> = emptyList(),
    /** Barra di avanzamento [0,1]; null = nessuna barra (solo Diario). */
    val progress: Float? = null,
    /** Nota breve sotto la barra (solo Diario: residuo). */
    val note: String? = null,
)

data class HomeDashboard(val sections: List<DashSection>)

/** Freschezza di un dato giornaliero rispetto a oggi. */
fun freshnessFor(recordDate: String?, todayIso: String): Pair<FreshKind, String> {
    if (recordDate == null) return FreshKind.MISSING to "mai arrivato"
    val days = runCatching {
        ChronoUnit.DAYS.between(LocalDate.parse(recordDate), LocalDate.parse(todayIso))
    }.getOrNull() ?: return FreshKind.MISSING to "mai arrivato"
    return when {
        days <= 0L -> FreshKind.FRESH to "oggi"
        days == 1L -> FreshKind.STALE to "fermo da ieri"
        else -> FreshKind.STALE to "fermo da $days giorni"
    }
}

private data class LatestValue(val value: Double, val date: String, val source: String)

private fun latestOf(history: List<DaySnapshot>, vararg codes: String): LatestValue? {
    for (snap in history.sortedByDescending { it.recordDate }) {
        for (code in codes) {
            val rec = snap.values[code]
            if (rec?.valueNumeric != null) return LatestValue(rec.valueNumeric, snap.recordDate, rec.source)
        }
    }
    return null
}

fun buildDashboard(
    history: List<DaySnapshot>,
    todayIso: String,
    diary: DayDiary,
    requirementKcal: Double?,
    stepsSplit: Pair<Double, Double>? = null,
): HomeDashboard {
    fun metric(label: String, latest: LatestValue?, format: (Double) -> String): DashMetric {
        val (kind, freshText) = freshnessFor(latest?.date, todayIso)
        return DashMetric(label, latest?.let { format(it.value) } ?: "N/D", freshText, kind)
    }
    fun intFmt(unit: String = ""): (Double) -> String = { v -> fmtIntIT(v) + unit }
    fun decFmt(unit: String = ""): (Double) -> String = { v -> fmtDecIT(v) + unit }

    // ---- CORPO (fonte = origine reale del record peso) ----
    val weight = latestOf(history, "weight_kg")
    val bodySource = weight?.let {
        if (it.source == "zepp") "Bilancia Zepp" else sourceLabelFor(it.source)
    } ?: "Bilancia Zepp"
    val corpo = DashSection(
        title = "CORPO", sourceLabel = bodySource,
        big = listOf(
            metric("Peso", weight, decFmt(" kg")),
            metric("Grasso", latestOf(history, "fat_percent"), decFmt(" %")),
            metric("Muscolo", latestOf(history, "muscle_mass_kg", "skeletal_muscle_kg"), decFmt(" kg")),
        ),
        rows = listOf(
            metric("Acqua", latestOf(history, "water_percent"), decFmt(" %")),
            metric("Massa ossea", latestOf(history, "bone_mass_kg"), decFmt(" kg")),
            metric("Grasso viscerale", latestOf(history, "visceral_fat"), intFmt()),
            metric("Metabolismo basale", latestOf(history, "bmr_kcal"), intFmt(" kcal")),
        ),
    )

    // ---- ATTIVITA' (Fitbit Air) ----
    val steps = latestOf(history, "steps")
    val actSource = steps?.let { sourceLabelFor(it.source) } ?: "Fitbit Air"
    val trainingMin = latestOf(history, "cardio_training_min", "strength_training_min")
    val activeMin: LatestValue? = run {
        // Minuti attivi = somma dei minuti di allenamento DELLO STESSO
        // giorno piu' recente che ne ha almeno uno (mai somme tra giorni).
        val snap = history.sortedByDescending { it.recordDate }.firstOrNull {
            it.value("cardio_training_min") != null || it.value("strength_training_min") != null
        } ?: return@run null
        val total = (snap.value("cardio_training_min") ?: 0.0) + (snap.value("strength_training_min") ?: 0.0)
        LatestValue(total, snap.recordDate, trainingMin?.source ?: "health_connect")
    }
    val actRows = mutableListOf<DashMetric>()
    if (stepsSplit != null) {
        val (kind, freshText) = freshnessFor(steps?.date, todayIso)
        actRows += DashMetric("Passi cardio (sedute)", fmtIntIT(stepsSplit.first), freshText, kind)
        actRows += DashMetric("Passi quotidiani", fmtIntIT(stepsSplit.second), freshText, kind)
    }
    actRows += metric("Minuti attivi", activeMin, intFmt())
    val attivita = DashSection(
        title = "ATTIVITÀ", sourceLabel = actSource,
        big = listOf(
            metric("Passi", steps, intFmt()),
            metric("Distanza", latestOf(history, "distance_km"), decFmt(" km")),
            metric("Kcal totali", latestOf(history, "total_calories_kcal"), intFmt()),
        ),
        rows = actRows,
    )

    // ---- SALUTE (Fitbit Air) ----
    val healthSource = latestOf(history, "resting_hr_bpm")?.let { sourceLabelFor(it.source) } ?: "Fitbit Air"
    val salute = DashSection(
        title = "SALUTE", sourceLabel = healthSource,
        rows = listOf(
            metric("FC a riposo", latestOf(history, "resting_hr_bpm"), intFmt(" bpm")),
            metric("HRV (RMSSD)", latestOf(history, "hrv_ms"), intFmt(" ms")),
            metric("SpO2 media notte", latestOf(history, "spo2_percent"), decFmt(" %")),
            metric("Respiro", latestOf(history, "respiratory_rate"), decFmt(" /min")),
        ),
    )

    // ---- SONNO (Fitbit Air): fasi dalla stessa notte della durata ----
    val sleepSnap = history.sortedByDescending { it.recordDate }
        .firstOrNull { it.value("sleep_duration_min") != null }
    val sleepDate = sleepSnap?.recordDate
    val (sleepKind, sleepFresh) = freshnessFor(sleepDate, todayIso)
    fun sleepMetric(label: String, value: Double?, format: (Double) -> String) =
        DashMetric(label, value?.let(format) ?: "N/D",
            if (sleepDate == null) "mai arrivato" else if (label == "Durata") sleepFresh else sleepFresh, sleepKind)
    val phasesText = sleepSnap?.let { s ->
        val deep = s.value("sleep_deep_min"); val rem = s.value("sleep_rem_min"); val light = s.value("sleep_light_min")
        if (deep == null && rem == null && light == null) null
        else listOf(deep, rem, light).joinToString(" · ") { v -> v?.let { fmtDurationMin(it) } ?: "N/D" }
    }
    val sonno = DashSection(
        title = "SONNO", sourceLabel = sleepSnap?.values?.get("sleep_duration_min")?.let { sourceLabelFor(it.source) } ?: "Fitbit Air",
        big = listOf(
            sleepMetric("Durata", sleepSnap?.value("sleep_duration_min")) { fmtDurationMin(it) },
            sleepMetric("Efficienza", sleepSnap?.value("sleep_efficiency")) { "${it.roundToLong()} %" },
        ),
        rows = listOfNotNull(
            phasesText?.let { DashMetric("Profondo / REM / Leggero", it, sleepFresh, sleepKind) },
        ),
    )

    // ---- DIARIO OGGI ----
    val intake = diary.totalCaloriesKcal
    val diaryFresh = if (diary.meals.isNotEmpty()) FreshKind.FRESH to "oggi"
        else FreshKind.MISSING to "nessun pasto"
    val diario = DashSection(
        title = "DIARIO OGGI", sourceLabel = "Bilancio",
        rows = listOf(
            DashMetric("Assunte / Obiettivo",
                if (requirementKcal != null) "${fmtIntIT(intake)} / ${fmtIntIT(requirementKcal)} kcal"
                else "${fmtIntIT(intake)} kcal · obiettivo N/D",
                diaryFresh.second, diaryFresh.first),
            DashMetric("Proteine · Carbo · Grassi",
                "${fmtIntIT(diary.totalProteinG)} · ${fmtIntIT(diary.totalCarbohydrateG)} · ${fmtIntIT(diary.totalFatG)} g",
                diaryFresh.second, diaryFresh.first),
        ),
        progress = requirementKcal?.takeIf { it > 0 }?.let {
            (intake / it).toFloat().coerceIn(0f, 1f)
        },
        note = requirementKcal?.let { "Residuo: ${fmtIntIT(it - intake)} kcal" },
    )

    return HomeDashboard(listOf(corpo, attivita, salute, sonno, diario))
}
