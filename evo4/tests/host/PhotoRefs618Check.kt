import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.ChatPhoto
import it.evoluzione.evo4.ui.foodchat.LabelPhotoProposal
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.isNonFoodPhrase
import it.evoluzione.evo4.ui.foodchat.parseFoodChat
import it.evoluzione.evo4.ui.foodchat.parseQuantityBinding
import it.evoluzione.evo4.ui.foodchat.referencedChatPhoto
import it.evoluzione.evo4.ui.foodchat.registerChatPhoto
import it.evoluzione.evo4.ui.ocrlabel.LabelNutrients

/**
 * Check host lotti 618+619 (E4-ter, terza prova reale fallita sulla
 * 891 il 2026-12-26 11:35 + requisito foto dichiarate/richiamabili
 * delle 12:28):
 * - «200g di questo» NON produce nessuna riga alimento (il guasto
 *   campo: riga «di questo — NON trovato» + ricerca web assurda);
 * - le frasi di soli riferimenti non sono mai nomi, anche nel binding;
 * - un nome vero con «di» («200g di pollo») resta un alimento;
 * - foto numerate: registrazione progressiva, dichiarazione
 *   «Foto N caricata», richiamo per numero e per riferimento
 *   (l'ultimo caricato), numero inesistente = nessun richiamo.
 */
fun main() {
    val catalog = listOf(
        FoodItemRecord("pollo", 100.0, "g", 110.0, 23.0, 0.0, 2.0, null, null),
    )

    // Il guasto campo, riprodotto: quantita' + riferimento deittico.
    val g1 = parseFoodChat("200g di questo", catalog)
    check(g1.lines.isEmpty()) { "«200g di questo»: righe ${g1.lines} (attese 0)" }
    check(g1.rejectedSegments >= 1) { "«200g di questo»: segmento non dichiarato rifiutato" }
    val g2 = parseFoodChat("200 grammi della foto 1", catalog)
    check(g2.lines.isEmpty()) { "«della foto 1»: righe ${g2.lines} (attese 0)" }
    val g3 = parseFoodChat("200g di questa etichetta", catalog)
    check(g3.lines.isEmpty()) { "«di questa etichetta»: righe ${g3.lines} (attese 0)" }

    // Nome vero: «di pollo» non e' una frase di riferimenti.
    check(!isNonFoodPhrase("di pollo")) { "«di pollo» scambiato per riferimento" }
    check(isNonFoodPhrase("di questo")) { "«di questo» non riconosciuto come riferimento" }
    check(isNonFoodPhrase("della foto 2")) { "«della foto 2» non riconosciuto come riferimento" }
    check(!isNonFoodPhrase("foto di pollo")) { "«foto di pollo»: contiene un nome vero" }

    // Binding: sola quantita' per i riferimenti, nome vero intatto.
    val b1 = parseQuantityBinding("200 grammi della foto 1") ?: error("binding foto 1 nullo")
    check(b1.grams == 200.0 && b1.name == null) { "binding «della foto 1»: $b1" }
    val b2 = parseQuantityBinding("200 grammi di farina avena") ?: error("binding farina nullo")
    check(b2.grams == 200.0 && b2.name == "farina avena") { "binding nome vero: $b2" }

    // Foto numerate e richiamabili.
    val nutrients = LabelNutrients(68.0, 12.4, 3.5, null, 0.4, null, null, null, null)
    val proposal = LabelPhotoProposal("Muller", nutrients)
    var photos: List<ChatPhoto> = emptyList()
    val r1 = registerChatPhoto(photos, PhotoPhotoKind.LABEL, proposal, null); photos = r1.first
    check(r1.second.number == 1) { "prima foto: numero ${r1.second.number}" }
    check(r1.second.declarationText().startsWith("Foto 1 caricata")) {
        "dichiarazione foto 1: ${r1.second.declarationText()}" }
    val r2 = registerChatPhoto(photos, PhotoPhotoKind.PACKAGING, null, "Muller"); photos = r2.first
    check(r2.second.number == 2) { "seconda foto: numero ${r2.second.number}" }
    check(r2.second.declarationText().startsWith("Foto 2 caricata")) {
        "dichiarazione foto 2: ${r2.second.declarationText()}" }

    val byNumber = referencedChatPhoto(photos, "200g della foto 1")
    check(byNumber?.number == 1 && byNumber?.label != null) { "richiamo foto 1: $byNumber" }
    val byDeictic = referencedChatPhoto(photos, "200g di questo")
    check(byDeictic?.number == 2) { "richiamo deittico = ultima foto: $byDeictic" }
    check(referencedChatPhoto(photos, "200g della foto 9") == null) { "foto 9 inesistente: deve essere null" }
    check(referencedChatPhoto(photos, "200g pollo") == null) { "nessun riferimento: deve essere null" }
    check(referencedChatPhoto(emptyList(), "200g di questo") == null) { "nessuna foto: deve essere null" }

    println("PhotoRefs618Check OK")
}
