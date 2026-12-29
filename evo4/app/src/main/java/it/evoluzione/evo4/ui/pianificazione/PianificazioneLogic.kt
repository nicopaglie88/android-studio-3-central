package it.evoluzione.evo4.ui.pianificazione

import kotlin.math.floor

/**
 * Logica pura della PIANIFICAZIONE SETTIMANALE (checklist P1-10:
 * pianificazione settimanale, progressione carichi e deload).
 *
 * Regole oneste e deterministiche:
 * - ciclo di [cycleWeeks] settimane (2..8, default 4): l'ultima
 *   settimana del ciclo e' di scarico (deload); fuori range il ciclo
 *   viene rifiutato nella validazione, mai corretto in silenzio;
 * - progressione SOLO da esiti dichiarati dal chiamante (serie
 *   completate o no, settimane di stallo): nessun esito = nessun
 *   suggerimento di aumento, mai carichi inventati;
 * - deload ha precedenza su tutto: peso -10% arrotondato per difetto
 *   al mezzo kg e una serie in meno (minimo 1), motivo dichiarato;
 * - obiettivo completato (tutte le serie alle ripetizioni target):
 *   +2,5 kg dai 40 kg in su, +1,25 kg sotto (arrotondato al mezzo kg);
 *   a peso 0 (corpo libero) il suggerimento e' +1 ripetizione, mai un
 *   peso inventato;
 * - stallo dichiarato da 3 settimane senza completare: reset -5%
 *   arrotondato per difetto al mezzo kg, motivo dichiarato;
 * - negli altri casi il carico resta invariato, motivo dichiarato;
 * - 1RM e' una STIMA con formula di Epley, dichiarata come tale: non
 *   e' un massimale misurato e non viene mai presentata come tale;
 * - persistenza tollerante: righe corrotte o fuori range saltate,
 *   mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

const val DEFAULT_CYCLE_WEEKS: Int = 4
const val MIN_CYCLE_WEEKS: Int = 2
const val MAX_CYCLE_WEEKS: Int = 8
const val STALL_WEEKS_FOR_RESET: Int = 3

/** Carico di un esercizio nella settimana corrente, da esiti dichiarati. */
data class ExerciseLoad(
    val exerciseName: String,
    val weightKg: Double,
    val targetSets: Int,
    val targetReps: Int,
    val allSetsCompleted: Boolean,
    val weeksStalled: Int,
    /** Lotto 889 (scheda n. 9): peso del SINGOLO manubrio — il volume pianificato conta il doppio. */
    val singleDumbbell: Boolean = false,
)

/** Rifiuto dichiarato se un campo e' fuori range, altrimenti null. */
fun validateExerciseLoad(load: ExerciseLoad): String? {
    if (load.exerciseName.trim().isEmpty()) return "Nome esercizio mancante"
    if (load.weightKg.isNaN() || load.weightKg.isInfinite() || load.weightKg < 0.0) {
        return "Peso non valido per ${load.exerciseName.trim()}"
    }
    if (load.targetSets !in 1..20) return "Serie fuori intervallo (1-20) per ${load.exerciseName.trim()}"
    if (load.targetReps !in 1..100) return "Ripetizioni fuori intervallo (1-100) per ${load.exerciseName.trim()}"
    if (load.weeksStalled < 0) return "Settimane di stallo non valide per ${load.exerciseName.trim()}"
    return null
}

fun isValidCycle(cycleWeeks: Int): Boolean = cycleWeeks in MIN_CYCLE_WEEKS..MAX_CYCLE_WEEKS

/** Settimana (1-based) di scarico: l'ultima di ogni ciclo. Indice non valido = false dichiarato dal chiamante. */
fun isDeloadWeek(weekIndex: Int, cycleWeeks: Int = DEFAULT_CYCLE_WEEKS): Boolean {
    if (weekIndex < 1 || !isValidCycle(cycleWeeks)) return false
    return weekIndex % cycleWeeks == 0
}

