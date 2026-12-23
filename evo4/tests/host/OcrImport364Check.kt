import it.evoluzione.evo4.ui.ocr.*
import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Verifica host passo 364 (fronte 2, estensioni OCR/import):
 * (A) recupero scritto in riga OCR scheda (keyword/minuti/virgolette,
 * fuori intervallo = riga non riconosciuta) fino alla scheda importata;
 * (B) guardia anti-doppione nell'import etichetta verso il diario.
 */
fun main() {
    // --- (A) Recupero nel parsing ---
    val parsed = parseOcrLines(listOf(
        "Panca piana 4x8 60 kg recupero 90",
        "Squat 5x5 100 kg pausa 1 min",
        "Stacco 4x6 120 kg 120\"",
        "Curl 3x12 15 kg",
    ))
    check(parsed.candidates.size == 4 && parsed.unrecognizedLines.isEmpty()) { "candidati recupero: $parsed" }
    check(parsed.candidates[0].restSeconds == 90) { "recupero 90 s: ${parsed.candidates[0]}" }
    check(parsed.candidates[1].restSeconds == 60) { "pausa 1 min = 60 s: ${parsed.candidates[1]}" }
    check(parsed.candidates[2].restSeconds == 120) { "virgolette 120: ${parsed.candidates[2]}" }
    check(parsed.candidates[3].restSeconds == null) { "assente = null dichiarato: ${parsed.candidates[3]}" }
    check(parsed.candidates[0].name == "Panca piana" && parsed.candidates[0].sets == 4 &&
        parsed.candidates[0].weightKg == 60.0) { "nome/valori intatti: ${parsed.candidates[0]}" }

    // Recupero fuori intervallo: riga non riconosciuta, testo conservato
    val bad = parseOcrLines(listOf("Rematore 4x10 recupero 5"))
    check(bad.candidates.isEmpty() && bad.unrecognizedLines.size == 1) { "fuori intervallo rifiutato: $bad" }

    // Import: il recupero arriva nell'esercizio della scheda
    var cands = parsed.candidates
    for (i in cands.indices) cands = confirmOcrCandidate(cands, i).candidates
    val built = buildPlanFromOcrImport(cands, "id-364", "Scheda OCR 364", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.days[0].exercises[0].restSeconds == 90 && plan.days[0].exercises[1].restSeconds == 60 &&
        plan.days[0].exercises[3].restSeconds == null) {
        "recuperi in scheda: ${plan.days[0].exercises.map { it.restSeconds }}" }

    // Persistenza: recupero nel round-trip a 8 campi; legacy 6/7 campi ancora leggibili
    val roundTrip = parseOcrCandidates(serializeOcrCandidates(cands))
    check(roundTrip.size == 4 && roundTrip[0].restSeconds == 90 && roundTrip[3].restSeconds == null) {
        "round-trip recupero: $roundTrip" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga")[0].restSeconds == null) { "legacy 6 campi" }
    check(parseOcrCandidates("Panca|4|8|60.0|CONFERMATA|riga|Giornata A")[0].restSeconds == null) { "legacy 7 campi" }

    // --- (B) Anti-doppione etichetta ---
    val labelParsed = parseLabelLines(listOf(
        "Pasta di semola", "Energia 350 kcal", "Proteine 12 g", "Carboidrati 70 g", "Grassi 1,5 g", "Porzione 80 g"))
    val confirmed = confirmLabelCandidate(labelParsed.candidate).candidate
    val first = buildMealFromOcrLabel(confirmed, "m-1", "2026-12-23", "lunch")
    val firstMeal = first.meal ?: error("primo pasto non costruito: ${first.reason}")

    // Stessa data/tipo/alimento/quantita': doppione rifiutato con motivo
    val dup = buildMealFromOcrLabel(confirmed, "m-2", "2026-12-23", "lunch", existingMeals = listOf(firstMeal))
    check(dup.meal == null && (dup.reason ?: "").contains("doppione")) { "doppione rifiutato: $dup" }
    check(labelMealAlreadyImported(listOf(firstMeal), "2026-12-23", "LUNCH", " pasta di semola ", 80.0)) {
        "guardia normalizzata (tipo/nome)" }

    // Quantita' diversa o data diversa: NON un doppione, import consentito
    val otherQty = buildMealFromOcrLabel(confirmed, "m-3", "2026-12-23", "lunch",
        declaredGrams = 120.0, existingMeals = listOf(firstMeal))
    check(otherQty.meal != null) { "quantita' diversa consentita: ${otherQty.reason}" }
    val otherDate = buildMealFromOcrLabel(confirmed, "m-4", "2026-12-24", "lunch",
        existingMeals = listOf(firstMeal))
    check(otherDate.meal != null) { "data diversa consentita: ${otherDate.reason}" }

    println("OcrImport364Check OK")
}
