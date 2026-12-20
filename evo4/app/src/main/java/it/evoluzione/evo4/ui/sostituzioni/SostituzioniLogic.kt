package it.evoluzione.evo4.ui.sostituzioni

import it.evoluzione.evo4.ui.pianificazione.estimateOneRepMaxKg
import it.evoluzione.evo4.ui.pianificazione.formatKg

/**
 * Logica pura delle SOSTITUZIONI ESERCIZI e dello STORICO 1RM/VOLUME
 * (checklist P1-11: sostituzione esercizi e storico 1RM/volume).
 *
 * Regole oneste e deterministiche:
 * - una sostituzione e' proposta SOLO tra esercizi dello stesso gruppo
 *   muscolare dichiarato: mai un esercizio di un altro gruppo spacciato
 *   per equivalente, mai l'esercizio stesso proposto come sostituto;
 * - se il chiamante dichiara l'attrezzatura disponibile, i candidati
 *   con altra attrezzatura sono esclusi e conteggiati; senza
 *   dichiarazione nessun filtro viene inventato;
 * - ordine deterministico dei candidati: stessa attrezzatura
 *   dell'originale prima, poi nome in ordine alfabetico;
 * - nessuna sostituzione possibile = elenco vuoto con motivo
 *   dichiarato, mai un sostituto inventato;
 * - l'applicazione della sostituzione in un elenco richiede originale
 *   presente e sostituto non gia' presente (duplicato rifiutato);
 * - lo storico prestazioni usa SOLO voci dichiarate dal chiamante:
 *   volume = peso x serie x ripetizioni (0 dichiarato a corpo libero);
 *   la 1RM e' la STIMA di Epley di Pianificazione (stessa formula, non
 *   un massimale misurato) e il record personale e' la voce con stima
 *   piu' alta, a parita' la piu' vecchia (deterministico);
 * - persistenza tollerante: righe corrotte o fuori range saltate,
 *   mai voci inventate.
 * Nessuna rete, nessun Android API in questo file.
 */

enum class MuscleGroup { PETTO, SCHIENA, GAMBE, SPALLE, BRACCIA, CORE, ALTRO }

enum class Equipment { BILANCIERE, MANUBRI, MACCHINA, CAVI, KETTLEBELL, CORPO_LIBERO, ALTRO }

fun muscleGroupLabel(group: MuscleGroup): String = when (group) {
    MuscleGroup.PETTO -> "Petto"
    MuscleGroup.SCHIENA -> "Schiena"
    MuscleGroup.GAMBE -> "Gambe"
    MuscleGroup.SPALLE -> "Spalle"
    MuscleGroup.BRACCIA -> "Braccia"
    MuscleGroup.CORE -> "Core"
    MuscleGroup.ALTRO -> "Altro"
}

fun equipmentLabel(equipment: Equipment): String = when (equipment) {
    Equipment.BILANCIERE -> "Bilanciere"
    Equipment.MANUBRI -> "Manubri"
    Equipment.MACCHINA -> "Macchina"
    Equipment.CAVI -> "Cavi"
    Equipment.KETTLEBELL -> "Kettlebell"
    Equipment.CORPO_LIBERO -> "Corpo libero"
    Equipment.ALTRO -> "Altro"
}

/** Profilo di un esercizio del catalogo dichiarato dal chiamante. */
data class ExerciseProfile(
    val name: String,
    val muscleGroup: MuscleGroup,
    val equipment: Equipment,
)

/** Rifiuto dichiarato se un profilo non e' valido, altrimenti null. */
fun validateExerciseProfile(profile: ExerciseProfile): String? {
    if (profile.name.trim().isEmpty()) return "Nome esercizio mancante"
    if (profile.name.trim().length > 60) return "Nome esercizio troppo lungo (max 60)"
    return null
}

data class SubstitutionResult(
    val candidates: List<ExerciseProfile>,
    val excludedByEquipment: Int,
    val reason: String,
)

/**
 * Candidati sostituti per [originalName]: stesso gruppo muscolare
 * dell'originale trovato nel catalogo, originale escluso, filtro
 * attrezzatura solo se [availableEquipment] e' dichiarato (non null).
 * Originale assente dal catalogo = nessun candidato, motivo dichiarato.
 */