/** Posizione 1-based dentro il ciclo, o null se indice/ciclo non validi. */
fun weekInCycle(weekIndex: Int, cycleWeeks: Int = DEFAULT_CYCLE_WEEKS): Int? {
    if (weekIndex < 1 || !isValidCycle(cycleWeeks)) return null
    return (weekIndex - 1) % cycleWeeks + 1
}

/** Arrotonda per difetto al mezzo kg (i dischi si caricano a passi reali). */
fun roundDownToHalfKg(weightKg: Double): Double = floor(weightKg * 2.0) / 2.0

/** Arrotonda al mezzo kg piu' vicino. */
fun roundToHalfKg(weightKg: Double): Double = floor(weightKg * 2.0 + 0.5) / 2.0

data class ProgressionSuggestion(
    val exerciseName: String,
    val suggestedWeightKg: Double,
    val suggestedSets: Int,
    val suggestedReps: Int,
    val reason: String,
)

/**
 * Suggerimento per la settimana successiva. Precedenza dichiarata:
 * deload > completato > stallo >= [STALL_WEEKS_FOR_RESET] > mantieni.
 * Un carico non valido produce null: nessun suggerimento su dati rifiutati.
 */
fun suggestNextLoad(
    load: ExerciseLoad,
    deloadWeek: Boolean,
): ProgressionSuggestion? {
    if (validateExerciseLoad(load) != null) return null
    val name = load.exerciseName.trim()
    return when {
        deloadWeek -> ProgressionSuggestion(
            exerciseName = name,
            suggestedWeightKg = roundDownToHalfKg(load.weightKg * 0.90),
            suggestedSets = maxOf(1, load.targetSets - 1),
            suggestedReps = load.targetReps,
            reason = "Settimana di scarico (deload): carico -10% e una serie in meno per recuperare",
        )
        load.allSetsCompleted && load.weightKg == 0.0 -> ProgressionSuggestion(
            exerciseName = name,
            suggestedWeightKg = 0.0,
            suggestedSets = load.targetSets,
            suggestedReps = load.targetReps + 1,
            reason = "Obiettivo completato a corpo libero: +1 ripetizione, nessun peso inventato",
        )
        load.allSetsCompleted -> {
            val step = if (load.weightKg >= 40.0) 2.5 else 1.25
            ProgressionSuggestion(
                exerciseName = name,
                suggestedWeightKg = roundToHalfKg(load.weightKg + step),
                suggestedSets = load.targetSets,
                suggestedReps = load.targetReps,
                reason = "Obiettivo completato in tutte le serie: progressione di ${formatKg(step)} kg",
            )
        }
        load.weeksStalled >= STALL_WEEKS_FOR_RESET -> ProgressionSuggestion(
            exerciseName = name,
            suggestedWeightKg = roundDownToHalfKg(load.weightKg * 0.95),
            suggestedSets = load.targetSets,
            suggestedReps = load.targetReps,
            reason = "Stallo dichiarato da ${load.weeksStalled} settimane: reset -5% per ripartire",
        )
        else -> ProgressionSuggestion(
            exerciseName = name,
            suggestedWeightKg = load.weightKg,
            suggestedSets = load.targetSets,
            suggestedReps = load.targetReps,
            reason = "Obiettivo non ancora completato: carico invariato, nessun aumento senza esito",
        )
    }
}

/** Tonnellaggio dichiarato di un esercizio: peso x serie x ripetizioni (0 a corpo libero);
 *  col flag singolo-manubrio (lotto 889) il peso e' per mano e il volume raddoppia. */
fun volumeLoadKg(load: ExerciseLoad): Double =
    if (validateExerciseLoad(load) != null) 0.0
    else load.weightKg * load.targetSets * load.targetReps * (if (load.singleDumbbell) 2.0 else 1.0)

