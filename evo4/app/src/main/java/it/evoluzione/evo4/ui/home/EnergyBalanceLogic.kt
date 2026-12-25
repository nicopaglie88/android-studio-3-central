package it.evoluzione.evo4.ui.home

import java.time.LocalDate
import kotlin.math.roundToLong

/**
 * Bilancio energetico della Home (lotto 493, pacchetto Allenamento+Home
 * dettato da Nicola il 2026-12-24 17:36, punto C):
 * - il metabolismo basale (BMR) e' CALCOLATO DALL'APP con la formula di
 *   Mifflin-St Jeor da peso reale (ultima pesata), altezza, eta' e sesso
 *   del profilo — NON il BMR di Zepp e NON quello di Google Health;
 * - se un ingrediente manca (peso, altezza, anno di nascita, sesso) il
 *   calcolo NON viene inventato: ritorna null e la Home mostra «N/D»;
 * - DISPENDIO FINO A ORA = quota di BMR maturata da mezzanotte all'ora
 *   attuale (pro-rata sui minuti del giorno) + calorie attive reali di
 *   oggi (codice active_calories_kcal);
 * - DISPENDIO PRESUNTO FINE GIORNATA = BMR intero (24 ore) + calorie
 *   attive accumulate finora;
 * - senza calorie attive reali il dispendio non e' dichiarato (null):
 *   mai attive inventate a zero spacciate per dato.
 * L'eta' e' approssimata per anno (anno di riferimento - anno di
 * nascita): e' la precisione che il profilo dichiara.
 * Logica pura, verificabile su host.
 */
data class EnergyBalance(
    val bmrKcal: Double,
    val activeKcal: Double,
    /** BMR pro-rata da mezzanotte + attive. */
    val soFarKcal: Double,
    /** BMR intero 24 ore + attive accumulate. */
    val projectedKcal: Double,
    /**
     * Controllo incrociato Katch-McArdle (lotto 546, dettatura Nicola
     * 2026-12-25 09:08): BMR dalla massa magra BIA reale, se esiste;
     * null senza una percentuale di grasso reale. E' un RISCONTRO,
     * non sostituisce Mifflin-St Jeor come BMR del motore.
     */
    val katchBmrKcal: Double? = null,
    /** Katch − Mifflin (kcal); null senza riscontro Katch. */
    val katchDeltaKcal: Double? = null,
)

/**
 * Katch-McArdle: BMR = 370 + 21,6 × massa magra (kg), massa magra =
 * peso × (1 − grasso%/100). Null se peso o grasso mancano o sono
 * fuori da range plausibili (grasso 3–60 %): mai un riscontro inventato.
 */
fun katchMcArdleBmr(weightKg: Double?, fatPercent: Double?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0) return null
    if (fatPercent == null || !fatPercent.isFinite() || fatPercent !in 3.0..60.0) return null
    val leanKg = weightKg * (1.0 - fatPercent / 100.0)
    return 370.0 + 21.6 * leanKg
}

/** Mifflin-St Jeor: uomo 10p + 6,25a - 5e + 5; donna ... - 161. */
fun mifflinStJeorBmr(weightKg: Double?, heightCm: Int?, ageYears: Int?, sex: String?): Double? {
    if (weightKg == null || !weightKg.isFinite() || weightKg <= 0) return null
    if (heightCm == null || heightCm !in 100..250) return null
    if (ageYears == null || ageYears !in 5..100) return null
    val base = 10.0 * weightKg + 6.25 * heightCm - 5.0 * ageYears
    return when (sex) {
        "M" -> base + 5.0
        "F" -> base - 161.0
        else -> null
    }
}

/** Eta' per anno: anno della data di riferimento - anno di nascita. */
fun ageYearsAt(birthYear: Int?, referenceIso: String): Int? {
    if (birthYear == null) return null
    val year = runCatching { LocalDate.parse(referenceIso).year }.getOrNull() ?: return null
    return (year - birthYear).takeIf { it in 5..100 }
}

/**
 * Bilancio completo; null se il BMR non e' calcolabile o se mancano le
 * calorie attive reali. [nowMinutesOfDay] = minuti da mezzanotte
 * (0..1439); fuori range viene riportato nel range.
 */
fun computeEnergyBalance(
    weightKg: Double?,
    heightCm: Int?,
    birthYear: Int?,
    sex: String?,
    referenceIso: String,
    nowMinutesOfDay: Int,
    activeKcal: Double?,
    /** Grasso % BIA reale per il riscontro Katch (lotto 546); null = nessun riscontro. */
    fatPercent: Double? = null,
): EnergyBalance? {
    val bmr = mifflinStJeorBmr(weightKg, heightCm, ageYearsAt(birthYear, referenceIso), sex) ?: return null
    if (activeKcal == null || !activeKcal.isFinite() || activeKcal < 0) return null
    val minutes = nowMinutesOfDay.coerceIn(0, 1440)
    val proRata = bmr * minutes / 1440.0
    val katch = katchMcArdleBmr(weightKg, fatPercent)
    return EnergyBalance(
        bmrKcal = bmr,
        activeKcal = activeKcal,
        soFarKcal = proRata + activeKcal,
        projectedKcal = bmr + activeKcal,
        katchBmrKcal = katch,
        katchDeltaKcal = katch?.let { it - bmr },
    )
}

/** BMR arrotondato per la vista (kcal intere). */
fun EnergyBalance.bmrRounded(): Long = bmrKcal.roundToLong()