fun suggestSubstitutes(
    originalName: String,
    catalog: List<ExerciseProfile>,
    availableEquipment: Set<Equipment>? = null,
): SubstitutionResult {
    val valid = catalog.filter { validateExerciseProfile(it) == null }
        .map { it.copy(name = it.name.trim()) }
    val original = valid.firstOrNull { it.name.equals(originalName.trim(), ignoreCase = true) }
        ?: return SubstitutionResult(
            emptyList(), 0,
            "Esercizio «${originalName.trim()}» non presente nel catalogo dichiarato: nessuna sostituzione proposta",
        )
    val sameGroup = valid.filter {
        it.muscleGroup == original.muscleGroup && !it.name.equals(original.name, ignoreCase = true)
    }
    val kept = if (availableEquipment == null) sameGroup else sameGroup.filter { it.equipment in availableEquipment }
    val excluded = sameGroup.size - kept.size
    val ordered = kept.sortedWith(
        compareByDescending<ExerciseProfile> { it.equipment == original.equipment }
            .thenBy { it.name.lowercase() },
    )
    return SubstitutionResult(
        candidates = ordered,
        excludedByEquipment = excluded,
        reason = when {
            ordered.isNotEmpty() ->
                "${ordered.size} sostituzioni per ${muscleGroupLabel(original.muscleGroup)} dallo stesso gruppo muscolare" +
                    if (excluded > 0) "; $excluded escluse per attrezzatura non disponibile" else ""
            sameGroup.isEmpty() ->
                "Nessun altro esercizio di ${muscleGroupLabel(original.muscleGroup)} nel catalogo dichiarato: nessuna sostituzione inventata"
            else ->
                "Sostituzioni di ${muscleGroupLabel(original.muscleGroup)} esistenti ma tutte escluse per attrezzatura non disponibile ($excluded)"
        },
    )
}

data class ReplaceResult(val names: List<String>, val reason: String?)

/**
 * Applica una sostituzione a un elenco di nomi esercizio: originale
 * assente, sostituto vuoto o sostituto gia' presente nell'elenco =
 * rifiuto dichiarato e elenco invariato.
 */
fun applySubstitution(names: List<String>, fromName: String, toName: String): ReplaceResult {
    val from = fromName.trim()
    val to = toName.trim()
    if (to.isEmpty()) return ReplaceResult(names, "Sostituto mancante: nessuna sostituzione applicata")
    val index = names.indexOfFirst { it.trim().equals(from, ignoreCase = true) }
    if (index < 0) return ReplaceResult(names, "Esercizio «$from» non presente nell'elenco: nessuna sostituzione applicata")
    if (names.any { it.trim().equals(to, ignoreCase = true) && !it.trim().equals(from, ignoreCase = true) }) {
        return ReplaceResult(names, "«$to» e' gia' presente nell'elenco: duplicato rifiutato")
    }
    return ReplaceResult(names.mapIndexed { i, n -> if (i == index) to else n }, null)
}

// --- Storico prestazioni: 1RM stimata e volume ---

/** Una prestazione dichiarata dal chiamante (da sedute reali gia' lette). */
data class PerformanceEntry(
    val exerciseName: String,
    val epochDay: Long,
    val weightKg: Double,
    val sets: Int,
    val reps: Int,
)

/** Rifiuto dichiarato se una prestazione non e' valida, altrimenti null. */
fun validatePerformanceEntry(entry: PerformanceEntry): String? {
    if (entry.exerciseName.trim().isEmpty()) return "Nome esercizio mancante"
    if (entry.epochDay <= 0L) return "Giorno non valido per ${entry.exerciseName.trim()}"
    if (entry.weightKg.isNaN() || entry.weightKg.isInfinite() || entry.weightKg < 0.0) {
        return "Peso non valido per ${entry.exerciseName.trim()}"
    }
    if (entry.sets !in 1..50) return "Serie fuori intervallo (1-50) per ${entry.exerciseName.trim()}"
    if (entry.reps !in 1..100) return "Ripetizioni fuori intervallo (1-100) per ${entry.exerciseName.trim()}"
    return null
}