/**
 * Stima 1RM con formula di Epley. Null se i dati non sono validi o le
 * ripetizioni superano 30 (oltre, la stima non e' attendibile e viene
 * rifiutata invece di presentare un numero fuorviante).
 */
fun estimateOneRepMaxKg(weightKg: Double, reps: Int): Double? {
    if (weightKg.isNaN() || weightKg.isInfinite() || weightKg <= 0.0) return null
    if (reps !in 1..30) return null
    if (reps == 1) return weightKg
    return roundToHalfKg(weightKg * (1.0 + reps / 30.0))
}

/** Peso con virgola italiana e senza zeri inutili: 82.5 -> "82,5". */
fun formatKg(value: Double): String =
    if (value == floor(value) && !value.isInfinite()) {
        value.toLong().toString()
    } else {
        value.toString().replace('.', ',').trimEnd('0').trimEnd(',')
    }

// --- Settimana ---

data class WeekSchedule(
    val weekIndex: Int,
    val weekInCycle: Int?,
    val isDeload: Boolean,
    val dayLabels: List<String>,
    val statusText: String,
)

fun buildWeekSchedule(
    dayLabels: List<String>,
    weekIndex: Int,
    cycleWeeks: Int = DEFAULT_CYCLE_WEEKS,
): WeekSchedule {
    val labels = dayLabels.map { it.trim() }.filter { it.isNotEmpty() }
    val inCycle = weekInCycle(weekIndex, cycleWeeks)
    val deload = isDeloadWeek(weekIndex, cycleWeeks)
    val status = when {
        inCycle == null -> "Settimana o ciclo non validi: nessuna pianificazione mostrata"
        labels.isEmpty() -> "Nessuna giornata pianificata in questa settimana"
        deload -> "Settimana $weekIndex (scarico, ultima del ciclo di $cycleWeeks): ${labels.size} giornate pianificate"
        else -> "Settimana $weekIndex ($inCycle di $cycleWeeks del ciclo): ${labels.size} giornate pianificate"
    }
    return WeekSchedule(weekIndex, inCycle, deload, labels, status)
}

// --- Stato schermata (preparazione, onesto) ---

data class PianificazioneState(
    val statusText: String,
    val exerciseCount: Int,
    val totalVolumeKg: Double,
    val suggestions: List<ProgressionSuggestion>,
    val note: String,
)

fun buildPianificazioneState(
    loads: List<ExerciseLoad>,
    weekIndex: Int,
    cycleWeeks: Int = DEFAULT_CYCLE_WEEKS,
): PianificazioneState {
    val valid = loads.filter { validateExerciseLoad(it) == null }
    val deload = isDeloadWeek(weekIndex, cycleWeeks)
    val suggestions = valid.mapNotNull { suggestNextLoad(it, deload) }
    return PianificazioneState(
        statusText = if (loads.isEmpty()) {
            "Nessun esercizio pianificato: nessun carico o suggerimento mostrato"
        } else {
            "${valid.size} esercizi pianificati per la settimana $weekIndex" +
                if (deload) " (settimana di scarico)" else ""
        },
        exerciseCount = valid.size,
        totalVolumeKg = valid.sumOf { volumeLoadKg(it) },
        suggestions = suggestions,
        note = "I suggerimenti derivano solo dagli esiti dichiarati (serie completate e stallo); " +
            "la stima 1RM usa la formula di Epley e non e' un massimale misurato.",
    )
}

// --- Collegamento giornate <-> schede (passo 79) ---

/**
 * Giornata di una scheda locale, come la passa il chiamante dai record
 * Room (WorkoutPlanRecord/PlanDayRecord): questa logica non legge Room,
 * riceve solo fatti gia' letti e li ordina in modo deterministico.
 */
data class PlannedDay(
    val planName: String,
    val dayLabel: String,
    val exerciseCount: Int,
)

data class LinkedWeek(
    val schedule: WeekSchedule,
    val days: List<PlannedDay>,
    val skippedCount: Int,
    val duplicateCount: Int,
    val totalExercises: Int,
    val note: String,
)

