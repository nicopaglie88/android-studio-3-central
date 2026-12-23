import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*

/**
 * Verifica host CORREZIONE 362 parte C (Nicola, collaudo reale 2026-12-23
 * 15:11): piu' cibi di seguito SENZA virgola, segmentati sui blocchi
 * quantita'+nome. Esempi obbligatori di Nicola: «200g pollo 100g riso»,
 * «200 g riso, 150 g pollo», «riso 200g pollo 150g». Piu' regressioni:
 * unita' staccata senza virgola, nome composto, singolo senza quantita'.
 */
fun main() {
    val pollo = FoodItemRecord("Pollo petto", 100.0, "g", 165.0, 31.0, 0.0, 3.6, null, null)
    val riso = FoodItemRecord("Riso precotto", 100.0, "g", 130.0, 2.7, 28.0, 0.3, null, null)
    val catalog = buildIntegratedCatalog(emptyList(), listOf(pollo, riso))
    check(catalog.size == 2) { "catalogo fixture: $catalog" }

    // Esempio 1 di Nicola: quantita' attaccata in testa, solo spazio
    val p1 = parseFoodChat("200g pollo 100g riso", catalog)
    check(p1.lines.size == 2) { "es1 numero cibi: ${p1.lines}" }
    check(p1.lines[0].requestedName.contains("pollo", true) && p1.lines[0].quantityG == 200.0) { "es1 pollo 200: ${p1.lines[0]}" }
    check(p1.lines[1].requestedName.contains("riso", true) && p1.lines[1].quantityG == 100.0) { "es1 riso 100: ${p1.lines[1]}" }
    check(p1.lines.all { it.found }) { "es1 trovati: ${p1.lines}" }
    check(Math.abs(p1.lines[0].caloriesKcal!! - 330.0) < 0.1 && Math.abs(p1.lines[1].caloriesKcal!! - 130.0) < 0.1) { "es1 kcal: ${p1.lines}" }

    // Esempio 2 di Nicola: con virgola e unita' staccata (gia' valido, regressione)
    val p2 = parseFoodChat("200 g riso, 150 g pollo", catalog)
    check(p2.lines.size == 2 && p2.lines[0].quantityG == 200.0 && p2.lines[1].quantityG == 150.0) { "es2: ${p2.lines}" }
    check(p2.lines[0].requestedName.contains("riso", true) && p2.lines[1].requestedName.contains("pollo", true)) { "es2 nomi: ${p2.lines}" }

    // Esempio 3 di Nicola: quantita' in coda, solo spazio
    val p3 = parseFoodChat("riso 200g pollo 150g", catalog)
    check(p3.lines.size == 2) { "es3 numero cibi: ${p3.lines}" }
    check(p3.lines[0].requestedName.contains("riso", true) && p3.lines[0].quantityG == 200.0) { "es3 riso 200: ${p3.lines[0]}" }
    check(p3.lines[1].requestedName.contains("pollo", true) && p3.lines[1].quantityG == 150.0) { "es3 pollo 150: ${p3.lines[1]}" }
    check(p3.lines.all { it.found }) { "es3 trovati: ${p3.lines}" }

    // Unita' staccata senza virgola: «200 g riso 150 g pollo»
    val p4 = parseFoodChat("200 g riso 150 g pollo", catalog)
    check(p4.lines.size == 2 && p4.lines[0].quantityG == 200.0 && p4.lines[1].quantityG == 150.0) { "unita staccata: ${p4.lines}" }

    // Quantita' in coda con unita' staccata: «riso 200 g pollo 150 g»
    val p5 = parseFoodChat("riso 200 g pollo 150 g", catalog)
    check(p5.lines.size == 2 && p5.lines[0].quantityG == 200.0 && p5.lines[1].quantityG == 150.0) { "coda staccata: ${p5.lines}" }

    // Blocchi grezzi della segmentazione
    check(splitQuantityBlocks("200g pollo 100g riso") == listOf("200g pollo", "100g riso")) { "blocchi es1" }
    check(splitQuantityBlocks("riso 200g pollo 150g") == listOf("riso 200g", "pollo 150g")) { "blocchi es3" }
    check(splitQuantityBlocks("pollo") == listOf("pollo")) { "singolo senza quantita'" }

    // Singolo senza quantita' resta proposta dichiarata; «e» resta separatore
    val p6 = parseFoodChat("pollo e riso", catalog)
    check(p6.lines.size == 2 && p6.lines.all { it.quantityWasProposed }) { "separatore e: ${p6.lines}" }

    println("FoodChatMultiItemCheck OK: esempi di Nicola «200g pollo 100g riso» (330+130 kcal), «200 g riso, 150 g pollo», «riso 200g pollo 150g» segmentati e trovati; unita' staccata testa/coda senza virgola; singolo e separatore «e» invariati")
}
