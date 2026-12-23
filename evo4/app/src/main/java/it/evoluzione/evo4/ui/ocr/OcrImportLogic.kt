package it.evoluzione.evo4.ui.ocr

import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.ui.scheda.addDay
import it.evoluzione.evo4.ui.scheda.addExercise
import it.evoluzione.evo4.ui.scheda.createPlan

/**
 * IMPORT OCR -> SCHEDA (passo 342, fronte 2): costruisce una scheda
 * di allenamento vera (WorkoutPlanRecord, lo stesso modello che
 * PlanEditLogic e EvoRepository.savePlan persistono) dai SOLI
 * esercizi importabili dopo revisione (confermati/corretti).
 *
 * Regole:
 * - nessun esercizio importabile = importazione rifiutata con motivo
 *   dichiarato, nessuna scheda creata;
 * - nome scheda o etichetta giornata vuoti = rifiuto dichiarato;
 * - ogni esercizio importabile diventa un esercizio della giornata 0
 *   con serie, ripetizioni (come testo target) e peso letti in
 *   revisione: nessun valore aggiunto o stimato;
 * - se la costruzione di un esercizio venisse rifiutata da
 *   PlanEditLogic, l'importazione intera e' rifiutata con motivo:
 *   mai una scheda parziale dichiarata completa.
 * Nessuna rete, nessun Android API in questo file.
 */

data class OcrPlanImportResult(val plan: WorkoutPlanRecord?, val reason: String?)

fun buildPlanFromOcrImport(
    candidates: List<OcrCandidate>,
    planId: String,
    planName: String,
    dayLabel: String,
    nowIso: String,
): OcrPlanImportResult {
    val exercises = importableExercises(candidates)
    if (exercises.isEmpty()) {
        return OcrPlanImportResult(null,
            "Nessun esercizio pronto dopo revisione: importazione rifiutata, nessuna scheda creata")
    }
    if (planId.isBlank()) return OcrPlanImportResult(null, "Identificativo scheda mancante: importazione rifiutata")
    var plan = createPlan(planId, planName, nowIso, makeActive = false)
        ?: return OcrPlanImportResult(null, "Nome scheda mancante o non valido: importazione rifiutata, nessuna scheda creata")
    plan = addDay(plan, dayLabel, nowIso)
    if (plan.days.isEmpty()) {
        return OcrPlanImportResult(null, "Etichetta giornata mancante o non valida: importazione rifiutata, nessuna scheda creata")
    }
    for (ex in exercises) {
        val before = plan.days[0].exercises.size
        plan = addExercise(plan, 0, ex.name, ex.sets, ex.reps.toString(), ex.weightKg, null, nowIso)
        if (plan.days[0].exercises.size != before + 1) {
            return OcrPlanImportResult(null,
                "Esercizio «${ex.name}» rifiutato dalle regole scheda: importazione intera rifiutata, nessuna scheda parziale")
        }
    }
    return OcrPlanImportResult(plan, null)
}

/** Testo di esito importazione scheda, onesto sul conteggio reale. */
fun ocrPlanImportDoneText(plan: WorkoutPlanRecord): String {
    val count = plan.days.firstOrNull()?.exercises?.size ?: 0
    return "Scheda «${plan.name}» creata dall'OCR con $count esercizi revisionati: " +
        "la trovi nelle schede di allenamento, non attiva finche' non la attivi tu."
}