/**
 * Costruisce la settimana dalle giornate reali delle schede:
 * - righe con nome scheda o etichetta vuoti, o conteggio esercizi
 *   negativo, sono SCARTATE e conteggiate (mai corrette in silenzio);
 * - duplicati (stessa scheda + stessa etichetta, confronto senza
 *   maiuscole) tenuti una sola volta e conteggiati come duplicati;
 * - l'ordine resta quello dichiarato dal chiamante (posizione nelle
 *   schede), nessun riordino inventato;
 * - etichette mostrate: solo l'etichetta giornata se le giornate
 *   vengono da una sola scheda, «Scheda · Giornata» se da piu' schede,
 *   cosi' l'origine di ogni giornata e' sempre leggibile;
 * - nessuna giornata valida = schedule onesto «Nessuna giornata
 *   pianificata», mai giornate simulate.
 */
fun buildLinkedWeek(
    days: List<PlannedDay>,
    weekIndex: Int,
    cycleWeeks: Int = DEFAULT_CYCLE_WEEKS,
): LinkedWeek {
    val seen = mutableSetOf<String>()
    val kept = mutableListOf<PlannedDay>()
    var skipped = 0
    var duplicates = 0
    days.forEach { raw ->
        val day = PlannedDay(raw.planName.trim(), raw.dayLabel.trim(), raw.exerciseCount)
        if (day.planName.isEmpty() || day.dayLabel.isEmpty() || day.exerciseCount < 0) {
            skipped++
            return@forEach
        }
        val key = day.planName.lowercase() + "|" + day.dayLabel.lowercase()
        if (!seen.add(key)) {
            duplicates++
            return@forEach
        }
        kept += day
    }
    val multiPlan = kept.map { it.planName.lowercase() }.distinct().size > 1
    val labels = kept.map { if (multiPlan) "${it.planName} · ${it.dayLabel}" else it.dayLabel }
    return LinkedWeek(
        schedule = buildWeekSchedule(labels, weekIndex, cycleWeeks),
        days = kept,
        skippedCount = skipped,
        duplicateCount = duplicates,
        totalExercises = kept.sumOf { it.exerciseCount },
        note = when {
            kept.isEmpty() ->
                "Nessuna giornata collegata: le schede locali non dichiarano giornate valide, nessuna giornata simulata."
            skipped > 0 || duplicates > 0 ->
                "Giornate dalle schede locali: $skipped scartate (dati incompleti) e $duplicates duplicate, conteggi dichiarati e mai corretti in silenzio."
            else ->
                "Giornate lette dalle schede locali, nell'ordine dichiarato dalle schede."
        },
    )
}

// --- Stato schermata (passo 77) e salvataggio ---

data class PianificazioneUiState(
    val loads: List<ExerciseLoad>,
    val weekIndex: Int,
    val cycleWeeks: Int,
    val schedule: WeekSchedule,
    val base: PianificazioneState,
    val linked: LinkedWeek = buildLinkedWeek(emptyList(), 1, DEFAULT_CYCLE_WEEKS),
    val savedMessage: String? = null,
)

/**
 * Stato schermata (passo 80): le giornate della settimana vengono
 * dalle schede Room locali via [plannedDays] (fatti gia' letti dal
 * chiamante, in app da EvoRepository.plannedDays) e passano da
 * buildLinkedWeek: schedule e nota dichiarano scarti/duplicati e,
 * senza schede, il vuoto onesto «Nessuna giornata pianificata» —
 * mai giornate simulate. Carichi e suggerimenti vengono solo dai
 * carichi reali salvati.
 */
