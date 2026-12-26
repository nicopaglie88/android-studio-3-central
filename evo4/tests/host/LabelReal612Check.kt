import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.*
import it.evoluzione.evo4.ui.ocrlabel.parseLabelLines
import it.evoluzione.evo4.ui.ocrlabel.repairLabelLines

/** Lotto 612 (E4, collaudo reale 2026-12-26 09:09): foto etichetta vera
 *  di Nicola — Müller Maracuja (Hofer, tabella DE): per 100 g
 *  68 kcal · P 12,4 · C 3,5 · G 0,4 (valori veri dell'etichetta).
 *  (a) variante UNITA (nome+valore sulla stessa riga, tedesco);
 *  (b) variante FRAMMENTATA tipo ML Kit su vasetto curvo (nomi e
 *  valori su righe separate, energia spezzata «286 kJ /» + «68 kcal»);
 *  entrambe devono dare gli stessi valori veri e, a 200 g,
 *  136 kcal · P 24,8 · C 7,0 · G 0,8.
 *  (c) tabella intuita ma illeggibile -> LABEL_UNREADABLE onesto,
 *  mai analisi generica; «foto» non e' mai un alimento.
 *  (d) pasto fissato: lega l'analisi, la parola-pasto nel testo viene
 *  tolta e non ri-chiesta. */
fun main() {
    val united = listOf(
        "Müller Maracuja",
        "Brennwert 286 kJ / 68 kcal",
        "Fett 0,4 g",
        "Kohlenhydrate 3,5 g",
        "Eiweiß 12,4 g",
    )
    val fragmented = listOf(
        "Müller Maracuja",
        "Brennwert",
        "286 kJ /",
        "68 kcal",
        "Fett",
        "0,4 g",
        "Kohlenhydrate",
        "3,5 g",
        "Eiweiß",
        "12,4 g",
    )
    // riparazione righe: valore solo si riattacca al nutriente, energia ricomposta
    val repaired = repairLabelLines(fragmented)
    check(repaired.any { it.contains("Fett") && it.contains("0,4") }) { "riparazione Fett: $repaired" }
    check(repaired.any { it.contains("286") && it.contains("68 kcal") }) { "riparazione energia: $repaired" }
    check(repaired.any { it.contains("Eiweiß") && it.contains("12,4") }) { "riparazione Eiweiß: $repaired" }

    for ((label, lines) in listOf("unita" to united, "frammentata" to fragmented)) {
        val n = parseLabelLines(lines).candidate?.nutrients
        check(n != null) { "$label: candidato nullo" }
        check(n!!.kcalPer100 == 68.0 && n.proteinG == 12.4 && n.carbsG == 3.5 && n.fatG == 0.4) {
            "$label: valori veri per 100 g: $n" }
        val cls = classifyPhotoBlocks(lines)
        check(cls.kind == PhotoPhotoKind.LABEL) { "$label: classificazione LABEL: ${cls.kind}" }
        var line = labelChatLine(cls.label!!)
        line = bindLabelLine(line, 200.0, null)
        check(line.caloriesKcal == 136.0 && line.proteinG == 24.8 &&
            line.carbohydrateG == 7.0 && line.fatG == 0.8) {
            "$label: valori a 200 g: kcal=${line.caloriesKcal} P=${line.proteinG} C=${line.carbohydrateG} G=${line.fatG}" }
    }

    // (c) tabella con parole nutriente e numeri sparsi ma nessun valore
    // estraibile in forma coerente -> fallimento onesto
    val unreadable = listOf("Nährwertangaben", "Brennwert Fett Kohlenhydrate Eiweiß", "pro 100 g", "siehe Packung 42")
    val clsU = classifyPhotoBlocks(unreadable)
    check(clsU.kind == PhotoPhotoKind.LABEL_UNREADABLE) { "tabella illeggibile dichiarata: ${clsU.kind}" }
    check(LABEL_UNREADABLE_TEXT.contains("non letta")) { "testo onesto presente" }
    check(looksLikeLabelTable(unreadable)) { "sembra tabella" }
    check(!looksLikeLabelTable(listOf("ho corso 10 km oggi"))) { "testo libero non e' tabella" }

    // «foto» non e' mai un alimento, nemmeno se esiste nel catalogo
    val catalog = listOf(FoodItemRecord("foto", 100.0, "g", 63.0, 15.0, 1.0, 0.5, null, null))
    val parsedFoto = parseFoodChatWithMeal("colazione 200g foto", catalog)
    check(parsedFoto.parse.lines.isEmpty()) { "«foto» mai proposto come cibo: ${parsedFoto.parse.lines}" }
    check(parsedFoto.mealType == "breakfast") { "pasto dal testo resta: ${parsedFoto.mealType}" }

    // (d) pasto fissato lega tutte le analisi: parola-pasto nel testo
    // tolta, pasto = quello fissato, mai «riconosciuto» ne' richiesto
    val fixed = parseFoodChatWithMeal("colazione 200g foto", catalog, fixedMealType = "breakfast")
    check(fixed.mealType == "breakfast" && !fixed.mealMissing) { "pasto fissato vince: $fixed" }
    check(fixed.parse.lines.isEmpty()) { "colazione/foto non diventano cibi col pasto fissato: ${fixed.parse.lines}" }
    check(fixed.statusText.contains("pasto: Colazione")) { "stato dichiara il pasto fissato: ${fixed.statusText}" }
    println("LabelReal612Check OK")
}
