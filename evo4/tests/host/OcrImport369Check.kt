import it.evoluzione.evo4.ui.ocr.*

/**
 * Verifica host passo 369 (fronte 2, estensioni OCR/import):
 * (A) AMRAP in riga scheda («3xAMRAP») letto come modo a se', mai come
 * ripetizioni; conferma/import col testo target «AMRAP»; correzione con
 * ripetizioni fa cadere l'AMRAP letto.
 * (B) «A cedimento» scritto in riga letto come marcatore, importato nelle
 * note dell'esercizio in scheda (unito all'RPE se presente).
 * Persistenza a 13 campi con legacy 6-11 ancora leggibili.
 */
fun main() {
    val parsed = parseOcrLines(listOf(
        "Trazioni 3xAMRAP",
        "Panca piana 4x8 60 kg a cedimento",
        "Squat 5x5 RPE 8 al cedimento",
        "Curl 3x10",
    ))
    check(parsed.candidates.size == 4 && parsed.unrecognizedLines.isEmpty()) { "candidati 369: $parsed" }
    check(parsed.candidates[0].amrap && parsed.candidates[0].reps == null && parsed.candidates[0].sets == 3) { "AMRAP letto: ${parsed.candidates[0]}" }
    check(parsed.candidates[0].name == "Trazioni") { "nome pulito AMRAP: ${parsed.candidates[0]}" }
    check(!parsed.candidates[1].amrap && parsed.candidates[1].toFailure && parsed.candidates[1].name == "Panca piana") { "cedimento letto: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].toFailure && parsed.candidates[2].rpe == 8.0) { "cedimento + RPE: ${parsed.candidates[2]}" }
    check(!parsed.candidates[3].toFailure && !parsed.candidates[3].amrap) { "assenti = dichiarati: ${parsed.candidates[3]}" }
    check(ocrAmrapTargetText() == "AMRAP" && ocrFailureText() == "a cedimento") { "testi 369" }

    // AMRAP fuori intervallo serie = riga non riconosciuta
    val bad = parseOcrLines(listOf("Trazioni 25xAMRAP"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 1) { "AMRAP invalido rifiutato: $bad" }
    // AMRAP + ripetizioni insieme = candidato invalido dichiarato
    check(validateOcrCandidate(OcrCandidate("X", 3, 10, null, OcrReviewStatus.PROPOSTA, "riga", amrap = true)) != null) { "AMRAP+reps invalido" }

    // Conferma + import: target AMRAP e note con cedimento/RPE
    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    check(cands.all { it.status == OcrReviewStatus.CONFERMATA }) { "conferme 369 (AMRAP confermabile): $cands" }
    val built = buildPlanFromOcrImport(cands, "id-369", "Scheda OCR 369", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises[0].targetReps == "AMRAP") { "target AMRAP in scheda: ${plan.days[0].exercises[0]}" }
    check(plan.days[0].exercises.map { it.notes } == listOf(null, "a cedimento", "RPE 8 · a cedimento", null)) {
        "note cedimento in scheda: ${plan.days[0].exercises.map { it.notes }}" }
    check(ocrImportedNotesText(OcrImportedExercise("X", 3, null, null, amrap = true)) == null) { "nessuna nota inventata" }

    // Firma: cedimento diverso = scheda diversa
    val other = buildPlanFromOcrImport(
        parseOcrLines(listOf("Panca piana 4x8 60 kg")).candidates.let { confirmOcrCandidate(it, 0).candidates },
        "id-369b", "Scheda OCR 369", "Giornata A", "2026-12-23T00:00:00Z").plan!!
    val sameNamePlan = buildPlanFromOcrImport(cands.filter { it.name == "Panca piana" }, "id-369c", "Scheda OCR 369", "Giornata A", "2026-12-23T00:00:00Z").plan!!
    check(ocrPlanSignature(sameNamePlan) != ocrPlanSignature(other)) { "firme diverse con cedimento diverso" }

    // Correzione con ripetizioni: AMRAP cade; senza ripetizioni: AMRAP resta
    val corrReps = correctOcrCandidate(parsed.candidates, 0, "Trazioni", 3, 12, null).candidates
    check(!corrReps[0].amrap && corrReps[0].reps == 12) { "AMRAP caduto con reps in correzione: $corrReps" }
    val corrKeep = correctOcrCandidate(parsed.candidates, 0, "Trazioni", 4, null, null).candidates
    check(corrKeep[0].amrap && corrKeep[0].status == OcrReviewStatus.CORRETTA) { "AMRAP tenuto in correzione: $corrKeep" }

    // Persistenza: round-trip 13 campi; legacy 6 e 11 leggibili; corrotti saltati
    val rt = parseOcrCandidates(serializeOcrCandidates(cands))
    check(rt.size == 4 && rt[0].amrap && rt[1].toFailure && rt[2].toFailure && !rt[3].amrap) { "round-trip 13 campi: $rt" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].let { !it.amrap && !it.toFailure }) { "legacy 6 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||8.0")[0].let { it.rpe == 8.0 && !it.amrap }) { "legacy 11 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||8.0|x").isEmpty()) { "12 campi corrotti saltati" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||8.0|1|x").isEmpty()) { "13 campi corrotti saltati" }

    println("OcrImport369Check OK")
}
