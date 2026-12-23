package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import it.evoluzione.evo4.data.model.DaySnapshot
import java.time.LocalDate
import kotlin.math.abs

/**
 * ANALISI TECNICA DEL MATTINO (fronte 5, approvata da Nicola il
 * 2026-12-23): lettura tecnica giornaliera dai dati REALI di Nicola su
 * BASELINE PERSONALE di 28 giorni (i 28 giorni prima di oggi, oggi
 * escluso), ricalcolabile dai dati grezzi locali. Logica pura, host.
 * Regole oneste:
 * - baseline per metrica solo con almeno [MIN_BASELINE_DAYS] giorni con
 *   quel valore nei 28 giorni: sotto, la metrica e' NON calcolabile con
 *   motivo dichiarato, mai stimata da altre metriche o da medie esterne;
 * - recupero: servono almeno 2 metriche con valore di oggi E baseline;
 *   segnali dichiarati: FC a riposo >= +5% sulla baseline = segnale
 *   negativo, HRV <= -10% = negativo, sonno < baseline - 45 min =
 *   negativo (positivi simmetrici dichiarati nel codice); 2+ negativi =
 *   recupero consigliato, 1 = da modulare, 0 = pronto;
 * - carico: rapporto acuto/cronico sui minuti di allenamento
 *   (cardio+forza) — acuto = somma ultimi 7 giorni completi (fino a
 *   ieri), cronico = media settimanale dei 28 giorni prima di oggi;
 *   copertura minima dichiarata: >=20 giorni presenti su 28 e >=5 su 7,
 *   i giorni ASSENTI sono ignoti (mai zero), i giorni presenti senza
 *   minuti registrati valgono 0; bande: <0,8 basso, 0,8-1,3 equilibrato,
 *   1,3-1,5 in crescita, >1,5 alto;
 * - energia: delta medio (introite - fabbisogno) degli ultimi 7 giorni
 *   completi, solo giorni con pasti registrati E fabbisogno presente,
 *   minimo [MIN_ENERGY_DAYS] giorni, altrimenti NON calcolabile.
 * Nessun totale commerciale: solo scostamenti dalla baseline personale.
 */

const val BASELINE_DAYS: Int = 28
const val MIN_BASELINE_DAYS: Int = 7
const val MIN_LOAD_DAYS_28: Int = 20
const val MIN_LOAD_DAYS_7: Int = 5
const val MIN_ENERGY_DAYS: Int = 4
const val RESTING_NEGATIVE_PCT: Double = 5.0
const val HRV_NEGATIVE_PCT: Double = -10.0
const val SLEEP_NEGATIVE_MIN: Double = -45.0

enum class MorningVerdict(val label: String) {
    PRONTO("Pronto"),
    DA_MODULARE("Da modulare"),
    RECUPERO("Recupero consigliato"),
    DATI_INSUFFICIENTI("Dati insufficienti"),
}

data class MorningMetricLine(
    val code: String,
    val label: String,
    val todayValue: Double?,
    val baselineAvg: Double?,
    val baselineDays: Int,
    val deltaPct: Double?,
    val signal: Int?, // -1 negativo, 0 neutro, +1 positivo, null = non calcolabile
    val text: String,
)

data class MorningAnalysisState(
    val verdict: MorningVerdict,
    val metrics: List<MorningMetricLine>,
    val loadRatio: Double?,
    val loadText: String,
    val energyAvgDeltaKcal: Double?,
    val energyText: String,
    val lines: List<String>,
    val statusText: String,
)

private fun trainingMin(snap: DaySnapshot): Double =
    (snap.cardioTrainingMin ?: 0.0) + (snap.strengthTrainingMin ?: 0.0)

