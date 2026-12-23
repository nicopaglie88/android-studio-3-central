import it.evoluzione.evo4.ui.ocr.*
import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Verifica host passo 368 (fronte 2, estensioni OCR/import):
 * (A) RPE scritto in riga scheda («RPE 8», «RPE 8,5») letto nel
 * candidato (scala 1-10; fuori intervallo = riga non riconosciuta),
 * tenuto in correzione, importato nelle NOTE dell'esercizio in
 * scheda; persistenza a 11 campi con legacy 6-10 ancora leggibili.
 * (B) Sodio in etichetta convertito in sale equivalente (x 2,5
 * dichiarato, anche da mg); se l'etichetta scrive il sale, vale
 * il sale scritto.
 */
fun main() {
    // --- (A) RPE nel parsing ---
    val parsed = parseOcrLines(listOf(
        "Panca piana 4x8 60 kg RPE 8",
        "Squat 5x5 RPE 8,5",
        "Curl 3x10",
    ))
    check(parsed.candidates.size == 3 && parsed.unrecognizedLines.isEmpty()) { "candidati RPE: $parsed" }
    check(parsed.candidates[0].rpe == 8.0 && parsed.candidates[0].name == "Panca piana") { "RPE 8 letto, nome pulito: ${parsed.candidates[0]}" }
    check(parsed.candidates[1].rpe == 8.5) { "RPE 8,5 con virgola: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].rpe == null) { "RPE assente = null dichiarato: ${parsed.candidates[2]}" }
    check(ocrRpeText(8.0) == "RPE 8" && ocrRpeText(8.5) == "RPE 8,5") { "testo RPE: ${ocrRpeText(8.5)}" }

    // RPE fuori intervallo (0, 11): righe non riconosciute, testo conservato
    val bad = parseOcrLines(listOf("Panca 4x8 RPE 0", "Squat 5x5 RPE 11"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 2) { "RPE invalidi rifiutati: $bad" }

    // Conferma + import: l'RPE finisce nelle note dell'esercizio in scheda
    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    val built = buildPlanFromOcrImport(cands, "id-368", "Scheda OCR 368", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises.map { it.notes } == listOf("RPE 8", "RPE 8,5", null)) {
        "note RPE in scheda: ${plan.days[0].exercises.map { it.notes }}" }

    // Firma scheda: RPE diverso = scheda diversa (mai falso doppione ne' doppione mancato)
    val other = buildPlanFromOcrImport(
        parseOcrLines(listOf("Panca piana 4x8 60 kg RPE 9")).candidates.let { confirmOcrCandidate(it, 0).candidates },
        "id-368b", "Scheda OCR 368", "Giornata A", "2026-12-23T00:00:00Z").plan!!
    check(ocrPlanSignature(plan) != ocrPlanSignature(other)) { "firme diverse con RPE diverso" }
    check(ocrPlanAlreadyImported(listOf(plan), plan)) { "stessa firma = doppione rilevato" }

    // Correzione: l'RPE letto resta (non e' nel form di correzione)
    val corrected = correctOcrCandidate(parsed.candidates, 0, "Panca piana", 4, 8, 60.0).candidates
    check(corrected[0].rpe == 8.0 && corrected[0].status == OcrReviewStatus.CORRETTA) { "RPE tenuto in correzione: $corrected" }

    // Persistenza: round-trip a 11 campi; legacy 6 e 10 campi ancora leggibili (RPE null)
    val roundTrip = parseOcrCandidates(serializeOcrCandidates(cands))
    check(roundTrip.size == 3 && roundTrip[0].rpe == 8.0 && roundTrip[1].rpe == 8.5 && roundTrip[2].rpe == null) { "round-trip 11 campi: $roundTrip" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].rpe == null) { "legacy 6 campi" }
    check(parseOcrCandidates("Plank|3|||CONFERMATA|riga||||30")[0].let { it.durationSeconds == 30 && it.rpe == null }) { "legacy 10 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||abc").isEmpty()) { "11 campi corrotti saltati" }

    // --- (B) Sodio -> sale in etichetta ---
    check(labelSodiumToSalt(0.4) == 1.0 && labelSodiumToSalt(0.04) == 0.1) { "conversione sodio->sale: ${labelSodiumToSalt(0.4)}" }
    val sodiumOnly = parseLabelLines(listOf("Barretta proteica", "Energia 400 kcal", "Proteine 20 g", "Sodio 0,4 g"))
    check(sodiumOnly.candidate?.nutrients?.saltG == 1.0) { "sodio 0,4 g -> sale 1,0 g: ${sodiumOnly.candidate?.nutrients}" }
    val sodiumMg = parseLabelLines(listOf("Energia 400 kcal", "Sodio 400 mg"))
    check(sodiumMg.candidate?.nutrients?.saltG == 1.0) { "sodio 400 mg -> sale 1,0 g: ${sodiumMg.candidate?.nutrients}" }
    val both = parseLabelLines(listOf("Energia 400 kcal", "Sodio 0,4 g", "Sale 0,9 g"))
    check(both.candidate?.nutrients?.saltG == 0.9) { "sale scritto vince sul sodio convertito: ${both.candidate?.nutrients}" }
    val saltOnly = parseLabelLines(listOf("Energia 400 kcal", "Sale 1,2 g"))
    check(saltOnly.candidate?.nutrients?.saltG == 1.2) { "sale invariato: ${saltOnly.candidate?.nutrients}" }

    println("OcrImport368Check OK")
}
