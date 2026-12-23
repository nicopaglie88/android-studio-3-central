import it.evoluzione.evo4.ui.ocr.*
import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Verifica host passo 370 (fronte 2, estensioni OCR/import):
 * (A) RIR in riga scheda («RIR 2») letto come valore a se' (0-10),
 * tenuto in correzione, importato nelle note dell'esercizio in scheda
 * unito a RPE e «a cedimento»; persistenza a 14 campi, legacy 6-13.
 * (B) Etichetta: valori «per porzione» convertiti a per-100g solo se
 * la porzione in grammi e' scritta; il valore per-100g scritto vince;
 * senza porzione la riga resta non riconosciuta.
 */
fun main() {
    val parsed = parseOcrLines(listOf(
        "Panca piana 4x8 60 kg RIR 2",
        "Squat 5x5 RPE 8 RIR 1 a cedimento",
        "Curl 3x10",
    ))
    check(parsed.candidates.size == 3 && parsed.unrecognizedLines.isEmpty()) { "candidati 370: $parsed" }
    check(parsed.candidates[0].rir == 2 && parsed.candidates[0].name == "Panca piana") { "RIR letto: ${parsed.candidates[0]}" }
    check(parsed.candidates[1].rir == 1 && parsed.candidates[1].rpe == 8.0 && parsed.candidates[1].toFailure) { "RIR+RPE+cedimento: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].rir == null) { "RIR assente = null dichiarato: ${parsed.candidates[2]}" }
    check(ocrRirText(2) == "RIR 2") { "testo RIR" }

    val bad = parseOcrLines(listOf("Panca 4x8 RIR 12"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 1) { "RIR fuori intervallo rifiutato: $bad" }
    check(validateOcrCandidate(OcrCandidate("X", 3, 10, null, OcrReviewStatus.PROPOSTA, "riga", rir = 11)) != null) { "RIR 11 invalido" }
    check(validateOcrCandidate(OcrCandidate("X", 3, 10, null, OcrReviewStatus.PROPOSTA, "riga", rir = 0)) == null) { "RIR 0 valido" }

    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    val built = buildPlanFromOcrImport(cands, "id-370", "Scheda OCR 370", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises.map { it.notes } == listOf("RIR 2", "RPE 8 · RIR 1 · a cedimento", null)) {
        "note RIR in scheda: ${plan.days[0].exercises.map { it.notes }}" }

    // Correzione: l'RIR letto non e' nel form e resta com'e'
    val corr = correctOcrCandidate(parsed.candidates, 0, "Panca piana", 4, 10, 62.5).candidates
    check(corr[0].rir == 2 && corr[0].status == OcrReviewStatus.CORRETTA) { "RIR tenuto in correzione: $corr" }

    // Persistenza: round-trip 14 campi; legacy 6 e 13 leggibili; corrotti saltati
    val rt = parseOcrCandidates(serializeOcrCandidates(cands))
    check(rt.size == 3 && rt[0].rir == 2 && rt[1].rir == 1 && rt[2].rir == null) { "round-trip 14 campi: $rt" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].rir == null) { "legacy 6 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||8.0||1")[0].let { it.toFailure && it.rir == null }) { "legacy 13 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|||||8.0||1|x").isEmpty()) { "14 campi corrotti saltati" }

    // (B) Etichetta per porzione -> per-100g con porzione scritta (50 g: proteine 10 g -> 20,0/100g)
    val label = parseLabelLines(listOf(
        "Barretta proteica",
        "Energia 200 kcal",
        "Porzione 50 g",
        "Proteine per porzione 10 g",
        "Grassi per porzione 4 g",
    ))
    val cand = label.candidate ?: error("candidato etichetta assente: $label")
    check(cand.nutrients.proteinG == 20.0 && cand.nutrients.fatG == 8.0) { "per porzione convertiti: ${cand.nutrients}" }
    check(cand.nutrients.kcalPer100 == 200.0 && cand.nutrients.portionGrams == 50.0) { "kcal/porzione invariati: ${cand.nutrients}" }
    check(labelPerPortionToPer100(10.0, 50.0) == 20.0) { "conversione dichiarata" }

    // Il valore scritto per-100g vince sul per porzione
    val both = parseLabelLines(listOf(
        "Barretta", "Energia 200 kcal", "Porzione 50 g",
        "Proteine 18 g", "Proteine per porzione 10 g",
    ))
    check(both.candidate!!.nutrients.proteinG == 18.0) { "per-100g scritto vince: ${both.candidate.nutrients}" }

    // Senza porzione scritta: riga per porzione non riconosciuta, valore mai inventato
    val noPortion = parseLabelLines(listOf("Barretta", "Energia 200 kcal", "Proteine per porzione 10 g"))
    check(noPortion.candidate!!.nutrients.proteinG == null && noPortion.unrecognizedLines.size == 1) {
        "senza porzione dichiarata: $noPortion" }

    println("OcrImport370Check OK")
}
