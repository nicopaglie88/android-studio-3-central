package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.data.model.DayDiary
import kotlin.math.roundToLong

/**
 * Logica pura della BARRA OBIETTIVO PROTEINE/KCAL con RESIDUO
 * per la Home (checklist P1-17: «Barra obiettivo proteine/kcal,
 * residuo in Home»).
 *
 * Nota d'inventario (passo 111): ai passi 107-110 la voce P1-17
 * era stata etichettata «Ricerca alimenti, recenti e preferiti»;
 * la mappa checklist (mappa-checklist-evo4.csv, base R230) assegna
 * invece P1-17 a questa barra. La Ricerca alimenti resta una
 * funzione reale gia' consegnata (passi 107-110), solo la sua
 * etichetta checklist va corretta; questa e' la P1-17 vera.
 *
 * Regole oneste e deterministiche:
 * - nessuna rete/Android API: consumi dai soli pasti forniti dal
 *   chiamante (diario del giorno), obiettivi forniti dal
 *   chiamante (fabbisogno/obiettivo kcal e obiettivo proteine
 *   dichiarati in Impostazioni o dal backend); nessun obiettivo
 *   di default viene inventato (niente «2000 kcal» implicite);
 * - obiettivo kcal valido solo se finito e in [500, 10000];
 *   obiettivo proteine valido solo se finito e in [10, 500] g;
 *   obiettivo assente o fuori intervallo = barra corrispondente
 *   NON calcolabile, con motivo dichiarato;
 * - consumi = somma dei soli valori DICHIARATI nelle voci dei
 *   pasti: kcal/proteine null restano fuori dal totale e le voci
 *   con valore mancante vengono CONTEGGIATE (mai stimate, mai
 *   trattate come zero in silenzio: il testo dichiara che il
 *   totale e' parziale);
 * - residuo = obiettivo - consumato, con segno dichiarato:
 *   positivo = mancano, zero = in pari, negativo = superato di
 *   (il superamento e' mostrato, mai tagliato a zero);
 * - percentuale = consumato/obiettivo x 100 arrotondata, puo'
 *   superare 100 nel testo; solo la frazione grafica della
 *   barra si ferma a [0,1];
 * - diario vuoto = consumato 0 dichiarato come «nessun pasto
 *   registrato», residuo = intero obiettivo: non e' un consumo
 *   misurato da una fonte, e' l'assenza di pasti nel diario.
 * Nessuna rete, nessun Android API in questo file.
 */

data class GoalBarSegment(
    /** Etichetta: «Calorie» o «Proteine». */
    val label: String,
    /** true se obiettivo e consumi permettono il calcolo. */
    val calculable: Boolean,
    /** Motivo dichiarato se non calcolabile, altrimenti null. */
    val reason: String?,
    /** Consumato dai soli valori dichiarati (null se non calcolabile). */
    val consumed: Double?,
    /** Obiettivo dichiarato dal chiamante (null se non calcolabile). */
    val target: Double?,
    /** Residuo con segno: target - consumed (null se non calcolabile). */
    val residual: Double?,
    /** Percentuale consumata arrotondata, puo' superare 100 (null se non calcolabile). */
    val percent: Int?,
    /** Frazione grafica della barra, sempre in [0,1]. */
    val barFraction: Float,
    /** Voci del diario prive del valore: totale parziale dichiarato. */
    val missingValueItems: Int,
    /** Riga pronta per la Home. */
    val line: String,
)

data class GoalBarState(
    val kcal: GoalBarSegment,
    val protein: GoalBarSegment,
    /** Numero di pasti del giorno nel diario fornito. */
    val mealCount: Int,
    /** true se entrambe le barre sono calcolabili. */
    val bothCalculable: Boolean,
    /** Riga residuo combinata per la Home (solo parti calcolabili). */
    val residualLine: String,
    val statusText: String,
)

private fun validKcalTarget(targetKcal: Double?): Boolean =
    targetKcal != null && targetKcal.isFinite() && targetKcal in 500.0..10000.0

private fun validProteinTarget(targetProteinG: Double?): Boolean =
    targetProteinG != null && targetProteinG.isFinite() && targetProteinG in 10.0..500.0

