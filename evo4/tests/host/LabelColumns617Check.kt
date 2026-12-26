import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.classifyPhotoBlocks
import it.evoluzione.evo4.ui.foodchat.ocrDiagnosticText
import it.evoluzione.evo4.ui.foodchat.parseQuantityBinding
import it.evoluzione.evo4.ui.ocrlabel.pairColumnBlocks
import it.evoluzione.evo4.ui.ocrlabel.parseLabelLines

/**
 * Check host lotto 617 (E4-bis, seconda prova reale fallita sulla
 * 888 il 2026-12-26 09:36):
 * - LAYOUT A COLONNE della trascrizione VERA Mueller Maracuja
 *   (nomi in un blocco, valori in un altro): riaccoppiati per
 *   posizione, valori esatti 68 kcal - P 12,4 - C 3,5 - G 0,4;
 * - conteggi diversi: nessuna riparazione inventata;
 * - binding: «200g foto» lega SOLA quantita' (mai nome «foto»);
 * - record Diagnostica: kind + righe grezze complete.
 */
fun main() {
    val names = listOf("Brennwert", "Fett", "Kohlenhydrate", "Eiweiss")
    val values = listOf("286 kJ / 68 kcal", "0,4 g", "3,5 g", "12,4 g")
    val columns = names + values
    val paired = pairColumnBlocks(columns)
    check(paired.size == 4) { "colonne: attese 4 righe accoppiate, got $paired" }
    val parsed = parseLabelLines(columns)
    val cand = parsed.candidate ?: error("colonne: candidato nullo")
    check(cand.nutrients.kcalPer100 == 68.0) { "colonne kcal: ${cand.nutrients.kcalPer100}" }
    check(cand.nutrients.fatG == 0.4) { "colonne grassi: ${cand.nutrients.fatG}" }
    check(cand.nutrients.carbsG == 3.5) { "colonne carboidrati: ${cand.nutrients.carbsG}" }
    check(cand.nutrients.proteinG == 12.4) { "colonne proteine: ${cand.nutrients.proteinG}" }
    val cls = classifyPhotoBlocks(listOf(columns.joinToString("\n")))
    check(cls.kind == PhotoPhotoKind.LABEL) { "colonne: classificazione ${cls.kind}, attesa LABEL" }

    val mismatched = pairColumnBlocks(names + values.drop(1))
    check(mismatched == names + values.drop(1)) { "conteggi diversi: nessuna riparazione inventata" }
    val short = pairColumnBlocks(listOf("Fett", "Eiweiss", "0,4 g", "12,4 g"))
    check(short.size == 4 && short[0] == "Fett") { "blocchi <3: nessuna riparazione" }

    val b1 = parseQuantityBinding("200g foto") ?: error("binding 200g foto nullo")
    check(b1.grams == 200.0 && b1.name == null) { "binding «200g foto»: $b1 (nome deve essere null)" }
    val b2 = parseQuantityBinding("200 grammi di questo") ?: error("binding questo nullo")
    check(b2.grams == 200.0 && b2.name == null) { "binding «di questo»: $b2" }
    val b3 = parseQuantityBinding("200 grammi di farina avena") ?: error("binding farina nullo")
    check(b3.grams == 200.0 && b3.name == "farina avena") { "binding nome vero: $b3" }
    // «etichetta» da solo: nessun legame possibile (null) — mai un nome prodotto.
    check(parseQuantityBinding("etichetta") == null) { "binding «etichetta»: deve essere null" }
    check(parseQuantityBinding("foto") == null) { "binding «foto»: deve essere null" }

    val rec = ocrDiagnosticText(listOf("Brennwert\n286 kJ / 68 kcal", "Fett 0,4 g"), PhotoPhotoKind.LABEL, 123L)
    check(rec.contains("kind=LABEL") && rec.contains("286 kJ / 68 kcal") && rec.contains("Fett 0,4 g")) {
        "record diagnostica incompleto" }
    println("LabelColumns617Check OK")
}
