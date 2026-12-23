import it.evoluzione.evo4.ui.ocr.*
import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Verifica host passo 342 (fronte 2): motore OCR on-device (contratto
 * puro blocchi->righe e testi di esito onesti) e importazione dopo
 * revisione verso scheda vera (WorkoutPlanRecord) e pasto vero del
 * diario (FoodMealRecord). Nessuna importazione senza revisione,
 * rifiuti dichiarati, nessun valore inventato.
 */
fun main() {
    // --- Motore: blocchi -> righe pulite, ordine conservato ---
    val lines = ocrLinesFromEngineBlocks(listOf("Panca piana 4x8 60 kg\nSquat 5x5", "  \nCurl 3x12  "))
    check(lines == listOf("Panca piana 4x8 60 kg", "Squat 5x5", "Curl 3x12")) { "righe motore: $lines" }
    check(ocrLinesFromEngineBlocks(emptyList()).isEmpty()) { "blocchi vuoti" }
    check(ocrEngineOutcomeText(null, "boom").contains("non riuscito")) { "esito errore dichiarato" }
    check(ocrEngineOutcomeText(emptyList(), null).contains("nessun testo riconosciuto")) { "esito vuoto dichiarato" }
    check(ocrEngineOutcomeText(lines, null).contains("3 righe")) { "esito con conteggio" }
    check(OcrEngineInfo.STATUS_READY.contains("on-device")) { "stato motore onesto" }

    // --- Import scheda: senza revisione = rifiuto dichiarato ---
    val parsed = parseOcrLines(listOf("Panca piana 4x8 60 kg", "Squat 5x5 100 kg", "Plank"))
    val refused = buildPlanFromOcrImport(parsed.candidates, "id-1", "Scheda OCR", "Giornata A", "2026-12-23T00:00:00Z")
    check(refused.plan == null && refused.reason!!.contains("Nessun esercizio pronto")) { "import senza revisione rifiutato: $refused" }

    var cands = confirmOcrCandidate(parsed.candidates, 0).candidates
    cands = confirmOcrCandidate(cands, 1).candidates
    cands = discardOcrCandidate(cands, 2).candidates

    // Nome scheda vuoto = rifiuto; giornata vuota = rifiuto
    check(buildPlanFromOcrImport(cands, "id-1", "  ", "Giornata A", "2026-12-23T00:00:00Z").plan == null) { "nome vuoto rifiutato" }
    check(buildPlanFromOcrImport(cands, "id-1", "Scheda OCR", " ", "2026-12-23T00:00:00Z").plan == null) { "giornata vuota rifiutata" }

    val built = buildPlanFromOcrImport(cands, "id-1", "Scheda OCR", "Giornata A", "2026-12-23T00:00:00Z")
    val plan = built.plan ?: error("scheda non costruita: ${built.reason}")
    check(plan.name == "Scheda OCR" && !plan.isActive) { "scheda non attiva di default: $plan" }
    check(plan.days.size == 1 && plan.days[0].label == "Giornata A") { "giornata: ${plan.days}" }
    val exs = plan.days[0].exercises
    check(exs.size == 2) { "solo i 2 revisionati importati, scartato escluso: $exs" }
    check(exs[0].exerciseName == "Panca piana" && exs[0].targetSets == 4 && exs[0].targetReps == "8" && exs[0].targetWeightKg == 60.0 && exs[0].position == 0) { "panca importata: ${exs[0]}" }
    check(exs[1].exerciseName == "Squat" && exs[1].targetSets == 5 && exs[1].targetReps == "5" && exs[1].targetWeightKg == 100.0 && exs[1].position == 1) { "squat importato: ${exs[1]}" }
    check(ocrPlanImportDoneText(plan).contains("2 esercizi")) { "testo esito scheda" }

    // --- Import diario: senza revisione = rifiuto dichiarato ---
    val labelParsed = parseLabelLines(listOf("Pasta di semola", "Energia 350 kcal", "Proteine 12 g", "Carboidrati 70 g", "Grassi 1,5 g"))
    val mealRefused = buildMealFromOcrLabel(labelParsed.candidate, "m-1", "2026-12-23", "lunch")
    check(mealRefused.meal == null && mealRefused.reason!!.contains("Nessun alimento pronto")) { "import diario senza revisione rifiutato: $mealRefused" }

    val confirmedLabel = confirmLabelCandidate(labelParsed.candidate).candidate
    check(buildMealFromOcrLabel(confirmedLabel, "m-1", "2026-12-23", "brunch").meal == null) { "tipo pasto ignoto rifiutato" }
    val mealBuilt = buildMealFromOcrLabel(confirmedLabel, "m-1", "2026-12-23", "lunch")
    val meal = mealBuilt.meal ?: error("pasto non costruito: ${mealBuilt.reason}")
    check(meal.mealDate == "2026-12-23" && meal.mealType == "lunch" && meal.items.size == 1) { "pasto: $meal" }
    val item = meal.items[0]
    check(item.foodName == "Pasta di semola" && item.quantity == 100.0 && item.quantityUnit == "g") { "voce a 100 g: $item" }
    check(item.caloriesKcal == 350.0 && item.proteinG == 12.0 && item.carbohydrateG == 70.0 && item.fatG == 1.5) { "valori per 100 g importati: $item" }
    check(ocrLabelImportDoneText(meal).contains("100 g")) { "testo esito diario" }

    println("OcrImportCheck OK")
}