private fun metricLine(
    code: String, label: String, unit: String, today: DaySnapshot?,
    baseline: List<DaySnapshot>, pick: (DaySnapshot) -> Double?,
    negativeWhen: (Double) -> Boolean, positiveWhen: (Double) -> Boolean,
    formatDelta: (Double, Double) -> String,
): MorningMetricLine {
    val baseValues = baseline.mapNotNull(pick)
    val baseAvg = if (baseValues.size >= MIN_BASELINE_DAYS) baseValues.average() else null
    val todayValue = today?.let(pick)
    if (baseAvg == null || todayValue == null || baseAvg == 0.0) {
        val reason = when {
            baseValues.size < MIN_BASELINE_DAYS ->
                "baseline su ${baseValues.size} giorni (minimo $MIN_BASELINE_DAYS): NON calcolabile"
            todayValue == null -> "valore di oggi assente: NON calcolabile"
            else -> "baseline nulla: NON calcolabile"
        }
        return MorningMetricLine(code, label, todayValue, baseAvg, baseValues.size, null, null,
            "$label: $reason, mai stimato")
    }
    val deltaPct = (todayValue - baseAvg) / baseAvg * 100.0
    val signal = when {
        negativeWhen(deltaPct) -> -1
        positiveWhen(deltaPct) -> 1
        else -> 0
    }
    return MorningMetricLine(code, label, todayValue, baseAvg, baseValues.size, deltaPct, signal,
        "$label ${formatDelta(todayValue, baseAvg)} (${if (deltaPct >= 0) "+" else ""}${fmtDecIT(deltaPct)}% sulla baseline di ${baseValues.size} giorni)")
}