fun buildPianificazioneUiState(
    loads: List<ExerciseLoad>,
    weekIndex: Int = 1,
    cycleWeeks: Int = DEFAULT_CYCLE_WEEKS,
    plannedDays: List<PlannedDay> = emptyList(),
): PianificazioneUiState {
    val linked = buildLinkedWeek(plannedDays, weekIndex, cycleWeeks)
    return PianificazioneUiState(
        loads = loads,
        weekIndex = weekIndex,
        cycleWeeks = cycleWeeks,
        schedule = linked.schedule,
        base = buildPianificazioneState(loads, weekIndex, cycleWeeks),
        linked = linked,
    )
}

data class LoadsResult(val loads: List<ExerciseLoad>, val reason: String?)

/** Aggiunge un carico: validazione dichiarata, rifiuto = nessun doppione/invenzione. */
fun addExerciseLoad(loads: List<ExerciseLoad>, load: ExerciseLoad): LoadsResult {
    val reason = validateExerciseLoad(load)
    if (reason != null) return LoadsResult(loads, reason)
    return LoadsResult(loads + load.copy(exerciseName = load.exerciseName.trim()), null)
}

/** Rimuove un carico per posizione: posizione non valida = rifiuto dichiarato. */
fun removeExerciseLoad(loads: List<ExerciseLoad>, position: Int): LoadsResult {
    if (position !in loads.indices) return LoadsResult(loads, "Esercizio non trovato: nessun carico rimosso")
    return LoadsResult(loads.filterIndexed { i, _ -> i != position }, null)
}

/** Archivio grezzo dei carichi (in app: SharedPreferences; host: in memoria). */
interface PianificazioneStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Salvataggio: persiste la serializzazione completa dei carichi e ritorna lo stato col messaggio. */
fun persistExerciseLoads(
    store: PianificazioneStore,
    loads: List<ExerciseLoad>,
    weekIndex: Int = 1,
    cycleWeeks: Int = DEFAULT_CYCLE_WEEKS,
    message: String = "Carichi salvati su questo dispositivo",
    plannedDays: List<PlannedDay> = emptyList(),
): PianificazioneUiState {
    store.writeRaw(serializeExerciseLoads(loads))
    return buildPianificazioneUiState(loads, weekIndex, cycleWeeks, plannedDays).copy(savedMessage = message)
}

// --- Persistenza locale (serializzazione tollerante) ---

/**
 * Serializzazione deterministica, un esercizio per riga:
 * nome|pesoKg|serie|ripetizioni|completato(0/1)|settimaneStallo|singoloManubrio(0/1).
 * Il settimo campo e' del lotto 889: le righe vecchie a 6 campi si
 * leggono ancora (flag spento), mai scartate.
 */
fun serializeExerciseLoads(loads: List<ExerciseLoad>): String =
    loads.joinToString("\n") { l ->
        listOf(
            l.exerciseName.replace("|", " ").replace("\n", " ").trim(),
            l.weightKg.toString(),
            l.targetSets.toString(),
            l.targetReps.toString(),
            if (l.allSetsCompleted) "1" else "0",
            l.weeksStalled.toString(),
            if (l.singleDumbbell) "1" else "0",
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, numeri non validi o carichi che
 * non superano validateExerciseLoad saltati; mai voci inventate.
 */
fun parseExerciseLoads(raw: String?): List<ExerciseLoad> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<ExerciseLoad>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 6 && p.size != 7) return@forEach
        val weight = p[1].trim().toDoubleOrNull() ?: return@forEach
        val sets = p[2].trim().toIntOrNull() ?: return@forEach
        val reps = p[3].trim().toIntOrNull() ?: return@forEach
        val stalled = p[5].trim().toIntOrNull() ?: return@forEach
        val load = ExerciseLoad(
            exerciseName = p[0].trim(),
            weightKg = weight,
            targetSets = sets,
            targetReps = reps,
            allSetsCompleted = p[4].trim() == "1",
            weeksStalled = stalled,
            singleDumbbell = p.getOrNull(6)?.trim() == "1",
        )
        if (validateExerciseLoad(load) != null) return@forEach
        out += load
    }
    return out
}
