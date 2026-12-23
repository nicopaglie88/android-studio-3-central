import it.evoluzione.evo4.ui.ocr.*

/**
 * Verifica host passo 366 (fronte 2, estensioni OCR/import):
 * (A) ripetizioni a intervallo «3x8-12» lette dall'OCR scheda fino al
 * testo target della scheda importata (persistenza a 9 campi, legacy
 * 6/7/8 ancora leggibili, intervallo invalido = riga non riconosciuta);
 * (B) guardia anti-doppione nell'import scheda: scheda identica gia'
 * presente = rifiuto dichiarato; nome o esercizi diversi = consentita.
 */
fun main() {
    // --- (A) Intervallo ripetizioni nel parsing ---
    val parsed = parseOcrLines(listOf(
        "Panca piana 4x8-12 60 kg",
        "Squat 5x5 100 kg",
        "Curl 3x10–15 15 kg",
    ))
    check(parsed.candidates.size == 3 && parsed.unrecognizedLines.isEmpty()) { "candidati intervallo: $parsed" }
    check(parsed.candidates[0].reps == 8 && parsed.candidates[0].repsMax == 12) { "8-12 letto: ${parsed.candidates[0]}" }
    check(parsed.candidates[0].name == "Panca piana") { "nome pulito senza intervallo: ${parsed.candidates[0]}" }
    check(parsed.candidates[1].repsMax == null) { "singole = null dichiarato: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].reps == 10 && parsed.candidates[2].repsMax == 15) { "trattino lungo: ${parsed.candidates[2]}" }
    check(ocrRepsTargetText(8, 12) == "8-12" && ocrRepsTargetText(5, null) == "5" && ocrRepsTargetText(8, 8) == "8") {
        "testo target intervallo" }

    // Intervallo invalido (estremo < base, o fuori range): riga non riconosciuta, testo conservato
    val bad = parseOcrLines(listOf("Rematore 4x12-8", "Pressa 3x8-120"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 2) { "intervalli invalidi rifiutati: $bad" }

    // Correzione che cambia le ripetizioni: l'estremo letto cade (mai adattato); invariata: resta
    var one = parseOcrLines(listOf("Panca piana 4x8-12 60 kg")).candidates
    val kept = correctOcrCandidate(one, 0, "Panca piana", 4, 8, 60.0).candidates
    check(kept[0].repsMax == 12 && kept[0].status == OcrReviewStatus.CORRETTA) { "intervallo tenuto a reps invariate: $kept" }
    val dropped = correctOcrCandidate(one, 0, "Panca piana", 4, 10, 60.0).candidates
    check(dropped[0].repsMax == null) { "intervallo caduto a reps corrette: $dropped" }

    // Import: il testo target nella scheda e' «8-12», le singole restano «5»
    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    val built = buildPlanFromOcrImport(cands, "id-366", "Scheda OCR 366", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises[0].targetReps == "8-12" && plan.days[0].exercises[1].targetReps == "5") {
        "target in scheda: ${plan.days[0].exercises.map { it.targetReps }}" }

    // Persistenza: round-trip a 9 campi; legacy 6/7/8 campi ancora leggibili (repsMax null)
    val roundTrip = parseOcrCandidates(serializeOcrCandidates(cands))
    check(roundTrip.size == 3 && roundTrip[0].repsMax == 12 && roundTrip[1].repsMax == null) { "round-trip 9 campi: $roundTrip" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].repsMax == null) { "legacy 6 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|Giornata A|90")[0].repsMax == null) { "legacy 8 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|Giornata A|90|abc").isEmpty()) { "9 campi corrotti saltati" }

    // --- (B) Anti-doppione import scheda ---
    val dup = buildPlanFromOcrImport(cands, "id-366b", "Scheda OCR 366", "Giornata A", "2026-12-23T01:00:00Z",
        existingPlans = listOf(plan))
    check(dup.plan == null && (dup.reason ?: "").contains("doppione")) { "scheda doppione rifiutata: $dup" }
    check(ocrPlanAlreadyImported(listOf(plan), plan)) { "firma identica rilevata" }

    // Nome diverso (seconda copia voluta) o esercizi diversi: import consentito
    val renamed = buildPlanFromOcrImport(cands, "id-366c", "Scheda OCR 366 copia", "Giornata A", "2026-12-23T02:00:00Z",
        existingPlans = listOf(plan))
    check(renamed.plan != null) { "nome diverso consentito: ${renamed.reason}" }
    var fewer = parseOcrLines(listOf("Panca piana 4x8-12 60 kg")).candidates
    for (i in fewer.indices) fewer = confirmOcrCandidate(fewer, i).candidates
    val different = buildPlanFromOcrImport(fewer, "id-366d", "Scheda OCR 366", "Giornata A", "2026-12-23T03:00:00Z",
        existingPlans = listOf(plan))
    check(different.plan != null) { "esercizi diversi consentiti: ${different.reason}" }

    println("OcrImport366Check OK")
}
