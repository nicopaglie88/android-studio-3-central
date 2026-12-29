package it.evoluzione.evo4.ui.diario

import it.evoluzione.evo4.ui.home.DayNutritionSummary
import it.evoluzione.evo4.ui.home.fmtIntIT

/**
 * Testi puri della testa dinamica e del blocco finale del Diario
 * (lotti 885+886, scheda n. 2, layout 37/38). File separato dal lotto
 * 887: DiarioLogic era sopra la soglia detekt TooManyFunctions; le
 * funzioni sono spostate qui a testo e comportamento invariati.
 */

/** Testa: «2.412 di 1.760 kcal · 59%» — obiettivo = somma Atwater
 *  degli obiettivi macro (lotto 904, scheda n. 13); % sui valori non
 *  arrotondati, arrotondata solo qui in visualizzazione; null solo se
 *  l'obiettivo è 0 (tutti i macro a 0 = N/D onesto). */
fun diarioHeadText(s: DayNutritionSummary): String? {
    val pct = s.goalPct ?: return null
    return "${fmtIntIT(s.intakeKcal)} di ${fmtIntIT(s.goalKcal.toDouble())} kcal · ${fmtIntIT(pct)}%"
}

/** Riga esplicativa della testa: da dove viene l'obiettivo (904). */
fun diarioHeadNote(): String =
    "Obiettivo dai tuoi obiettivi macro (proteine ×4 · carboidrati ×4 · grassi ×9)"

/** Cancello di visibilità del blocco finale (lotto 906, correzione CI
 *  del 904): il blocco completo si mostra solo con obiettivo-macro
 *  valido (> 0) e % calcolabile; altrimenti la vista mostra il solo
 *  totale. Sta qui, nella logica pura, non in una condizione composta
 *  nella vista (detekt ComplexCondition). */
fun diarioFinalReady(s: DayNutritionSummary?): Boolean =
    s != null && s.goalKcal > 0 && s.goalPct != null

/** Riga rendimento del blocco finale (lotto 904): le presunte sono la
 *  stima del consumo previsto, etichettata come tale — mai obiettivo.
 *  Null senza presunte (motore N/D). */
fun diarioPresunteLine(s: DayNutritionSummary): String? =
    s.projectedKcal?.let { "Presunte (consumo previsto) ${fmtIntIT(it)} kcal" }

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