/** Volume di una prestazione: peso x serie x ripetizioni (0 dichiarato a corpo libero). */
fun performanceVolumeKg(entry: PerformanceEntry): Double =
    if (validatePerformanceEntry(entry) != null) 0.0 else entry.weightKg * entry.sets * entry.reps

/** Stima 1RM Epley della prestazione, o null se non stimabile (peso 0 o dati invalidi). */
fun performanceOneRepMaxKg(entry: PerformanceEntry): Double? {
    if (validatePerformanceEntry(entry) != null) return null
    return estimateOneRepMaxKg(entry.weightKg, entry.reps)
}

data class ExerciseHistory(
    val exerciseName: String,
    val entries: List<PerformanceEntry>,
    val totalVolumeKg: Double,
    val bestOneRepMaxKg: Double?,
    val personalRecord: PerformanceEntry?,
    val statusText: String,
)

/**
 * Storico di un esercizio: sole voci valide con quel nome (confronto
 * senza maiuscole), ordinate per giorno crescente; record personale =
 * stima 1RM piu' alta, a parita' la voce piu' vecchia; nessuna voce =
 * stato vuoto onesto, nessun numero inventato.
 */
fun buildExerciseHistory(entries: List<PerformanceEntry>, exerciseName: String): ExerciseHistory {
    val name = exerciseName.trim()
    val mine = entries.filter {
        validatePerformanceEntry(it) == null && it.exerciseName.trim().equals(name, ignoreCase = true)
    }.sortedWith(compareBy<PerformanceEntry> { it.epochDay }.thenBy { it.weightKg })
    var best: Double? = null
    var record: PerformanceEntry? = null
    mine.forEach { entry ->
        val estimate = performanceOneRepMaxKg(entry) ?: return@forEach
        if (best == null || estimate > best!!) {
            best = estimate
            record = entry
        }
    }
    return ExerciseHistory(
        exerciseName = name,
        entries = mine,
        totalVolumeKg = mine.sumOf { performanceVolumeKg(it) },
        bestOneRepMaxKg = best,
        personalRecord = record,
        statusText = when {
            name.isEmpty() -> "Esercizio non indicato: nessuno storico mostrato"
            mine.isEmpty() -> "Nessuna prestazione registrata per «$name»: nessuno storico inventato"
            best == null -> "${mine.size} prestazioni per «$name», tutte a corpo libero: volume e 1RM non calcolabili in kg"
            else -> "${mine.size} prestazioni per «$name»: 1RM stimata migliore ${formatKg(best!!)} kg (stima Epley, non massimale misurato)"
        },
    )
}

data class SostituzioniState(
    val statusText: String,
    val exerciseNames: List<String>,
    val totalVolumeKg: Double,
    val note: String,
)

/** Stato onesto dell'area: nomi con almeno una prestazione valida e volume totale dai soli dati reali. */
fun buildSostituzioniState(entries: List<PerformanceEntry>): SostituzioniState {
    val valid = entries.filter { validatePerformanceEntry(it) == null }
    val names = valid.map { it.exerciseName.trim() }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }
    return SostituzioniState(
        statusText = if (valid.isEmpty()) {
            "Nessuna prestazione registrata: sostituzioni e storico 1RM/volume restano vuoti, nulla di inventato"
        } else {
            "Storico prestazioni: ${valid.size} voci su ${names.size} esercizi"
        },
        exerciseNames = names,
        totalVolumeKg = valid.sumOf { performanceVolumeKg(it) },
        note = "La 1RM e' sempre una stima con formula di Epley, dichiarata come tale; " +
            "le sostituzioni propongono solo esercizi dello stesso gruppo muscolare dichiarato.",
    )
}

// --- Catalogo dichiarato nell'app e stato schermata (passo 84) ---

/**
 * Catalogo esercizi DICHIARATO in codice: e' la sola base delle
 * sostituzioni proposte. Gruppi/attrezzature sono quelli scritti qui;
 * un esercizio fuori catalogo non riceve sostituti inventati.
 */
