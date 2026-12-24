package it.evoluzione.evo4.ui.scheda

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord

/**
 * Import scheda da testo (lotto 495, pacchetto Allenamento+Home punto A):
 * parsing AUTOMATICO del testo estratto dal PDF della scheda —
 * esercizi, serie x ripetizioni, pause — in una WorkoutPlanRecord
 * salvabile con la persistenza schede esistente.
 *
 * Formato riconosciuto (provato sul PDF reale di Nicola,
 * Scheda Ipertrofia Gennaio 2027, testo estratto dai flussi embedded):
 * - intestazione giornata: riga con giorno della settimana o «X - Y»
 *   in maiuscolo, es. «LUNEDI - GAMBE A», «VENERDI - PARTE SUPERIORE B»;
 * - riga esercizio: «Nome  3 x 6-10  150''  nota libera» — serie x reps
 *   obbligatori; pausa in secondi (150''), in minuti (2') o «120s»;
 *   il «*» finale del nome viene tolto (segnava l'ultima serie
 *   speciale) e dichiarato nelle note dell'esercizio;
 * - righe di contorno (titoli, colonne ESERCIZIO/SERIE/PAUSA, note
 *   MARGINE/PROGRESSIONE, riscaldamento) ignorate e CONTATE come
 *   saltate: mai trasformate in esercizi inventati.
 * Esercizi prima di qualsiasi intestazione -> giornata «Giorno 1».
 * Nessuna giornata/esercizio riconosciuto = import rifiutato (null),
 * dichiarato dal chiamante: mai una scheda vuota salvata come import.
 */
data class PdfImportResult(
    val plan: WorkoutPlanRecord,
    val daysFound: Int,
    val exercisesFound: Int,
    val skippedLines: Int,
)

private val WEEKDAYS = listOf(
    "LUNEDI", "LUNEDÌ", "MARTEDI", "MARTEDÌ", "MERCOLEDI", "MERCOLEDÌ",
    "GIOVEDI", "GIOVEDÌ", "VENERDI", "VENERDÌ", "SABATO", "DOMENICA",
)

private val exerciseRegex = Regex(
    """^(.+?)\s+(\d{1,2})\s*[x×]\s*(\d{1,3}(?:\s*[-–]\s*\d{1,3})?)\s*(?:(\d{1,4})\s*(''|"|″|')|(\d{1,4})\s*(?:s|sec))?\s*(.*)$"""
)

private val skipPrefixes = listOf(
    "ATLETA", "ESERCIZIO", "MARGINE", "PROGRESSIONE", "RISCALDAMENTO",
    "NOTA", "PESI ", "SERIE X",
)

private fun isDayHeader(line: String): Boolean {
    val up = line.uppercase()
    if (exerciseRegex.matches(line)) return false
    if (WEEKDAYS.any { up.startsWith(it) }) return true
    // «GAMBE A», «PARTE SUPERIORE B»: maiuscola, senza cifre, lunga >= 4.
    return line.length >= 4 && line == up && line.none { it.isDigit() } &&
        line.any { it.isLetter() } && !skipPrefixes.any { up.startsWith(it) }
}

private fun dayLabel(line: String): String =
    // Solo la prima colonna: a destra sulla stessa riga puo' esserci una nota.
    line.substringBefore(" | ").trim().replace(Regex("""\s+"""), " ")
        .lowercase().replaceFirstChar { it.uppercase() }

/** Pausa -> secondi: 150'' = 150; 2' = 120; 90s = 90. */
fun pauseSeconds(value: String, unit: String?): Int? {
    val n = value.toIntOrNull() ?: return null
    return when (unit) {
        "'" -> n * 60
        else -> n // '', ", ″, s/sec: gia' secondi
    }
}

fun parsePlanText(
    text: String, planId: String, planName: String, nowIso: String,
): PdfImportResult? {
    val days = mutableListOf<MutableList<PlanExerciseRecord>>()
    val labels = mutableListOf<String>()
    var skipped = 0
    fun ensureDay() {
        if (days.isEmpty()) { days.add(mutableListOf()); labels.add("Giorno 1") }
    }
    for (raw in text.lines()) {
        val line = raw.trim().replace(Regex("""\s+"""), " ")
        if (line.isEmpty()) continue
        val up = line.uppercase()
        if (skipPrefixes.any { up.startsWith(it) } && !exerciseRegex.matches(line)) { skipped++; continue }
        if (isDayHeader(line)) {
            days.add(mutableListOf()); labels.add(dayLabel(line)); continue
        }
        val m = exerciseRegex.matchEntire(line)
        if (m == null) { skipped++; continue }
        ensureDay()
        val rawName = m.groupValues[1].trim()
        val starred = rawName.trimEnd('|', ' ').endsWith("*")
        val name = rawName.trim().trimEnd('|', ' ', '*').trim()
        if (name.isEmpty()) { skipped++; continue }
        val sets = m.groupValues[2].toIntOrNull() ?: run { skipped++; continue }
        if (sets !in 1..MAX_TARGET_SETS) { skipped++; continue }
        val reps = m.groupValues[3].replace(Regex("""\s+"""), "")
        val rest = when {
            m.groupValues[4].isNotEmpty() -> pauseSeconds(m.groupValues[4], m.groupValues[5])
            m.groupValues[6].isNotEmpty() -> pauseSeconds(m.groupValues[6], "s")
            else -> null
        }
        val noteParts = mutableListOf<String>()
        m.groupValues[7].trim().removePrefix("|").trim()
            .takeIf { it.isNotEmpty() }?.let { noteParts += it }
        if (starred) noteParts += "ultima serie speciale (*)"
        days.last() += PlanExerciseRecord(
            position = days.last().size, exerciseName = name, targetSets = sets,
            targetReps = reps, targetWeightKg = null, restSeconds = rest,
            notes = noteParts.joinToString(" · ").takeIf { it.isNotEmpty() },
        )
    }
    val kept = labels.indices.filter { days[it].isNotEmpty() }
    if (kept.isEmpty()) return null
    val plan = WorkoutPlanRecord(
        id = planId, name = planName.trim().ifEmpty { "Scheda importata" },
        notes = "Importata da PDF", isActive = false,
        createdAt = nowIso, updatedAt = nowIso,
        days = kept.mapIndexed { i, src ->
            PlanDayRecord(position = i, label = labels[src], exercises = days[src])
        },
    )
    return PdfImportResult(
        plan = plan, daysFound = plan.days.size,
        exercisesFound = plan.days.sumOf { it.exercises.size }, skippedLines = skipped,
    )
}

/** Riepilogo onesto dell'import per la schermata Schede. */
fun pdfImportSummary(result: PdfImportResult?): String = when (result) {
    null -> "Import non riuscito: nessun esercizio riconosciuto nel testo del PDF (PDF senza testo leggibile o formato diverso)"
    else -> "Scheda importata: ${result.daysFound} giornate · ${result.exercisesFound} esercizi" +
        if (result.skippedLines > 0) " · ${result.skippedLines} righe non riconosciute, ignorate" else ""
}