private fun segment(
    label: String,
    unit: String,
    target: Double?,
    targetValid: Boolean,
    targetMissingReason: String,
    consumed: Double,
    missingItems: Int,
    diaryEmpty: Boolean,
): GoalBarSegment {
    if (!targetValid) {
        return GoalBarSegment(label, false, targetMissingReason, null, null, null, null, 0f, missingItems,
            "$label: $targetMissingReason")
    }
    val t = target!!
    val residual = t - consumed
    val percent = (consumed / t * 100).roundToLong().toInt()
    val fraction = if (t > 0) (consumed / t).toFloat().coerceIn(0f, 1f) else 0f
    val consumedText = fmtIntIT(consumed)
    val targetText = fmtIntIT(t)
    val residualText = when {
        residual > 0 -> "mancano ${fmtIntIT(residual)} $unit"
        residual < 0.0 -> "superate di ${fmtIntIT(-residual)} $unit"
        else -> "in pari"
    }
    val partial = if (missingItems > 0) " · totale parziale: $missingItems voci senza valore dichiarato" else ""
    val emptyNote = if (diaryEmpty) " · nessun pasto registrato oggi" else ""
    val line = "$label $consumedText su $targetText $unit ($percent%) · $residualText$partial$emptyNote"
    return GoalBarSegment(label, true, null, consumed, t, residual, percent, fraction, missingItems, line)
}

/**
 * Costruisce le barre obiettivo del giorno.
 * @param diary diario del giorno (pasti e voci forniti dal chiamante)
 * @param kcalTarget obiettivo/fabbisogno kcal dichiarato; null = non impostato
 * @param proteinTargetG obiettivo proteine in grammi dichiarato; null = non impostato
 */
fun buildGoalBarState(diary: DayDiary, kcalTarget: Double?, proteinTargetG: Double?): GoalBarState {
    var kcalConsumed = 0.0
    var proteinConsumed = 0.0
    var kcalMissing = 0
    var proteinMissing = 0
    for (meal in diary.meals) {
        for (item in meal.items) {
            val kcal = item.caloriesKcal
            if (kcal != null && kcal.isFinite() && kcal >= 0.0) kcalConsumed += kcal else kcalMissing++
            val protein = item.proteinG
            if (protein != null && protein.isFinite() && protein >= 0.0) proteinConsumed += protein else proteinMissing++
        }
    }
    val diaryEmpty = diary.meals.isEmpty()
    val kcal = segment(
        "Calorie", "kcal", kcalTarget, validKcalTarget(kcalTarget),
        if (kcalTarget == null) "obiettivo kcal non impostato: barra non calcolabile, nessun valore di default inventato"
        else "obiettivo kcal fuori intervallo dichiarato (500-10000): barra non calcolabile",
        kcalConsumed, kcalMissing, diaryEmpty,
    )
    val protein = segment(
        "Proteine", "g", proteinTargetG, validProteinTarget(proteinTargetG),
        if (proteinTargetG == null) "obiettivo proteine non impostato: barra non calcolabile, nessun valore di default inventato"
        else "obiettivo proteine fuori intervallo dichiarato (10-500 g): barra non calcolabile",
        proteinConsumed, proteinMissing, diaryEmpty,
    )
    val calculableLines = listOf(kcal, protein).filter { it.calculable }.map { it.line }
    val residualLine = when {
        calculableLines.isEmpty() ->
            "Residuo di oggi non calcolabile: nessun obiettivo valido impostato"
        diaryEmpty ->
            "Residuo di oggi: intero obiettivo ancora disponibile (nessun pasto registrato) · " + calculableLines.joinToString(" · ")
        else ->
            "Residuo di oggi · " + calculableLines.joinToString(" · ")
    }
    val statusText = when {
        kcal.calculable && protein.calculable ->
            "Barre obiettivo di oggi calcolate dai ${diary.meals.size} pasti del diario e dagli obiettivi dichiarati"
        kcal.calculable || protein.calculable ->
            "Una sola barra obiettivo calcolabile: l'altra manca di un obiettivo valido dichiarato"
        else ->
            "Barre obiettivo non calcolabili: obiettivi kcal e proteine non impostati o non validi, nessun valore di default inventato"
    }
    return GoalBarState(kcal, protein, diary.meals.size, kcal.calculable && protein.calculable, residualLine, statusText)
}
