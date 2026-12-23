import it.evoluzione.evo4.ui.ocrlabel.*

/**
 * Passo 401 (A, fronte 2): un'importazione OCR etichetta riuscita
 * CONSUMA la revisione — candidato nullo e righe chiuse, testo che lo
 * dichiara, seconda importazione dalla stessa lettura rifiutata con
 * motivo anche cambiando quantita'/tipo; un rifiuto non consuma nulla.
 */
fun main() {
    val parsed = parseLabelLines(
        listOf(
            "Barretta proteica cioccolato",
            "Energia 850 kJ / 203 kcal",
            "Proteine 20 g",
            "Carboidrati 22,5 g",
            "Grassi 7 g",
            "### ///",
        )
    )
    val candidate = confirmLabelCandidate(parsed.candidate).candidate
        ?: error("candidato confermato atteso")

    // Import rifiutato (data non valida): la revisione NON viene consumata.
    val refused = buildMealFromOcrLabel(candidate, "m-0", "2026-12-23", "TipoInesistente")
    check(refused.meal == null) { "tipo pasto non valido deve rifiutare: $refused" }
    check(importableLabelFood(candidate) != null) { "rifiuto non deve consumare la revisione" }

    val built = buildMealFromOcrLabel(candidate, "m-1", "2026-12-23", "lunch")
    val meal = built.meal ?: error("pasto non costruito: ${built.reason}")

    // La voce di catalogo chat si legge dal candidato PRIMA del consumo.
    check(labelFoodCatalogEntry(candidate)?.caloriesKcal == 203.0) { "catalogo prima del consumo" }

    val consumed = consumeOcrLabelReviewAfterImport(meal)
    check(consumed.candidate == null) { "candidato consumato: ${consumed.candidate}" }
    check(consumed.unrecognizedLines.isEmpty()) { "righe consumate: ${consumed.unrecognizedLines}" }
    check(consumed.text.contains("Revisione chiusa")) { "chiusura dichiarata: ${consumed.text}" }
    check(consumed.text.contains("nuova lettura")) { "nuova lettura richiesta: ${consumed.text}" }
    check(consumed.text.contains("quantita' o tipo pasto")) { "anti-doppione dichiarato: ${consumed.text}" }

    // Seconda importazione dal candidato consumato, anche con quantita'/tipo diversi: rifiuto dichiarato.
    val again = buildMealFromOcrLabel(consumed.candidate, "m-2", "2026-12-23", "dinner", declaredGrams = 50.0)
    check(again.meal == null && again.reason!!.contains("Nessun alimento pronto")) {
        "re-import dalla revisione consumata rifiutato: $again" }

    // La revisione consumata serializzata resta vuota al riavvio (persistenza chiusa).
    check(parseLabelCandidate(serializeLabelCandidate(consumed.candidate)) == null) { "round-trip candidato nullo" }
    check(parseLabelUnrecognized(serializeLabelUnrecognized(consumed.unrecognizedLines)).isEmpty()) { "round-trip righe vuote" }

    println("OcrLabelConsumed401Check OK")
}
