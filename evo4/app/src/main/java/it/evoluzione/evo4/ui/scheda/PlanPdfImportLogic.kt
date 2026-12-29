package it.evoluzione.evo4.ui.scheda

import it.evoluzione.evo4.data.model.PlanDayRecord
import it.evoluzione.evo4.data.model.PlanExerciseRecord
import it.evoluzione.evo4.data.model.WorkoutPlanRecord
import it.evoluzione.evo4.data.model.defaultSingleDumbbell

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

/**
 * Formato a COLONNE dei PDF veri di Nicola (guida gennaio 2027,
 * lotto 521): «Nome  6-10  150  2 | 3 | 3 | 3» = ripetizioni,
 * pausa in secondi (dichiarato nel PDF: «Le pause sono in secondi»),
 * poi le serie per ciascuna SETTIMANA 1..4. Le serie importate sono
 * quelle dell'ULTIMA settimana (regime pieno); la progressione
 * completa va nelle note dell'esercizio, mai persa in silenzio.
 * Un marcatore di colonna «S»/«T» (spinta/trazione) a inizio riga
 * viene tolto dal nome e conservato nelle note.
 */
private val columnExerciseRegex = Regex(
    """^(.+?)\s+(\d{1,2})\s*[-–]\s*(\d{1,2})(\s+per lato)?\s+(\d{1,4})\s+(\d{1,2})((?:\s*\|\s*\d{1,2})*)\s*$"""
)

private data class ColumnRow(
    val name: String, val reps: String, val restSeconds: Int,
    val sets: Int, val note: String?,
)

private fun parseColumnRow(line: String): ColumnRow? {
    val m = columnExerciseRegex.matchEntire(line) ?: return null
    var name = m.groupValues[1].trim().trimEnd('|').trim()
    if (name.contains(" | ")) {
        val head = name.substringBefore(" | ")
        val tail = name.substringAfter(" | ")
        if (tail.firstOrNull()?.isDigit() == true) name = head
    }
    val notes = mutableListOf<String>()
    // Marcatore spinta/trazione come token separato a inizio nome.
    val firstToken = name.substringBefore(' ')
    if ((firstToken == "S" || firstToken == "T") && name.length > 2) {
        notes += if (firstToken == "S") "spinta (S nel PDF)" else "trazione (T nel PDF)"
        name = name.substring(2).trim()
    }
    if (name.isEmpty() || name.none { it.isLetter() }) return null
    val weekSets = mutableListOf(m.groupValues[6].toInt())
    for (w in Regex("""\d{1,2}""").findAll(m.groupValues[7])) weekSets += w.value.toInt()
    if (weekSets.any { it !in 1..MAX_TARGET_SETS }) return null
    if (weekSets.size > 1 && weekSets.distinct().size > 1) {
        notes += "serie per settimana nel PDF: " + weekSets.joinToString("/")
    }
    if (m.groupValues[4].isNotBlank()) notes += "per lato"
    return ColumnRow(
        name = name,
        reps = "${m.groupValues[2]}-${m.groupValues[3]}",
        restSeconds = m.groupValues[5].toInt(),
        sets = weekSets.last(),
        note = notes.joinToString(" · ").takeIf { it.isNotEmpty() },
    )
}

private val skipPrefixes = listOf(
    "ATLETA", "ESERCIZIO", "MARGINE", "PROGRESSIONE", "RISCALDAMENTO",
    "NOTA", "PESI ", "SERIE X",
)

