import it.evoluzione.evo4.ui.ocr.*

/**
 * Verifica host passo 367 (fronte 2, estensioni OCR/import):
 * (A) esercizi a tempo «3x30s» / «4x1min» letti come durata (mai come
 * ripetizioni), confermabili e importati in scheda col testo target
 * «30s»/«60s»; durata fuori intervallo = riga non riconosciuta;
 * persistenza a 10 campi con legacy 6-9 ancora leggibili.
 * (B) peso in libbre «135 lb» convertito in kg (fattore esatto,
 * arrotondato a 0,1 kg, dichiarato); kg invariati.
 */
fun main() {
    // --- (A) Durata nel parsing ---
    val parsed = parseOcrLines(listOf(
        "Plank 3x30s",
        "Wall sit 4x1min",
        "Panca piana 4x8 60 kg",
    ))
    check(parsed.candidates.size == 3 && parsed.unrecognizedLines.isEmpty()) { "candidati a tempo: $parsed" }
    check(parsed.candidates[0].durationSeconds == 30 && parsed.candidates[0].reps == null && parsed.candidates[0].sets == 3) {
        "30s letto come durata, non ripetizioni: ${parsed.candidates[0]}" }
    check(parsed.candidates[1].durationSeconds == 60) { "1min convertito in 60 s: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].durationSeconds == null && parsed.candidates[2].reps == 8) { "ripetizioni invariate: ${parsed.candidates[2]}" }
    check(ocrDurationTargetText(30) == "30s" && ocrDurationTargetText(90) == "90s") { "testo target durata" }

    // Durata fuori intervallo (2 s, 4000 s): righe non riconosciute, testo conservato
    val bad = parseOcrLines(listOf("Plank 3x2s", "Farmer 2x4000s"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 2) { "durate invalide rifiutate: $bad" }

    // Conferma di un esercizio a tempo: consentita (durata presente); import con target «30s»/«60s»
    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    check(cands.all { it.status == OcrReviewStatus.CONFERMATA }) { "conferme a tempo: $cands" }
    val built = buildPlanFromOcrImport(cands, "id-367", "Scheda OCR 367", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises.map { it.targetReps } == listOf("30s", "60s", "8")) {
        "target in scheda: ${plan.days[0].exercises.map { it.targetReps }}" }

    // Correzione senza ripetizioni: la durata resta; con ripetizioni: la durata cade (mai entrambe)
    var one = parseOcrLines(listOf("Plank 3x30s")).candidates
    val keptDur = correctOcrCandidate(one, 0, "Plank", 3, null, null).candidates
    check(keptDur[0].durationSeconds == 30 && keptDur[0].status == OcrReviewStatus.CORRETTA) { "durata tenuta in correzione: $keptDur" }
    val droppedDur = correctOcrCandidate(one, 0, "Plank", 3, 12, null).candidates
    check(droppedDur[0].durationSeconds == null && droppedDur[0].reps == 12) { "durata caduta con ripetizioni dichiarate: $droppedDur" }

    // Persistenza: round-trip a 10 campi; legacy 6 e 9 campi ancora leggibili (durata null)
    val roundTrip = parseOcrCandidates(serializeOcrCandidates(cands))
    check(roundTrip.size == 3 && roundTrip[0].durationSeconds == 30 && roundTrip[2].durationSeconds == null) { "round-trip 10 campi: $roundTrip" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].durationSeconds == null) { "legacy 6 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|Giornata A|90|12")[0].durationSeconds == null) { "legacy 9 campi" }
    check(parseOcrCandidates("Plank|3||null|CONFERMATA|riga||||abc").isEmpty()) { "10 campi corrotti saltati" }

    // --- (B) Peso in libbre ---
    check(ocrLbToKg(100.0) == 45.4 && ocrLbToKg(135.0) == 61.2) { "conversione lb->kg: ${ocrLbToKg(135.0)}" }
    val lb = parseOcrLines(listOf("Stacco 5x5 135 lb", "Panca 4x8 60 kg", "Curl 3x10 30 lbs"))
    check(lb.candidates.size == 3) { "candidati lb: $lb" }
    check(lb.candidates[0].weightKg == 61.2) { "135 lb = 61,2 kg: ${lb.candidates[0]}" }
    check(lb.candidates[1].weightKg == 60.0) { "kg invariati: ${lb.candidates[1]}" }
    check(lb.candidates[2].weightKg == 13.6) { "30 lbs = 13,6 kg: ${lb.candidates[2]}" }
    // 1200 lb = 544,3 kg > 500: riga non riconosciuta
    val heavy = parseOcrLines(listOf("Stacco 5x5 1200 lb"))
    check(heavy.candidates.isEmpty() && heavy.unrecognizedLines.size == 1) { "lb oltre 500 kg rifiutate: $heavy" }

    println("OcrImport367Check OK")
}