fun buildMorningAnalysis(
    snapshots: List<DaySnapshot>,
    diaries: Map<String, DayDiary>,
    todayIso: String,
): MorningAnalysisState {
    val todayDate = LocalDate.parse(todayIso)
    val byDate = snapshots.associateBy { it.recordDate }
    val today = byDate[todayIso]
    val baseline = (1..BASELINE_DAYS).mapNotNull { byDate[todayDate.minusDays(it.toLong()).toString()] }
    val last7 = (1..7).mapNotNull { byDate[todayDate.minusDays(it.toLong()).toString()] }

    val resting = metricLine("resting_hr_bpm", "FC a riposo", "bpm", today, baseline,
        { it.value("resting_hr_bpm") }, { it >= RESTING_NEGATIVE_PCT }, { it <= -3.0 },
        { t, b -> "${fmtIntIT(t)} bpm contro media ${fmtDecIT(b)}" })
    val hrv = metricLine("hrv_ms", "HRV", "ms", today, baseline,
        { it.value("hrv_ms") }, { it <= HRV_NEGATIVE_PCT }, { it >= 5.0 },
        { t, b -> "${fmtIntIT(t)} ms contro media ${fmtDecIT(b)}" })
    // Segnale sonno provvisorio neutro: quello vero (scostamento assoluto
    // in minuti) e' calcolato in sleepFixed qui sotto.
    val sleep = metricLine("sleep_duration_min", "Sonno", "min", today, baseline,
        { it.value("sleep_duration_min") },
        { false }, { false },
        { t, b -> "${fmtDurationMin(t)} contro media ${fmtDurationMin(b)}" })
    // Il segnale sonno usa lo scostamento ASSOLUTO in minuti, non la %:
    // ricalcolato qui in modo esplicito per non dipendere dalla chiusura sopra.
    val sleepBaseVals = baseline.mapNotNull { it.value("sleep_duration_min") }
    val sleepFixed = if (sleepBaseVals.size >= MIN_BASELINE_DAYS && today?.value("sleep_duration_min") != null) {
        val avg = sleepBaseVals.average()
        val diffMin = today.value("sleep_duration_min")!! - avg
        val sig = when { diffMin <= SLEEP_NEGATIVE_MIN -> -1; diffMin >= 0.0 -> 1; else -> 0 }
        sleep.copy(deltaPct = if (avg != 0.0) diffMin / avg * 100.0 else null, signal = sig,
            text = "Sonno ${fmtDurationMin(today.value("sleep_duration_min")!!)} contro media ${fmtDurationMin(avg)} (${if (diffMin >= 0) "+" else "−"}${fmtIntIT(abs(diffMin))} min sulla baseline di ${sleepBaseVals.size} giorni)")
    } else sleep
    val metrics = listOf(resting, hrv, sleepFixed)

    val signals = metrics.mapNotNull { it.signal }
    val negatives = signals.count { it < 0 }
    val verdict = when {
        signals.size < 2 -> MorningVerdict.DATI_INSUFFICIENTI
        negatives >= 2 -> MorningVerdict.RECUPERO
        negatives == 1 -> MorningVerdict.DA_MODULARE
        else -> MorningVerdict.PRONTO
    }

    // Carico acuto/cronico (minuti, giorni completi fino a ieri).
    val loadRatio: Double?
    val loadText: String
    if (baseline.size < MIN_LOAD_DAYS_28 || last7.size < MIN_LOAD_DAYS_7) {
        loadRatio = null
        loadText = "Carico: copertura ${baseline.size}/$BASELINE_DAYS giorni (ultimi 7: ${last7.size}/7): NON calcolabile, giorni assenti mai contati come zero"
    } else {
        val acute = last7.sumOf { trainingMin(it) }
        val chronicWeekly = baseline.sumOf { trainingMin(it) } / 4.0
        if (chronicWeekly <= 0.0) {
            loadRatio = null
            loadText = "Carico: nessun minuto di allenamento registrato nella baseline di 28 giorni: rapporto NON calcolabile, mai inventato"
        } else {
            loadRatio = acute / chronicWeekly
            val band = when {
                loadRatio < 0.8 -> "basso"
                loadRatio <= 1.3 -> "equilibrato"
                loadRatio <= 1.5 -> "in crescita"
                else -> "alto"
            }
            loadText = "Carico: ultimi 7 giorni ${fmtIntIT(acute)} min contro media settimanale ${fmtIntIT(chronicWeekly)} min (rapporto ${fmtDecIT(loadRatio, 2)}, $band)"
        }
    }

    // Energia: delta medio ultimi 7 giorni completi con pasti + fabbisogno.
    val energyDeltas = last7.mapNotNull { snap ->
        val req = snap.value("total_calories_kcal") ?: return@mapNotNull null
        val diary = diaries[snap.recordDate] ?: return@mapNotNull null
        if (diary.meals.isEmpty()) null else diary.totalCaloriesKcal - req
    }
    val energyAvg: Double?
    val energyText: String
    if (energyDeltas.size < MIN_ENERGY_DAYS) {
        energyAvg = null
        energyText = "Energia: delta medio NON calcolabile: solo ${energyDeltas.size} giorni con pasti e fabbisogno negli ultimi 7 (minimo $MIN_ENERGY_DAYS)"
    } else {
        energyAvg = energyDeltas.average()
        val label = if (energyAvg < 0) "deficit" else if (energyAvg > 0) "surplus" else "in pari"
        energyText = "Energia: delta medio ${fmtSignedKcal(energyAvg)} su ${energyDeltas.size} giorni ($label rispetto al fabbisogno registrato)"
    }

    val lines = metrics.map { it.text } + listOf(loadText, energyText)
    val statusText = buildString {
        append("Analisi del mattino: ${verdict.label}")
        append(if (signals.size < 2) " — metriche con baseline e valore di oggi: ${signals.size} (minimo 2): verdetto NON calcolabile, mai inventato"
            else " — segnali negativi $negatives su ${signals.size} metriche con baseline personale di $BASELINE_DAYS giorni")
        append("; baseline = 28 giorni prima di oggi, ricalcolata dai dati locali; nessun totale esterno")
    }
    return MorningAnalysisState(verdict, metrics, loadRatio, loadText, energyAvg, energyText, lines, statusText)
}