val DEFAULT_EXERCISE_CATALOG: List<ExerciseProfile> = listOf(
    ExerciseProfile("Panca piana", MuscleGroup.PETTO, Equipment.BILANCIERE),
    ExerciseProfile("Panca inclinata manubri", MuscleGroup.PETTO, Equipment.MANUBRI),
    ExerciseProfile("Croci manubri", MuscleGroup.PETTO, Equipment.MANUBRI),
    ExerciseProfile("Chest press", MuscleGroup.PETTO, Equipment.MACCHINA),
    ExerciseProfile("Dip alle parallele", MuscleGroup.PETTO, Equipment.CORPO_LIBERO),
    ExerciseProfile("Trazioni", MuscleGroup.SCHIENA, Equipment.CORPO_LIBERO),
    ExerciseProfile("Rematore bilanciere", MuscleGroup.SCHIENA, Equipment.BILANCIERE),
    ExerciseProfile("Rematore manubrio", MuscleGroup.SCHIENA, Equipment.MANUBRI),
    ExerciseProfile("Lat machine", MuscleGroup.SCHIENA, Equipment.MACCHINA),
    ExerciseProfile("Squat", MuscleGroup.GAMBE, Equipment.BILANCIERE),
    ExerciseProfile("Stacco rumeno", MuscleGroup.GAMBE, Equipment.BILANCIERE),
    ExerciseProfile("Affondi manubri", MuscleGroup.GAMBE, Equipment.MANUBRI),
    ExerciseProfile("Leg press", MuscleGroup.GAMBE, Equipment.MACCHINA),
    ExerciseProfile("Military press", MuscleGroup.SPALLE, Equipment.BILANCIERE),
    ExerciseProfile("Alzate laterali", MuscleGroup.SPALLE, Equipment.MANUBRI),
    ExerciseProfile("Shoulder press", MuscleGroup.SPALLE, Equipment.MACCHINA),
    ExerciseProfile("Curl bilanciere", MuscleGroup.BRACCIA, Equipment.BILANCIERE),
    ExerciseProfile("Curl manubri", MuscleGroup.BRACCIA, Equipment.MANUBRI),
    ExerciseProfile("Pushdown ai cavi", MuscleGroup.BRACCIA, Equipment.CAVI),
    ExerciseProfile("Plank", MuscleGroup.CORE, Equipment.CORPO_LIBERO),
    ExerciseProfile("Crunch", MuscleGroup.CORE, Equipment.CORPO_LIBERO),
    ExerciseProfile("Crunch ai cavi", MuscleGroup.CORE, Equipment.CAVI),
)

data class SostituzioniUiState(
    val entries: List<PerformanceEntry>,
    val base: SostituzioniState,
    val selectedExercise: String,
    val history: ExerciseHistory,
    val substitution: SubstitutionResult,
    val savedMessage: String? = null,
)

/**
 * Stato schermata: esercizio selezionato = quello richiesto se
 * presente tra prestazioni registrate o catalogo dichiarato, altrimenti
 * il primo con prestazioni; senza prestazioni e senza selezione, vuoto
 * onesto (nessuno storico o sostituto inventato). Storico e candidati
 * vengono solo dalle funzioni pure sopra.
 */
fun buildSostituzioniUiState(
    entries: List<PerformanceEntry>,
    selectedExercise: String? = null,
    catalog: List<ExerciseProfile> = DEFAULT_EXERCISE_CATALOG,
): SostituzioniUiState {
    val base = buildSostituzioniState(entries)
    val requested = selectedExercise?.trim().orEmpty()
    val known = base.exerciseNames + catalog.map { it.name }
    val selected = when {
        requested.isNotEmpty() && known.any { it.equals(requested, ignoreCase = true) } ->
            known.first { it.equals(requested, ignoreCase = true) }
        base.exerciseNames.isNotEmpty() -> base.exerciseNames.first()
        else -> ""
    }
    return SostituzioniUiState(
        entries = entries,
        base = base,
        selectedExercise = selected,
        history = buildExerciseHistory(entries, selected),
        substitution = if (selected.isEmpty()) {
            SubstitutionResult(emptyList(), 0, "Nessun esercizio selezionato: nessuna sostituzione proposta")
        } else {
            suggestSubstitutes(selected, catalog)
        },
    )
}

