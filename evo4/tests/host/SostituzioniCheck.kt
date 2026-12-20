import it.evoluzione.evo4.ui.sostituzioni.*

/**
 * Verifica host sostituzione esercizi e storico 1RM/volume (P1-11):
 * sostituzioni solo stesso gruppo muscolare con filtro attrezzatura
 * dichiarato, applicazione con rifiuti, storico con 1RM stimata Epley
 * e volume dai soli dati validi, persistenza roundtrip/tollerante.
 */
fun main() {
    val catalog = listOf(
        ExerciseProfile("Panca piana", MuscleGroup.PETTO, Equipment.BILANCIERE),
        ExerciseProfile("Croci manubri", MuscleGroup.PETTO, Equipment.MANUBRI),
        ExerciseProfile("Chest press", MuscleGroup.PETTO, Equipment.MACCHINA),
        ExerciseProfile("Squat", MuscleGroup.GAMBE, Equipment.BILANCIERE),
        ExerciseProfile("Trazioni", MuscleGroup.SCHIENA, Equipment.CORPO_LIBERO),
    )

    // Sostituzioni: stesso gruppo, originale escluso, stessa attrezzatura prima
    val sub = suggestSubstitutes("Panca piana", catalog)
    check(sub.candidates.map { it.name } == listOf("Chest press", "Croci manubri")) { "ordine candidati: ${sub.candidates}" }
    check(sub.excludedByEquipment == 0 && sub.reason.contains("stesso gruppo")) { "motivo sostituzioni: ${sub.reason}" }

    // Filtro attrezzatura dichiarato: solo manubri disponibili
    val subEq = suggestSubstitutes("Panca piana", catalog, setOf(Equipment.MANUBRI))
    check(subEq.candidates.map { it.name } == listOf("Croci manubri") && subEq.excludedByEquipment == 1) { "filtro attrezzatura: $subEq" }

    // Originale assente / gruppo senza alternative: vuoto onesto
    val missing = suggestSubstitutes("Inesistente", catalog)
    check(missing.candidates.isEmpty() && missing.reason.contains("non presente")) { "originale assente: $missing" }
    val alone = suggestSubstitutes("Trazioni", catalog)
    check(alone.candidates.isEmpty() && alone.reason.contains("Nessun altro esercizio")) { "gruppo solo: $alone" }

    // Applicazione: ok, duplicato rifiutato, assente rifiutato
    val applied = applySubstitution(listOf("Panca piana", "Squat"), "panca piana", "Chest press")
    check(applied.reason == null && applied.names == listOf("Chest press", "Squat")) { "applicazione: $applied" }
    val dup = applySubstitution(listOf("Panca piana", "Squat"), "Panca piana", "squat")
    check(dup.reason!!.contains("gia' presente") && dup.names.first() == "Panca piana") { "duplicato rifiutato: $dup" }
    val absent = applySubstitution(listOf("Squat"), "Panca piana", "Chest press")
    check(absent.reason!!.contains("non presente")) { "assente rifiutato: $absent" }

    // Storico: volume e 1RM stimata dai soli dati validi, record = stima max (a parita' il piu' vecchio)
    val entries = listOf(
        PerformanceEntry("Panca piana", 100L, 60.0, 4, 8),
        PerformanceEntry("Panca piana", 107L, 70.0, 3, 5),
        PerformanceEntry("Panca piana", 114L, 70.0, 3, 5),
        PerformanceEntry("Panca piana", 121L, -5.0, 3, 5),
        PerformanceEntry("Squat", 100L, 100.0, 5, 5),
        PerformanceEntry("Trazioni", 100L, 0.0, 3, 8),
    )
    val hist = buildExerciseHistory(entries, "panca piana")
    check(hist.entries.size == 3 && hist.totalVolumeKg == 60.0 * 4 * 8 + 2 * (70.0 * 3 * 5)) { "storico valido/volume: $hist" }
    check(hist.bestOneRepMaxKg != null && hist.personalRecord?.epochDay == 107L) { "record = prima stima max: $hist" }
    check(hist.statusText.contains("stima Epley")) { "stato dichiara la stima: ${hist.statusText}" }
    val bw = buildExerciseHistory(entries, "Trazioni")
    check(bw.bestOneRepMaxKg == null && bw.statusText.contains("corpo libero")) { "corpo libero onesto: $bw" }
    val empty = buildExerciseHistory(entries, "Stacco")
    check(empty.entries.isEmpty() && empty.statusText.contains("Nessuna prestazione")) { "vuoto onesto: $empty" }

    // Stato area e persistenza roundtrip/tollerante
    val state = buildSostituzioniState(entries)
    check(state.exerciseNames == listOf("Panca piana", "Squat", "Trazioni") && state.totalVolumeKg > 0.0) { "stato area: $state" }
    check(buildSostituzioniState(emptyList()).statusText.contains("Nessuna prestazione")) { "stato vuoto onesto" }
    val round = parsePerformanceEntries(serializePerformanceEntries(hist.entries))
    check(round == hist.entries) { "roundtrip esatto: $round" }
    val tolerant = parsePerformanceEntries("Panca|abc|60|4|8\nPanca piana|100|60.0|4|8\nriga-corrotta\nPanca piana|100|60.0|99|8")
    check(tolerant == listOf(PerformanceEntry("Panca piana", 100L, 60.0, 4, 8))) { "parse tollerante: $tolerant" }
    check(parsePerformanceEntries(null).isEmpty() && parsePerformanceEntries("").isEmpty()) { "parse vuoto" }

    // Stato schermata (passo 84): selezione, storico e candidati dal catalogo dichiarato
    val ui = buildSostituzioniUiState(entries)
    check(ui.selectedExercise == "Panca piana" && ui.history.entries.size == 3) { "stato schermata default: $ui" }
    check(ui.substitution.candidates.map { it.name } == listOf("Chest press", "Croci manubri", "Dip alle parallele", "Panca inclinata manubri")) { "candidati da catalogo dichiarato: ${ui.substitution.candidates}" }
    val uiSel = buildSostituzioniUiState(entries, "squat")
    check(uiSel.selectedExercise == "Squat" && uiSel.substitution.candidates.all { it.muscleGroup == MuscleGroup.GAMBE }) { "selezione dichiarata: $uiSel" }
    val uiUnknown = buildSostituzioniUiState(entries, "Inesistente")
    check(uiUnknown.selectedExercise == "Panca piana") { "selezione ignota = prima con prestazioni: $uiUnknown" }
    val uiEmpty = buildSostituzioniUiState(emptyList())
    check(uiEmpty.selectedExercise.isEmpty() && uiEmpty.substitution.candidates.isEmpty() && uiEmpty.history.entries.isEmpty()) { "stato schermata vuoto onesto: $uiEmpty" }

    // Aggiunta/rimozione con rifiuti dichiarati e date
    val added = addPerformanceEntry(entries, PerformanceEntry("  Panca piana ", 128L, 80.0, 3, 3))
    check(added.reason == null && added.entries.size == entries.size + 1 && added.entries.last().exerciseName == "Panca piana") { "aggiunta valida: $added" }
    val refused = addPerformanceEntry(entries, PerformanceEntry("Panca piana", -1L, 80.0, 3, 3))
    check(refused.reason!!.contains("Giorno non valido") && refused.entries == entries) { "aggiunta rifiutata: $refused" }
    val removed = removePerformanceEntry(added.entries, added.entries.lastIndex)
    check(removed.reason == null && removed.entries == entries) { "rimozione valida: $removed" }
    val removeRefused = removePerformanceEntry(entries, 99)
    check(removeRefused.reason!!.contains("non trovata") && removeRefused.entries == entries) { "rimozione rifiutata: $removeRefused" }
    check(parsePerformanceDay("2026-12-20") == java.time.LocalDate.of(2026, 12, 20).toEpochDay()) { "data ISO" }
    check(parsePerformanceDay("20/12/2026") == parsePerformanceDay("2026-12-20")) { "data italiana = ISO" }
    check(parsePerformanceDay("non-una-data") == null && parsePerformanceDay("") == null) { "data invalida = null" }
    check(formatPerformanceDay(parsePerformanceDay("2026-12-20")!!) == "20/12/2026") { "formattazione data" }

    // Salvataggio via store: rilettura esatta
    var raw: String? = null
    val memStore = object : SostituzioniStore {
        override fun readRaw(): String? = raw
        override fun writeRaw(r: String) { raw = r }
    }
    val persisted = persistPerformanceEntries(memStore, added.entries, "salvato", "Panca piana")
    check(persisted.savedMessage == "salvato" && parsePerformanceEntries(memStore.readRaw()) == added.entries.filter { validatePerformanceEntry(it) == null }) { "store roundtrip (sole voci valide rilette): $raw" }

    println("SostituzioniCheck OK: sostituzioni solo stesso gruppo con filtro attrezzatura dichiarato e rifiuti, storico con 1RM stimata Epley dichiarata e volume dai soli dati validi, persistenza roundtrip/tollerante, stato schermata con selezione/storico/candidati da catalogo dichiarato, aggiunta/rimozione con rifiuti, date ISO=italiana, salvataggio via store")
}
