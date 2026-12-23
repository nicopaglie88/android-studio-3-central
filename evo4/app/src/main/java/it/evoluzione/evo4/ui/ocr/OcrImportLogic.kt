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

/**
 * Firma confrontabile di una scheda (passo 366): nome normalizzato +
 * giornate (etichette normalizzate, in ordine) + esercizi (nome
 * normalizzato, serie, testo ripetizioni, peso, recupero). Id, date e
 * stato attiva NON contano: due importazioni OCR identiche della
 * stessa scheda cartacea producono la stessa firma.
 */
fun ocrPlanSignature(plan: WorkoutPlanRecord): String {
    fun norm(s: String?): String = s?.trim()?.lowercase()?.replace(Regex("""\s+"""), " ") ?: ""
    val days = plan.days.joinToString(";") { day ->
        norm(day.label) + ":" + day.exercises.joinToString(",") { ex ->
            "${norm(ex.exerciseName)}|${ex.targetSets}|${norm(ex.targetReps)}|${ex.targetWeightKg ?: ""}|${ex.restSeconds ?: ""}|${norm(ex.notes)}"
        }
    }
    return norm(plan.name) + "#" + days
}

/** Guardia anti-doppione import scheda (passo 366): stessa firma di una scheda gia' presente = doppione. */
fun ocrPlanAlreadyImported(existingPlans: List<WorkoutPlanRecord>, candidate: WorkoutPlanRecord): Boolean {
    val signature = ocrPlanSignature(candidate)
    return existingPlans.any { ocrPlanSignature(it) == signature }
}

fun buildPlanFromOcrImport(
    candidates: List<OcrCandidate>,
    planId: String,
    planName: String,
    dayLabel: String,
    nowIso: String,
    existingPlans: List<WorkoutPlanRecord> = emptyList(),
): OcrPlanImportResult {
    val exercises = importableExercises(candidates)
    if (exercises.isEmpty()) {
        return OcrPlanImportResult(null,
            "Nessun esercizio pronto dopo revisione: importazione rifiutata, nessuna scheda creata")
    }
    if (planId.isBlank()) return OcrPlanImportResult(null, "Identificativo scheda mancante: importazione rifiutata")
    var plan = createPlan(planId, planName, nowIso, makeActive = false)
        ?: return OcrPlanImportResult(null, "Nome scheda mancante o non valido: importazione rifiutata, nessuna scheda creata")
    // Passo 363: gli esercizi con intestazione di giornata letta dall'OCR
    // vanno nella LORO giornata (ordine di prima apparizione); quelli senza
    // intestazione vanno nella giornata dichiarata in schermata. Etichette
    // duplicate (confronto senza maiuscole/spazi) = una sola giornata.
    val groups = linkedMapOf<String, MutableList<OcrImportedExercise>>()
    for (ex in exercises) {
        val label = ex.dayLabel?.trim()?.takeIf { it.isNotEmpty() } ?: dayLabel.trim()
        if (label.isEmpty()) {
            return OcrPlanImportResult(null, "Etichetta giornata mancante o non valida: importazione rifiutata, nessuna scheda creata")
        }
        val key = groups.keys.firstOrNull { it.equals(label, ignoreCase = true) } ?: label
        groups.getOrPut(key) { mutableListOf() } += ex
    }
    for ((label, dayExercises) in groups) {
        val dayIndex = plan.days.size
        plan = addDay(plan, label, nowIso)
        if (plan.days.size != dayIndex + 1) {
            return OcrPlanImportResult(null, "Etichetta giornata «$label» non valida: importazione rifiutata, nessuna scheda creata")
        }
        for (ex in dayExercises) {
            val before = plan.days[dayIndex].exercises.size
            plan = addExercise(plan, dayIndex, ex.name, ex.sets, ocrImportedTargetText(ex), ex.weightKg, ex.restSeconds, nowIso)
            if (plan.days[dayIndex].exercises.size != before + 1) {
                return OcrPlanImportResult(null,
                    "Esercizio «${ex.name}» rifiutato dalle regole scheda: importazione intera rifiutata, nessuna scheda parziale")
            }
            // Passi 368-369: RPE e «a cedimento» letti non hanno un campo dedicato nel
            // modello scheda: finiscono nelle note dell'esercizio appena aggiunto
            // («RPE 8 · a cedimento»), mai persi in silenzio.
            val notesText = ocrImportedNotesText(ex)
            if (notesText != null) {
                plan = plan.copy(days = plan.days.mapIndexed { di, d ->
                    if (di != dayIndex) d else d.copy(exercises = d.exercises.mapIndexed { ei, e ->
                        if (ei == before) e.copy(notes = notesText) else e
                    })
                })
            }
        }
    }
    if (ocrPlanAlreadyImported(existingPlans, plan)) {
        return OcrPlanImportResult(null,
            "Una scheda identica a «${plan.name}» (stesse giornate ed esercizi) e' gia' presente: " +
                "importazione rifiutata per evitare un doppione; se vuoi una seconda copia, cambia il nome della scheda")
    }
    return OcrPlanImportResult(plan, null)
}

/**
 * Revisione DOPO un'importazione riuscita (passo 400, fronte 2):
 * finora i candidati revisionati restavano attivi dopo l'import, e
 * un secondo tocco su «Importa» con un nome diverso aggirava la
 * guardia anti-doppione (la firma include il nome), creando una
 * seconda copia della stessa scheda cartacea. Ora l'importazione
 * riuscita CONSUMA la revisione: candidati e righe non riconosciute
 * si chiudono (liste vuote) e il testo lo dichiara; una nuova
 * importazione richiede una nuova lettura/revisione, e dai candidati
 * consumati buildPlanFromOcrImport rifiuta con motivo dichiarato.
 * Un'importazione RIFIUTATA non consuma nulla: la revisione resta
 * correggibile e ritentabile.
 */
data class OcrReviewAfterImport(
    val candidates: List<OcrCandidate>,
    val unrecognizedLines: List<String>,
    val text: String,
)

/** Stato della revisione dopo un import riuscito: chiusa e dichiarata, mai riutilizzabile in silenzio. */
fun consumeOcrReviewAfterImport(plan: WorkoutPlanRecord): OcrReviewAfterImport =
    OcrReviewAfterImport(
        candidates = emptyList(),
        unrecognizedLines = emptyList(),
        text = ocrPlanImportDoneText(plan) +
            " Revisione chiusa dopo l'importazione (passo 400): i candidati usati non restano attivi, " +
            "cosi' la stessa lettura non puo' creare una seconda scheda cambiando solo il nome; " +
            "per importare di nuovo serve una nuova lettura con revisione.",
    )

/** Testo di esito importazione scheda, onesto sul conteggio reale. */
fun ocrPlanImportDoneText(plan: WorkoutPlanRecord): String {
    val count = plan.days.sumOf { it.exercises.size }
    val days = if (plan.days.size > 1) " in ${plan.days.size} giornate" else ""
    return "Scheda «${plan.name}» creata dall'OCR con $count esercizi revisionati$days: " +
        "la trovi nelle schede di allenamento, non attiva finche' non la attivi tu."
}