private fun isDayHeader(line: String): Boolean {
    val up = line.uppercase()
    if (exerciseRegex.matches(line)) return false
    if (parseColumnRow(line) != null) return false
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
        // Le righe di ESEMPIO (pagine «come leggere» dei PDF veri,
        // lotto 521) non sono esercizi: mai importarle come tali.
        if (up.startsWith("ESEMPIO")) { skipped++; continue }
        if (skipPrefixes.any { up.startsWith(it) } && !exerciseRegex.matches(line)) { skipped++; continue }
        if (isDayHeader(line)) {
            days.add(mutableListOf()); labels.add(dayLabel(line)); continue
        }
        val m = exerciseRegex.matchEntire(line)
        if (m == null) {
            // Formato a colonne dei PDF veri (lotto 521).
            val col = parseColumnRow(line)
            if (col == null) { skipped++; continue }
            ensureDay()
            days.last() += PlanExerciseRecord(
                position = days.last().size, exerciseName = col.name,
                targetSets = col.sets, targetReps = col.reps,
                targetWeightKg = null, restSeconds = col.restSeconds,
                notes = col.note,
                singleDumbbell = defaultSingleDumbbell(col.name),
            )
            continue
        }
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
            singleDumbbell = defaultSingleDumbbell(name),
        )
    }
    val kept = labels.indices.filter { days[it].isNotEmpty() }
    if (kept.isEmpty()) return null
    // DIFESA ANTI-RADDOPPIO (lotto 545, guasto provato sul file vero
    // nuova.pdf): se il testo in ingresso contenesse comunque una
    // giornata gia' vista — stessa etichetta E stessa sequenza di
    // esercizi (nome/serie/reps/pausa/note) — la seconda copia viene
    // scartata: un import non crea mai due giornate identiche.
    // Giornate con stessa etichetta ma esercizi diversi restano.
    val seenDaySignatures = mutableSetOf<String>()
    val deduped = kept.filter { src ->
        val signature = labels[src].lowercase() + "||" + days[src].joinToString("|") { e ->
            "${e.exerciseName}#${e.targetSets}#${e.targetReps}#${e.restSeconds}#${e.notes}"
        }
        seenDaySignatures.add(signature)
    }
    val plan = WorkoutPlanRecord(
        id = planId, name = planName.trim().ifEmpty { "Scheda importata" },
        notes = "Importata da PDF", isActive = false,
        createdAt = nowIso, updatedAt = nowIso,
        days = deduped.mapIndexed { i, src ->
            PlanDayRecord(position = i, label = labels[src], exercises = days[src])
        },
    )
    return PdfImportResult(
        plan = plan, daysFound = plan.days.size,
        exercisesFound = plan.days.sumOf { it.exercises.size }, skippedLines = skipped,
    )
}

/**
 * Nome della scheda importata dal NOME REALE del file scelto
 * (lotto 531): il picker prima passava sempre «Scheda importata» e
 * le schede importate erano indistinguibili tra loro — rilievo del
 * run 2026-12-25 07:03. Regole: si toglie l'estensione «.pdf»
 * (qualsiasi maiuscola), spazi ai bordi ripuliti, nome vuoto/nullo
 * o solo estensione -> ripiego «Scheda importata», lunghezza
 * massima 80 caratteri (mai un nome-fiume dal file system).
 */
fun importedPlanName(displayName: String?): String {
    var name = displayName?.trim().orEmpty()
    if (name.endsWith(".pdf", ignoreCase = true)) name = name.dropLast(4).trim()
    if (name.isEmpty()) return "Scheda importata"
    return name.take(80)
}

/**
 * Riepilogo onesto dell'import per la schermata Schede: dice SEMPRE
 * quante giornate/esercizi ha creato e dichiara i font senza mappa
 * caratteri (testo letto in codifica base, mai inventato).
 */
fun pdfImportSummary(result: PdfImportResult?, fontsWithoutMap: List<String> = emptyList()): String {
    val base = when (result) {
        null -> "Import non riuscito: nessun esercizio riconosciuto nel testo del PDF (PDF senza testo leggibile o formato diverso)"
        else -> "Scheda importata: ${result.daysFound} giornate · ${result.exercisesFound} esercizi" +
            if (result.skippedLines > 0) " · ${result.skippedLines} righe non riconosciute, ignorate" else ""
    }
    return if (fontsWithoutMap.isEmpty()) base
    else base + " · font senza mappa caratteri: " + fontsWithoutMap.joinToString(", ") +
        " (testo letto in codifica base)"
}
