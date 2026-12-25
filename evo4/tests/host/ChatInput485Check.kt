import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*

/** Passo 485: ingressi chat a UN TAP — (a) tap -> azione immediata con zero
 *  passaggi intermedi (fotocamera/foto/microfono/barcode), (b) testo OCR
 *  unito e pronto per l'analisi automatica, vuoto dichiarato onesto,
 *  (c) dettatura: primo risultato utile, indisponibilita' dichiarata. */
fun main() {
    // (a) un tap = l'azione parte, nessun passaggio intermedio
    check(chatInputActionFor("fotocamera") == ChatInputAction.CAMERA_CAPTURE) { "fotocamera -> cattura" }
    check(chatInputActionFor("Foto / screen") == ChatInputAction.PHOTO_PICKER) { "foto -> selettore" }
    check(chatInputActionFor("microfono") == ChatInputAction.SPEECH_RECOGNITION) { "microfono -> dettatura" }
    check(chatInputActionFor("codice a barre") == ChatInputAction.BARCODE_SCAN) { "barcode -> scanner" }
    check(chatInputActionFor("testo") == ChatInputAction.NONE) { "testo -> nessuna azione" }
    listOf("fotocamera", "foto", "microfono", "barcode", "testo", "altro").forEach { src ->
        check(chatInputIntermediateSteps(src) == 0) { "zero passaggi intermedi per $src" }
    }

    // (b) OCR -> testo chat: blocchi e righe uniti, vuoti fuori
    val text = ocrBlocksToChatText(listOf("postworkout 50g\nfarina avena", "  ", "100g riso"))
    check(text == "postworkout 50g farina avena 100g riso") { "testo OCR unito: $text" }
    check(ocrBlocksToChatText(emptyList()).isBlank()) { "nessun blocco -> testo vuoto" }
    check(ocrChatStatusText(listOf("50g riso")).contains("analizzata")) { "stato OCR con testo: analizzata" }
    check(!ocrChatStatusText(listOf("50g riso")).contains("50g riso")) { "stato OCR: mai testo grezzo in chat (lotto 585)" }
    check(ocrChatStatusText(emptyList()).contains("Nessun testo letto")) { "stato OCR vuoto onesto" }

    // il testo OCR entra nell'analisi come il testo scritto (esempio guida)
    val catalog = listOf(FoodItemRecord("Farina avena", 100.0, "g", 370.0, 13.0, 60.0, 7.0, null, null))
    val parsed = parseFoodChatWithMeal(ocrBlocksToChatText(listOf("postworkout 50g farina avena")), catalog)
    check(parsed.mealType == "postworkout" && parsed.parse.lines.single().quantityG == 50.0) {
        "OCR -> analisi: pasto e quantita' riconosciuti: $parsed" }

    // (c) dettatura: primo risultato utile; vuoto -> null; testi onesti
    check(speechResultText(listOf("  ", "pranzo 200g riso")) == "pranzo 200g riso") { "primo risultato utile" }
    check(speechResultText(emptyList()) == null && speechResultText(listOf(" ")) == null) { "dettatura vuota -> null" }
    check(SPEECH_UNAVAILABLE_TEXT.contains("non disponibile")) { "indisponibilita' dichiarata" }
    check(SPEECH_EMPTY_TEXT.contains("Non ho riconosciuto")) { "vuoto dichiarato" }
    println("ChatInput485Check OK")
}
