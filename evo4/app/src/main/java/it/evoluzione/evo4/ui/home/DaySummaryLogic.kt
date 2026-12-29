package it.evoluzione.evo4.ui.home

/**
 * Lotto 885 (scheda n. 2, condizione (b) dell'architetto): OGGETTO-
 * RIEPILOGO UNICO del giorno per la nutrizione, prodotto qui — nello
 * strato logica/motore condiviso — e consumato da Dashboard e Diario.
 * Niente formule nelle viste: le percentuali si calcolano qui sui
 * valori NON arrotondati; l'arrotondamento avviene una sola volta in
 * visualizzazione (fmtIntIT).
 *
 * Convenzioni (uniche, I-DAT-05):
 * - Delta = presunte − assunte (positivo = margine ancora disponibile);
 * - obiettivo kcal del Diario = presunte del motore, MAI totali
 *   Health Connect o totali server (E44/E45);
 * - stati limite (condizione (c)): presunte assenti o ≤ 0 → % kcal
 *   null (N/D onesto, mai 0%); giornata vuota (assunte = 0) con
 *   presunte valide → % kcal 0; copertura > 100% → % REALE (la
 *   barretta si satura solo in vista);
 * - ambra: copertura > 90% (decisione designer mockup 37/38).
 */
data class DayNutritionSummary(
    val intakeKcal: Double,
    /** Presunte del motore; null = motore non calcolabile (N/D). */
    val projectedKcal: Double?,
    /** Delta = presunte − assunte; null senza presunte. */
    val deltaKcal: Double?,
    val proteinG: Double, val carbsG: Double, val fatG: Double,
    val proteinGoalG: Int, val carbsGoalG: Int, val fatGoalG: Int,
) {
    /** % assunte/presunte sui valori non arrotondati; null = N/D. */
    val kcalPct: Double? get() = pctOf(intakeKcal, projectedKcal)
    /** Lotto 892 (E81): obiettivo macro 0 g → % null (N/D onesto),
     *  mai 0% — stessa convenzione delle presunte per kcalPct. */
    val proteinPct: Double? get() = pctOf(proteinG, proteinGoalG.toDouble())
    val carbsPct: Double? get() = pctOf(carbsG, carbsGoalG.toDouble())
    val fatPct: Double? get() = pctOf(fatG, fatGoalG.toDouble())
    /** Ambra > 90% (mockup 37/38): segnale unico, nessun allarme. */
    val fatAmber: Boolean get() = (fatPct ?: 0.0) > AMBER_THRESHOLD_PCT
    val proteinAmber: Boolean get() = (proteinPct ?: 0.0) > AMBER_THRESHOLD_PCT
    val carbsAmber: Boolean get() = (carbsPct ?: 0.0) > AMBER_THRESHOLD_PCT
}

const val AMBER_THRESHOLD_PCT = 90.0

/** Percentuale parte/totale; totale assente o ≤ 0 → null (N/D). */
fun pctOf(part: Double, total: Double?): Double? =
    if (total == null || total <= 0.0) null else part / total * 100.0

/** Frazione [0,1] per le barrette: % reale saturata solo in vista. */
fun barFraction(pct: Double?): Float =
    if (pct == null) 0f else (pct / 100.0).coerceIn(0.0, 1.0).toFloat()

/** Macro assunti del giorno (g). */
data class MacroValues(val proteinG: Double, val carbsG: Double, val fatG: Double)

/** Obiettivi macro del giorno (g); default = obiettivi standard di Nicola. */
data class MacroGoals(val proteinG: Int = 170, val carbsG: Int = 275, val fatG: Int = 80)

/** Builder unico: Dashboard e Diario passano di qui. */
fun buildDaySummary(
    intakeKcal: Double,
    projectedKcal: Double?,
    macros: MacroValues,
    goals: MacroGoals,
): DayNutritionSummary = DayNutritionSummary(
    intakeKcal = intakeKcal,
    projectedKcal = projectedKcal,
    deltaKcal = projectedKcal?.let { it - intakeKcal },
    proteinG = macros.proteinG, carbsG = macros.carbsG, fatG = macros.fatG,
    proteinGoalG = goals.proteinG, carbsGoalG = goals.carbsG, fatGoalG = goals.fatG,
)
