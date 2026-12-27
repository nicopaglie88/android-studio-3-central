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
 * Passo 407: testi in forma BREVE (conteggi e motivi restano, le
 * ripetizioni «mai inventato / mai giudicato da solo» sono state
 * tagliate come chiesto da Nicola nella passata di leggibilita').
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
 * - energia: delta medio (presunto del motore - introite, lotto 698; segno unico I-DAT-05 dal lotto 788
 *   E45: mai il totale Google come fabbisogno) degli ultimi 7 giorni
 *   completi, solo giorni con pasti registrati E presunto calcolabile
 *   (profilo passato dal chiamante; peso = ultima pesata <= data),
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
    /** Passo 390: media peso ultimi 7 giorni completi (null = NON calcolabile dichiarato in [weightText]). */
    val weightAvg7Kg: Double? = null,
    val weightText: String = "",
    /** Passo 391: media passi ultimi 7 giorni completi (null = NON calcolabile dichiarato in [stepsText]). */
    val stepsAvg7: Double? = null,
    val stepsText: String = "",
    /** Passo 392: media sonno ultimi 7 giorni completi (null = NON calcolabile dichiarato in [sleepTrendText]). */
    val sleepAvg7Min: Double? = null,
    val sleepTrendText: String = "",
    /** Passo 393: media FC a riposo ultimi 7 giorni completi (null = NON calcolabile dichiarato in [restingTrendText]). */
    val restingAvg7Bpm: Double? = null,
    val restingTrendText: String = "",
    /** Passo 394: media HRV ultimi 7 giorni completi (null = NON calcolabile dichiarato in [hrvTrendText]). */
    val hrvAvg7Ms: Double? = null,
    val hrvTrendText: String = "",
    /** Passo 395: media SpO2 ultimi 7 giorni completi (null = NON calcolabile dichiarato in [spo2TrendText]). */
    val spo2Avg7Pct: Double? = null,
    val spo2TrendText: String = "",
    /** Passo 396: media distanza ultimi 7 giorni completi (null = NON calcolabile dichiarato in [distanceTrendText]). Chiude la famiglia dei trend: 7 letture. */
    val distanceAvg7Km: Double? = null,
    val distanceTrendText: String = "",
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
            "$label: $reason")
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
    /**
     * Lotto 698 (E45): profilo per il presunto del motore energia
     * (stessa fonte di Home/Diario). Null = energia NON calcolabile
     * onesta: il totale Google NON torna fabbisogno.
     */
    profileHeightCm: Int? = null,
    profileBirthYear: Int? = null,
    profileSex: String? = null,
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
        loadText = "Carico: copertura ${baseline.size}/$BASELINE_DAYS giorni (ultimi 7: ${last7.size}/7): NON calcolabile"
    } else {
        val acute = last7.sumOf { trainingMin(it) }
        val chronicWeekly = baseline.sumOf { trainingMin(it) } / 4.0
        if (chronicWeekly <= 0.0) {
            loadRatio = null
            loadText = "Carico: nessun minuto di allenamento registrato nella baseline di 28 giorni: rapporto NON calcolabile"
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

    // Energia: delta medio ultimi 7 giorni completi con pasti +
    // presunto del motore (lotto 698, E45: mai il totale Google come
    // fabbisogno). Peso del giorno = ultima pesata (weight_kg negli
    // snapshot) fino a quel giorno; giorno intero (1440 min); totale
    // solo ripiego coerente interno al motore (guardia E45).
    val weightByDate = snapshots.mapNotNull { s -> s.value("weight_kg")?.let { s.recordDate to it } }
        .sortedBy { it.first }
    val energyDeltas = last7.mapNotNull { snap ->
        val weight = weightByDate.lastOrNull { it.first <= snap.recordDate }?.second
        val req = computeEnergyBalanceWithExercise(
            weightKg = weight,
            heightCm = profileHeightCm, birthYear = profileBirthYear,
            sex = profileSex, referenceIso = snap.recordDate,
            nowMinutesOfDay = 1440,
            activeKcal = snap.value("active_calories_kcal"),
            exerciseKcal = snap.value("exercise_calories_kcal"),
            totalKcal = snap.value("total_calories_kcal"),
        )?.projectedKcal ?: return@mapNotNull null
        val diary = diaries[snap.recordDate] ?: return@mapNotNull null
        // Lotto 788 (E60): segno unico I-DAT-05 = presunto − assunte.
        if (diary.meals.isEmpty()) null else req - diary.totalCaloriesKcal
    }
    val energyAvg: Double?
    val energyText: String
    if (energyDeltas.size < MIN_ENERGY_DAYS) {
        energyAvg = null
        energyText = "Energia: delta medio NON calcolabile: solo ${energyDeltas.size} giorni con pasti e presunto del motore negli ultimi 7 (minimo $MIN_ENERGY_DAYS)"
    } else {
        energyAvg = energyDeltas.average()
        val label = if (energyAvg > 0) "deficit" else if (energyAvg < 0) "surplus" else "in pari"
        energyText = "Energia: delta medio ${fmtSignedKcal(energyAvg)} su ${energyDeltas.size} giorni ($label rispetto al presunto del motore)"
    }

    // Peso (passo 390): il giudizio sul peso si fa sulla MEDIA degli
    // ultimi 7 giorni completi contro la baseline di 28 giorni (regola
    // del piano di Nicola), mai sulla singola pesata di oggi. Servono
    // almeno 4 GIORNI con pesata sui 7 giorni e 7 sulla baseline
    // (lotto 566, audit A10: gli snapshot sono giornalieri, un solo
    // valore peso per giorno — il conteggio e' di giorni con pesata,
    // mai di singole pesate: il 24/12 aveva 5 pesate reali ma conta
    // come 1 giorno); sotto, NON calcolabile dichiarato. Il peso NON entra nel verdetto di
    // recupero: e' una lettura di trend, dichiarata a parte.
    val weight7 = last7.mapNotNull { it.value("weight_kg") }
    val weightBase = baseline.mapNotNull { it.value("weight_kg") }
    val weightAvg7: Double?
    val weightText: String
    if (weight7.size < 4 || weightBase.size < MIN_BASELINE_DAYS) {
        weightAvg7 = null
        weightText = "Peso: media 7 giorni NON calcolabile: ${weight7.size} giorni con pesata negli ultimi 7 giorni (minimo 4) e ${weightBase.size} giorni con pesata nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
    } else {
        weightAvg7 = weight7.average()
        val baseAvg = weightBase.average()
        val diff = weightAvg7 - baseAvg
        val trend = when { diff <= -0.3 -> "in calo"; diff >= 0.3 -> "in aumento"; else -> "stabile" }
        weightText = "Peso: media ultimi 7 giorni ${fmtDecIT(weightAvg7)} kg (${weight7.size} giorni con pesata) contro baseline ${fmtDecIT(baseAvg)} kg: ${if (diff >= 0) "+" else "−"}${fmtDecIT(abs(diff))} kg, $trend"
    }

    // Passi (passo 391): lettura di VOLUME sulla media degli ultimi 7
    // giorni completi contro baseline 28 giorni, mai il singolo giorno
    // di oggi (un giorno di riposo non e' un calo). Servono >=5 giorni
    // con passi sui 7 e >=7 sulla baseline; i giorni presenti senza
    // passi registrati sono ASSENTI (valore nullo), mai zero inventato.
    // Bande sulla differenza %: >=+10% in aumento, <=-10% in calo,
    // altrimenti stabile. I passi NON entrano nel verdetto di recupero.
    val steps7 = last7.mapNotNull { it.value("steps") }
    val stepsBase = baseline.mapNotNull { it.value("steps") }
    val stepsResult: Pair<Double?, String> = when {
        steps7.size < 5 || stepsBase.size < MIN_BASELINE_DAYS ->
            null to "Passi: media 7 giorni NON calcolabile: ${steps7.size} giorni con passi negli ultimi 7 (minimo 5) e ${stepsBase.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        stepsBase.average() <= 0.0 ->
            null to "Passi: baseline nulla: NON calcolabile"
        else -> {
            val avg7 = steps7.average()
            val baseAvg = stepsBase.average()
            val diffPct = (avg7 - baseAvg) / baseAvg * 100.0
            val trend = when { diffPct >= 10.0 -> "in aumento"; diffPct <= -10.0 -> "in calo"; else -> "stabile" }
            avg7 to "Passi: media ultimi 7 giorni ${fmtIntIT(avg7)} (${steps7.size} giorni) contro baseline ${fmtIntIT(baseAvg)}: ${if (diffPct >= 0) "+" else "−"}${fmtDecIT(abs(diffPct))}%, $trend"
        }
    }
    val stepsAvg7 = stepsResult.first
    val stepsText = stepsResult.second

    // Sonno trend (passo 392): media delle notti degli ultimi 7 giorni
    // completi contro baseline 28 giorni, mai la singola notte di oggi
    // (che resta il segnale di recupero sopra). Servono >=5 notti sui 7
    // e >=7 sulla baseline; notti assenti = ignote, mai zero. Bande
    // assolute: <=-30 min in calo, >=+30 min in aumento, altrimenti
    // stabile. Lettura di trend dichiarata a parte, fuori dal verdetto.
    val sleep7 = last7.mapNotNull { it.value("sleep_duration_min") }
    val sleepBase7 = baseline.mapNotNull { it.value("sleep_duration_min") }
    val sleepResult: Pair<Double?, String> = when {
        sleep7.size < 5 || sleepBase7.size < MIN_BASELINE_DAYS ->
            null to "Sonno (trend): media 7 giorni NON calcolabile: ${sleep7.size} notti negli ultimi 7 giorni (minimo 5) e ${sleepBase7.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        else -> {
            val avg7 = sleep7.average()
            val baseAvg = sleepBase7.average()
            val diff = avg7 - baseAvg
            val trend = when { diff <= -30.0 -> "in calo"; diff >= 30.0 -> "in aumento"; else -> "stabile" }
            avg7 to "Sonno (trend): media ultimi 7 giorni ${fmtDurationMin(avg7)} (${sleep7.size} notti) contro baseline ${fmtDurationMin(baseAvg)}: ${if (diff >= 0) "+" else "−"}${fmtIntIT(abs(diff))} min, $trend"
        }
    }
    val sleepAvg7Min = sleepResult.first
    val sleepTrendText = sleepResult.second

    // FC a riposo trend (passo 393): media degli ultimi 7 giorni
    // completi contro baseline 28 giorni, mai il singolo valore di
    // oggi (che resta il segnale di recupero sopra: una notte storta
    // non e' un trend). Servono >=5 giorni con FC sui 7 e >=7 sulla
    // baseline; giorni assenti = ignoti, mai zero. Bande assolute:
    // >=+2 bpm in aumento, <=-2 bpm in calo, altrimenti stabile.
    // Lettura di trend dichiarata a parte, fuori dal verdetto.
    val resting7 = last7.mapNotNull { it.value("resting_hr_bpm") }
    val restingBase7 = baseline.mapNotNull { it.value("resting_hr_bpm") }
    val restingResult: Pair<Double?, String> = when {
        resting7.size < 5 || restingBase7.size < MIN_BASELINE_DAYS ->
            null to "FC a riposo (trend): media 7 giorni NON calcolabile: ${resting7.size} giorni con FC a riposo negli ultimi 7 (minimo 5) e ${restingBase7.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        else -> {
            val avg7 = resting7.average()
            val baseAvg = restingBase7.average()
            val diff = avg7 - baseAvg
            val trend = when { diff >= 2.0 -> "in aumento"; diff <= -2.0 -> "in calo"; else -> "stabile" }
            avg7 to "FC a riposo (trend): media ultimi 7 giorni ${fmtIntIT(avg7)} bpm (${resting7.size} giorni) contro baseline ${fmtDecIT(baseAvg)} bpm: ${if (diff >= 0) "+" else "−"}${fmtDecIT(abs(diff))} bpm, $trend"
        }
    }
    val restingAvg7Bpm = restingResult.first
    val restingTrendText = restingResult.second

    // HRV trend (passo 394): media degli ultimi 7 giorni completi
    // contro baseline 28 giorni, mai il singolo valore di oggi (che
    // resta il segnale di recupero sopra: una notte storta non e' un
    // trend). Servono >=5 giorni con HRV sui 7 e >=7 sulla baseline;
    // giorni assenti = ignoti, mai zero. Bande relative: >=+10% in
    // aumento, <=-10% in calo, altrimenti stabile; baseline nulla =
    // NON calcolabile. Lettura di trend dichiarata a parte, fuori
    // dal verdetto.
    val hrv7 = last7.mapNotNull { it.value("hrv_ms") }
    val hrvBase7 = baseline.mapNotNull { it.value("hrv_ms") }
    val hrvResult: Pair<Double?, String> = when {
        hrv7.size < 5 || hrvBase7.size < MIN_BASELINE_DAYS ->
            null to "HRV (trend): media 7 giorni NON calcolabile: ${hrv7.size} giorni con HRV negli ultimi 7 (minimo 5) e ${hrvBase7.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        hrvBase7.average() <= 0.0 ->
            null to "HRV (trend): baseline nulla: NON calcolabile"
        else -> {
            val avg7 = hrv7.average()
            val baseAvg = hrvBase7.average()
            val diffPct = (avg7 - baseAvg) / baseAvg * 100.0
            val trend = when { diffPct >= 10.0 -> "in aumento"; diffPct <= -10.0 -> "in calo"; else -> "stabile" }
            avg7 to "HRV (trend): media ultimi 7 giorni ${fmtIntIT(avg7)} ms (${hrv7.size} giorni) contro baseline ${fmtDecIT(baseAvg)} ms: ${if (diffPct >= 0) "+" else "−"}${fmtDecIT(abs(diffPct))}%, $trend"
        }
    }
    val hrvAvg7Ms = hrvResult.first
    val hrvTrendText = hrvResult.second

    // SpO2 trend (passo 395): media degli ultimi 7 giorni completi
    // contro baseline 28 giorni, mai il singolo valore di oggi.
    // Servono >=5 giorni con SpO2 sui 7 e >=7 sulla baseline; giorni
    // assenti = ignoti, mai zero. Bande assolute: <=-1,0 punti in
    // calo, >=+1,0 in aumento, altrimenti stabile. Lettura di trend
    // dichiarata a parte, fuori dal verdetto (la SpO2 resta una
    // misura solo da API secondo le regole provate in sonda).
    val spo2_7 = last7.mapNotNull { it.value("spo2_percent") }
    val spo2Base = baseline.mapNotNull { it.value("spo2_percent") }
    val spo2Result: Pair<Double?, String> = when {
        spo2_7.size < 5 || spo2Base.size < MIN_BASELINE_DAYS ->
            null to "SpO2 (trend): media 7 giorni NON calcolabile: ${spo2_7.size} giorni con SpO2 negli ultimi 7 (minimo 5) e ${spo2Base.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        else -> {
            val avg7 = spo2_7.average()
            val baseAvg = spo2Base.average()
            val diff = avg7 - baseAvg
            val trend = when { diff <= -1.0 -> "in calo"; diff >= 1.0 -> "in aumento"; else -> "stabile" }
            avg7 to "SpO2 (trend): media ultimi 7 giorni ${fmtDecIT(avg7)}% (${spo2_7.size} giorni) contro baseline ${fmtDecIT(baseAvg)}%: ${if (diff >= 0) "+" else "−"}${fmtDecIT(abs(diff))} punti, $trend"
        }
    }
    val spo2Avg7Pct = spo2Result.first
    val spo2TrendText = spo2Result.second

    // Distanza trend (passo 396): media degli ultimi 7 giorni completi
    // contro baseline 28 giorni, mai il singolo giorno di oggi. Dato
    // reale di Nicola (canale Google Health: distance presente nello
    // storico dal 2026-10). Servono >=5 giorni con distanza sui 7 e
    // >=7 sulla baseline; giorni assenti = ignoti, mai zero. Bande
    // relative come i passi: >=+10% in aumento, <=-10% in calo,
    // altrimenti stabile; baseline nulla = NON calcolabile. Lettura
    // di volume dichiarata a parte, fuori dal verdetto. Con questa
    // la famiglia dei trend e' completa (7 letture): peso, passi,
    // distanza, sonno, FC a riposo, HRV, SpO2.
    val dist7 = last7.mapNotNull { it.value("distance_km") }
    val distBase = baseline.mapNotNull { it.value("distance_km") }
    val distResult: Pair<Double?, String> = when {
        dist7.size < 5 || distBase.size < MIN_BASELINE_DAYS ->
            null to "Distanza (trend): media 7 giorni NON calcolabile: ${dist7.size} giorni con distanza negli ultimi 7 (minimo 5) e ${distBase.size} nella baseline di 28 (minimo $MIN_BASELINE_DAYS)"
        distBase.average() <= 0.0 ->
            null to "Distanza (trend): baseline nulla: NON calcolabile"
        else -> {
            val avg7 = dist7.average()
            val baseAvg = distBase.average()
            val diffPct = (avg7 - baseAvg) / baseAvg * 100.0
            val trend = when { diffPct >= 10.0 -> "in aumento"; diffPct <= -10.0 -> "in calo"; else -> "stabile" }
            avg7 to "Distanza (trend): media ultimi 7 giorni ${fmtDecIT(avg7)} km (${dist7.size} giorni) contro baseline ${fmtDecIT(baseAvg)} km: ${if (diffPct >= 0) "+" else "−"}${fmtDecIT(abs(diffPct))}%, $trend"
        }
    }
    val distanceAvg7Km = distResult.first
    val distanceTrendText = distResult.second

    val lines = metrics.map { it.text } + listOf(loadText, energyText, weightText, stepsText, sleepTrendText, restingTrendText, hrvTrendText, spo2TrendText, distanceTrendText)
    val statusText = buildString {
        append("Analisi del mattino: ${verdict.label}")
        append(if (signals.size < 2) " — metriche con baseline e valore di oggi: ${signals.size} (minimo 2): verdetto NON calcolabile"
            else " — segnali negativi $negatives su ${signals.size} metriche con baseline personale di $BASELINE_DAYS giorni")
        append("; baseline = 28 giorni prima di oggi, ricalcolata dai dati locali; nessun totale esterno")
    }
    return MorningAnalysisState(verdict, metrics, loadRatio, loadText, energyAvg, energyText, weightAvg7, weightText, stepsAvg7, stepsText, sleepAvg7Min, sleepTrendText, restingAvg7Bpm, restingTrendText, hrvAvg7Ms, hrvTrendText, spo2Avg7Pct, spo2TrendText, distanceAvg7Km, distanceTrendText, lines, statusText)
}
