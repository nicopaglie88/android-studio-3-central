import it.evoluzione.evo4.ui.foodchat.PhotoFlowAction
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.bindLabelLine
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.classifyPhotoBlocks
import it.evoluzione.evo4.ui.foodchat.labelChatLine
import it.evoluzione.evo4.ui.foodchat.mergeTwoPhotos
import it.evoluzione.evo4.ui.foodchat.photoFlowAction
import it.evoluzione.evo4.ui.foodchat.referencedChatPhoto
import it.evoluzione.evo4.ui.foodchat.registerChatPhoto
import it.evoluzione.evo4.ui.foodchat.removeChatPhoto

fun ck634(cond: Boolean, msg: String) { if (!cond) throw AssertionError("PhotoBench634Check: $msg") }

/**
 * Lotto 634 (direttiva di Nicola del 2026-12-26 15:19): BANCO PROVE
 * INTERNO del percorso foto alimenti, end-to-end (classificazione ->
 * azione di flusso -> legame quantita' -> pasto costruito), sui
 * casi VERI delle prove di campo di Nicola — non su nuove prove sue:
 *  A. etichetta vera Mueller Maracuja (trascrizione della foto vera,
 *     varianti unita / frammentata / a colonne dei test 612 e 617);
 *  B. foto n. 6 fallita (15:19): blocchi verbatim dallo screenshot
 *     (codice a barre e nome storpiato, nessuna tabella);
 *  C. confezione + tabella in due foto = un solo prodotto;
 *  D. tabella vista ma illeggibile = dichiarazione onesta;
 *  E. gestione foto: elimina la Foto 1, la Foto 2 resta richiamabile
 *     coi suoi numeri, la Foto 1 non e' piu' richiamabile.
 * Le righe OCR ML Kit blocco-per-blocco restano quelle registrate
 * dal canale Diagnostica (lotto 617/620): questo banco copre ogni
 * forma di layout che quel canale e le prove di campo hanno mostrato.
 */
fun main() {
    // ---- A. Etichetta vera, tre layout, stesso esito esatto ----
    val variants = listOf(
        listOf("Müller Maracuja", "Brennwert 286 kJ / 68 kcal", "Fett 0,4 g",
            "Kohlenhydrate 3,5 g", "Eiweiß 12,4 g"),
        listOf("Müller Maracuja", "Brennwert", "286 kJ /", "68 kcal", "Fett", "0,4 g",
            "Kohlenhydrate", "3,5 g", "Eiweiß", "12,4 g"),
        listOf("Brennwert", "Fett", "Kohlenhydrate", "Eiweiss",
            "286 kJ / 68 kcal", "0,4 g", "3,5 g", "12,4 g"),
    )
    for ((i, lines) in variants.withIndex()) {
        val cls = classifyPhotoBlocks(lines)
        ck634(cls.kind == PhotoPhotoKind.LABEL, "A$i: classificazione LABEL, got ${cls.kind}")
        ck634(photoFlowAction(cls.kind) == PhotoFlowAction.PROPOSE_LABEL, "A$i: azione proposta")
        var line = labelChatLine(cls.label!!)
        line = bindLabelLine(line, 200.0, null)
        val meal = buildChatMeal("bench-a$i", "2026-12-26", "breakfast", listOf(line))
        ck634(meal.meal != null, "A$i: pasto costruito dalla foto")
        val item = meal.meal!!.items.single()
        ck634(item.caloriesKcal == 136.0 && item.proteinG == 24.8 &&
            item.carbohydrateG == 7.0 && item.fatG == 0.8,
            "A$i: valori pasto a 200 g esatti: $item")
    }

    // ---- B. Foto n. 6 (confezione/codice a barre): STOP totale ----
    val field6 = listOf("Wö61459025613", "Nenet /bega", "/nengja", "400 g")
    val clsB = classifyPhotoBlocks(field6)
    ck634(photoFlowAction(clsB.kind) == PhotoFlowAction.STOP_NO_TABLE,
        "B: la foto senza tabella si ferma (azione STOP), kind=${clsB.kind}")
    ck634(clsB.label == null, "B: nessuna proposta etichetta inventata")

    // ---- C. Due foto = un prodotto ----
    val merged = mergeTwoPhotos(
        listOf("Skyr Bianco"),
        listOf("Valori nutrizionali", "Energia 260 kJ / 62 kcal", "Grassi 0,2 g",
            "Carboidrati 4,0 g", "Proteine 11,0 g"),
    )
    ck634(merged != null && merged.name == "Skyr Bianco" &&
        merged.nutrients.kcalPer100 == 62.0 && merged.nutrients.proteinG == 11.0,
        "C: confezione+tabella fuse in un prodotto: $merged")

    // ---- D. Tabella illeggibile: onesta, mai generica ----
    val clsD = classifyPhotoBlocks(
        listOf("Nährwertangaben", "Brennwert Fett Kohlenhydrate Eiweiß", "pro 100 g", "siehe Packung 42"))
    ck634(clsD.kind == PhotoPhotoKind.LABEL_UNREADABLE &&
        photoFlowAction(clsD.kind) == PhotoFlowAction.HONEST_UNREADABLE,
        "D: tabella illeggibile -> dichiarazione onesta, got ${clsD.kind}")

    // ---- E. Gestione foto in chat (lotto 633) ----
    var photos = registerChatPhoto(emptyList(), PhotoPhotoKind.FREE_TEXT).first
    val labelCls = classifyPhotoBlocks(variants[0])
    photos = registerChatPhoto(photos, labelCls.kind, labelCls.label).first
    ck634(photos.map { it.number } == listOf(1, 2), "E: foto numerate 1 e 2")
    val (afterRemove, removed) = removeChatPhoto(photos, 1)
    ck634(removed?.number == 1 && afterRemove.map { it.number } == listOf(2),
        "E: Foto 1 eliminata, Foto 2 resta col suo numero")
    ck634(referencedChatPhoto(afterRemove, "200g della foto 1") == null,
        "E: la foto eliminata non e' piu' richiamabile")
    ck634(referencedChatPhoto(afterRemove, "200g della foto 2")?.label != null,
        "E: la Foto 2 resta richiamabile con la sua tabella")
    val (unchanged, none) = removeChatPhoto(afterRemove, 99)
    ck634(none == null && unchanged == afterRemove, "E: eliminare una foto inesistente non cambia nulla")

    println("PhotoBench634Check OK")
}