data class EntriesResult(val entries: List<PerformanceEntry>, val reason: String?)

/** Aggiunge una prestazione: validazione dichiarata, rifiuto = elenco invariato. */
fun addPerformanceEntry(entries: List<PerformanceEntry>, entry: PerformanceEntry): EntriesResult {
    val reason = validatePerformanceEntry(entry)
    if (reason != null) return EntriesResult(entries, reason)
    return EntriesResult(entries + entry.copy(exerciseName = entry.exerciseName.trim()), null)
}

/** Rimuove una prestazione per posizione nell'elenco completo: posizione non valida = rifiuto dichiarato. */
fun removePerformanceEntry(entries: List<PerformanceEntry>, position: Int): EntriesResult {
    if (position !in entries.indices) return EntriesResult(entries, "Prestazione non trovata: nessuna voce rimossa")
    return EntriesResult(entries.filterIndexed { i, _ -> i != position }, null)
}

/** Archivio grezzo delle prestazioni (in app: SharedPreferences; host: in memoria). */
interface SostituzioniStore {
    fun readRaw(): String?
    fun writeRaw(raw: String)
}

/** Salvataggio: persiste la serializzazione completa e ritorna lo stato col messaggio. */
fun persistPerformanceEntries(
    store: SostituzioniStore,
    entries: List<PerformanceEntry>,
    message: String = "Prestazioni salvate su questo dispositivo",
    selectedExercise: String? = null,
): SostituzioniUiState {
    store.writeRaw(serializePerformanceEntries(entries))
    return buildSostituzioniUiState(entries, selectedExercise).copy(savedMessage = message)
}

/** Data AAAA-MM-GG o GG/MM/AAAA -> epoch day; non valida o fuori 1..100000 = null. */
fun parsePerformanceDay(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty()) return null
    val date = runCatching { java.time.LocalDate.parse(t) }.getOrNull()
        ?: runCatching {
            java.time.LocalDate.parse(t, java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        }.getOrNull()
        ?: return null
    val day = date.toEpochDay()
    return if (day in 1L..100000L) day else null
}

/** Epoch day -> GG/MM/AAAA per la schermata. */
fun formatPerformanceDay(epochDay: Long): String =
    java.time.LocalDate.ofEpochDay(epochDay)
        .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"))

// --- Persistenza locale (serializzazione tollerante) ---

/**
 * Serializzazione deterministica delle prestazioni, una per riga:
 * nome|epochDay|pesoKg|serie|ripetizioni.
 */
fun serializePerformanceEntries(entries: List<PerformanceEntry>): String =
    entries.joinToString("\n") { e ->
        listOf(
            e.exerciseName.replace("|", " ").replace("\n", " ").trim(),
            e.epochDay.toString(),
            e.weightKg.toString(),
            e.sets.toString(),
            e.reps.toString(),
        ).joinToString("|")
    }

/**
 * Parse tollerante: righe corrotte, numeri non validi o prestazioni
 * che non superano validatePerformanceEntry saltate; mai voci inventate.
 */
fun parsePerformanceEntries(raw: String?): List<PerformanceEntry> {
    if (raw.isNullOrBlank()) return emptyList()
    val out = mutableListOf<PerformanceEntry>()
    raw.split("\n").forEach { line ->
        val p = line.split("|")
        if (p.size != 5) return@forEach
        val day = p[1].trim().toLongOrNull() ?: return@forEach
        val weight = p[2].trim().toDoubleOrNull() ?: return@forEach
        val sets = p[3].trim().toIntOrNull() ?: return@forEach
        val reps = p[4].trim().toIntOrNull() ?: return@forEach
        val entry = PerformanceEntry(p[0].trim(), day, weight, sets, reps)
        if (validatePerformanceEntry(entry) != null) return@forEach
        out += entry
    }
    return out
}
