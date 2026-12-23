import it.evoluzione.evo4.ui.ocr.*

/**
 * Passo 400 (A, fronte 2): un'importazione OCR riuscita CONSUMA la
 * revisione — candidati e righe non riconosciute chiusi, testo che lo
 * dichiara, seconda importazione dalla stessa lettura rifiutata con
 * motivo; un'importazione rifiutata non consuma nulla.
 */
fun main() {
    val parsed = parseOcrLines(listOf("Panca piana 4x8 60 kg", "Squat 5x5 100 kg", "Riga strana illeggibile"))
    var cands = confirmOcrCandidate(parsed.candidates, 0).candidates
    cands = confirmOcrCandidate(cands, 1).candidates

    // Import rifiutato (nome vuoto): la revisione NON viene consumata.
    val refused = buildPlanFromOcrImport(cands, "id-1", "  ", "Giornata A", "2026-12-23T00:00:00Z")
    check(refused.plan == null) { "nome vuoto deve rifiutare" }
    check(cands.any { it.status == OcrReviewStatus.CONFERMATA }) { "rifiuto non deve consumare la revisione" }

    val built = buildPlanFromOcrImport(cands, "id-1", "Scheda OCR", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")

    val consumed = consumeOcrReviewAfterImport(plan)
    check(consumed.candidates.isEmpty()) { "candidati consumati: ${consumed.candidates}" }
    check(consumed.unrecognizedLines.isEmpty()) { "righe consumate: ${consumed.unrecognizedLines}" }
    check(consumed.text.contains("2 esercizi")) { "testo esito col conteggio reale: ${consumed.text}" }
    check(consumed.text.contains("Revisione chiusa")) { "chiusura dichiarata: ${consumed.text}" }
    check(consumed.text.contains("nuova lettura")) { "nuova lettura richiesta: ${consumed.text}" }

    // Seconda importazione dai candidati consumati, anche con nome diverso: rifiuto dichiarato.
    val again = buildPlanFromOcrImport(consumed.candidates, "id-2", "Altro nome", "Giornata A", "2026-12-23T00:00:00Z")
    check(again.plan == null && again.reason!!.contains("Nessun esercizio pronto")) {
        "re-import dalla revisione consumata rifiutato: $again" }

    // La revisione consumata serializzata resta vuota al riavvio (persistenza chiusa).
    check(parseOcrCandidates(serializeOcrCandidates(consumed.candidates)).isEmpty()) { "round-trip candidati vuoti" }
    check(parseOcrUnrecognized(serializeOcrUnrecognized(consumed.unrecognizedLines)).isEmpty()) { "round-trip righe vuote" }

    println("OcrImportConsumed400Check OK")
}
