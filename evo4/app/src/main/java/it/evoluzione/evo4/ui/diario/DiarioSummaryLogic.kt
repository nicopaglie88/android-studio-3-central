package it.evoluzione.evo4.ui.diario

import it.evoluzione.evo4.ui.home.DayNutritionSummary
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Testi puri della testa dinamica e del blocco finale del Diario
 * (lotti 885+886, scheda n. 2, layout 37/38). File separato dal lotto
 * 887: DiarioLogic era sopra la soglia detekt TooManyFunctions; le
 * funzioni sono spostate qui a testo e comportamento invariati.
 */

/** Testa: «2.412 di 4.060 kcal · 59%» — % sui valori non arrotondati,
 *  arrotondata solo qui in visualizzazione; null senza presunte. */
fun diarioHeadText(s: DayNutritionSummary): String? {
    val pct = s.kcalPct ?: return null
    val proj = s.projectedKcal ?: return null
    return "${fmtIntIT(s.intakeKcal)} di ${fmtIntIT(proj)} kcal · ${fmtIntIT(pct)}%"
}

/** Riga esplicativa della testa (mockup 37): l'obiettivo si muove. */
fun diarioHeadNote(): String = "Obiettivo automatico: presunte di oggi (BMR + attività)"

/** Riga macro del blocco finale: «Proteine 148 di 200 g · 74%»;
 *  pct null (obiettivo 0 g, lotto 892/E81) → «· N/D», mai 0%. */
fun macroSummaryLine(label: String, valueG: Double, goalG: Int, pct: Double?): String =
    if (pct == null) "$label ${fmtIntIT(valueG)} di $goalG g · N/D"
    else "$label ${fmtIntIT(valueG)} di $goalG g · ${fmtIntIT(pct)}%"

/** Delta con formula scritta (mockup 37, segno unico I-DAT-05):
 *  «Delta (presunte − assunte) +1.648 kcal»; null senza presunte. */
fun diarioDeltaLine(s: DayNutritionSummary): String? =
    s.deltaKcal?.let { d ->
        "Delta (presunte − assunte) ${if (d >= 0) "+" else "−"}${fmtIntIT(kotlin.math.abs(d))} kcal"
    }

/** Quota del pasto sul totale giornata [0,1] per la barretta quota
 *  (mockup 37); totale 0 o pasto vuoto → 0 (nessuna barretta). */
fun mealShareFraction(mealKcal: Double, dayKcal: Double): Float =
    if (dayKcal <= 0.0 || mealKcal <= 0.0) 0f
    else (mealKcal / dayKcal).coerceIn(0.0, 1.0).toFloat()
