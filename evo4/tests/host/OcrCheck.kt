import it.evoluzione.evo4.ui.ocr.*

/**
 * Verifica host OCR schede con revisione (P1-13): interpretazione
 * solo di cio' che e' scritto, righe non riconosciute conservate,
 * importazione solo dopo conferma/correzione in revisione,
 * persistenza roundtrip/tollerante.
 */
fun main() {
    val parsed = parseOcrLines(
        listOf(
            "Panca piana 4x8 60 kg",
            "Squat 5×5 100kg",
            "Curl manubri 3 x 12",
            "Leg press 4x10 120,5 kg",
            "### ///",
            "Stacco 99x8 180 kg",
            "Plank",
            "",
        )
    )
    check(parsed.candidates.size == 5) { "candidati letti: ${parsed.candidates}" }
    check(parsed.unrecognizedLines == listOf("### ///", "Stacco 99x8 180 kg")) { "non riconosciute: ${parsed.unrecognizedLines}" }
    val panca = parsed.candidates[0]
    check(panca.name == "Panca piana" && panca.sets == 4 && panca.reps == 8 && panca.weightKg == 60.0 && panca.status == OcrReviewStatus.PROPOSTA) { "panca: $panca" }
    check(parsed.candidates[1].sets == 5 && parsed.candidates[1].reps == 5 && parsed.candidates[1].weightKg == 100.0) { "squat: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].weightKg == null && parsed.candidates[2].sets == 3 && parsed.candidates[2].reps == 12) { "curl senza peso dichiarato: ${parsed.candidates[2]}" }
    check(parsed.candidates[3].weightKg == 120.5) { "peso con virgola italiana: ${parsed.candidates[3]}" }
    val plank = parsed.candidates[4]
    check(plank.sets == null && plank.reps == null && plank.weightKg == null) { "plank senza valori inventati: $plank" }

    // Nulla e' importabile prima della revisione
    check(importableExercises(parsed.candidates).isEmpty()) { "importabile senza revisione" }
    val state0 = buildOcrReviewState(parsed.candidates, parsed.unrecognizedLines)
    check(state0.proposedCount == 5 && state0.importableCount == 0 && state0.note.contains("senza conferma")) { "stato iniziale: $state0" }

    // Conferma con serie/ripetizioni presenti; rifiuto dichiarato senza
    val confirmed = confirmOcrCandidate(parsed.candidates, 0)
    check(confirmed.reason == null && confirmed.candidates[0].status == OcrReviewStatus.CONFERMATA) { "conferma: $confirmed" }
    check(confirmOcrCandidate(parsed.candidates, 4).reason!!.contains("correggi prima di confermare")) { "conferma senza serie/ripetizioni rifiutata" }
    check(confirmOcrCandidate(confirmed.candidates, 0).reason != null) { "doppia conferma rifiutata" }
    check(confirmOcrCandidate(parsed.candidates, 9).reason != null) { "conferma fuori elenco rifiutata" }

    // Correzione dichiara i valori mancanti; correzione invalida rifiutata
    val corrected = correctOcrCandidate(confirmed.candidates, 4, "Plank", 3, 60, null)
    check(corrected.reason == null && corrected.candidates[4].status == OcrReviewStatus.CORRETTA) { "correzione: $corrected" }
    check(correctOcrCandidate(parsed.candidates, 4, "Plank", null, null, null).reason != null) { "correzione senza valori rifiutata" }
    check(correctOcrCandidate(parsed.candidates, 0, "Panca", 0, 8, 60.0).reason != null) { "correzione serie fuori range rifiutata" }

    // Scarto: resta conteggiato, mai importato
    val discarded = discardOcrCandidate(corrected.candidates, 2)
    check(discarded.reason == null && discarded.candidates[2].status == OcrReviewStatus.SCARTATA) { "scarto: $discarded" }
    val imported = importableExercises(discarded.candidates)
    check(imported == listOf(OcrImportedExercise("Panca piana", 4, 8, 60.0), OcrImportedExercise("Plank", 3, 60, null))) { "importabili solo revisionati: $imported" }
    val state = buildOcrReviewState(discarded.candidates, discarded.candidates.let { parsed.unrecognizedLines })
    check(state.importableCount == 2 && state.discardedCount == 1 && state.proposedCount == 2) { "stato finale: $state" }

    // Vuoti onesti
    check(parseOcrLines(emptyList()).candidates.isEmpty() && buildOcrReviewState(emptyList(), emptyList()).statusText.contains("Nessuna scheda letta")) { "vuoto onesto" }
    check(buildOcrReviewState(emptyList(), listOf("###")).statusText.contains("Nessun esercizio riconosciuto")) { "solo non riconosciute" }

    // Persistenza roundtrip/tollerante
    check(parseOcrCandidates(serializeOcrCandidates(discarded.candidates)) == discarded.candidates) { "roundtrip esatto" }
    val tolerant = parseOcrCandidates("Panca piana|4|8|60.0|CONFERMATA|Panca piana 4x8 60 kg\nriga-corrotta\nSquat|5|5|100.0|BOH|Squat 5x5\nSquat|99|5|100.0|PROPOSTA|Squat")
    check(tolerant.size == 1 && tolerant[0].name == "Panca piana") { "parse tollerante: $tolerant" }
    check(parseOcrCandidates(null).isEmpty() && parseOcrCandidates("").isEmpty()) { "parse vuoto" }

    // Stato schermata (passo 92): revisione + importabili derivati, formattazione peso
    val ui = buildOcrUiState(discarded.candidates, parsed.unrecognizedLines)
    check(ui.review.proposedCount == 2 && ui.importable.size == 2 && ui.savedMessage == null) { "stato schermata: $ui" }
    check(ui.candidates == discarded.candidates && ui.unrecognizedLines == parsed.unrecognizedLines) { "stato schermata espone candidati e righe" }
    check(formatOcrWeight(60.0) == "60" && formatOcrWeight(120.5) == "120,5" && formatOcrWeight(0.0) == "0") { "formattazione peso italiana" }
    check(buildOcrUiState(emptyList(), emptyList()).review.statusText.contains("Nessuna scheda letta")) { "stato schermata vuoto onesto" }

    // Salvataggio via store (passo 92): rilettura esatta di candidati e righe
    var storedCandidates: String? = null
    var storedLines: String? = null
    val store = object : OcrStore {
        override fun readRaw(): String? = storedCandidates
        override fun writeRaw(raw: String) { storedCandidates = raw }
    }
    val linesStore = object : OcrLinesStore {
        override fun readLinesRaw(): String? = storedLines
        override fun writeLinesRaw(raw: String) { storedLines = raw }
    }
    val persisted = persistOcrReview(store, linesStore, discarded.candidates, parsed.unrecognizedLines, "salvato")
    check(persisted.savedMessage == "salvato" && parseOcrCandidates(store.readRaw()) == discarded.candidates) { "store candidati: rilettura esatta" }
    check(parseOcrUnrecognized(linesStore.readLinesRaw()) == parsed.unrecognizedLines) { "store righe: rilettura esatta" }
    check(parseOcrUnrecognized(null).isEmpty() && parseOcrUnrecognized("").isEmpty()) { "righe vuote tolleranti" }

    println("OcrCheck OK: interpretazione solo di cio' che e' scritto con campi assenti mai inventati, righe non riconosciute conservate, importazione solo dopo conferma/correzione in revisione con rifiuti dichiarati, persistenza roundtrip/tollerante")
    println("OcrCheck OK: stato schermata con revisione e importabili derivati, peso in formato italiano, salvataggio via store con rilettura esatta di candidati e righe non riconosciute")
}
