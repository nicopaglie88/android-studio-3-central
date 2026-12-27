import it.evoluzione.evo4.ui.foodchat.bindLabelLine
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.chatConversationMessages
import it.evoluzione.evo4.ui.foodchat.chatRenderedStatusTexts
import it.evoluzione.evo4.ui.foodchat.chatSavedMessage
import it.evoluzione.evo4.ui.foodchat.labelChatLine
import it.evoluzione.evo4.ui.foodchat.parseGeminiResponse
import it.evoluzione.evo4.ui.foodchat.parseOpenFoodFactsProduct
import java.io.File

fun ck668(cond: Boolean, msg: String) { if (!cond) throw AssertionError("SaveCommit668Check: $msg") }

/**
 * Lotto 668 (RILIEVO SESSIONE 1, 2026-12-27 01:20, build 927):
 * «Salva» SENZA EFFETTO con proposta legata a 200 g (totale 136 kcal,
 * Postworkout) — nessun salvataggio, nessun messaggio, proposta
 * invariata. Diagnosi col dato (regola 7): qui si riproduce su host
 * lo stato esatto della sessione (proposta barcode OFF + proposta
 * etichetta/Gemini aperte insieme, quantita' legata dal campo) e si
 * traccia il percorso del commit buildChatMeal -> pasto.
 *
 * ESITO DELLA TRACCIA (registrato nel check stesso):
 * - la logica pura del commit e' SANA in tutti i rami riprodotti:
 *   riga OFF, riga Gemini, doppia riga insieme -> pasto costruito,
 *   136 kcal a riga, tipo «postworkout» valido;
 * - il ramo di FALLIMENTO di buildChatMeal produce un testo che la
 *   composizione chat rende SOLO come secondo testo (coda, lotto
 *   656): fragile ma presente;
 * - il percorso di PERSISTENZA in FoodChatViewModel.confirm() NON
 *   ha invece NESSUNA superficie di fallimento: la coroutine chiama
 *   repository.saveMeal / store.writeRaw / onMealSaved senza
 *   try/catch e aggiorna lo stato SOLO alla fine — qualunque
 *   eccezione li' dentro lascia stato, proposta e totale invariati
 *   e nessun messaggio: la firma ESATTA del rilievo. Il lotto 669
 *   chiude quel buco (e porta il fallimento del commit in testa
 *   alla conversazione). Questo check fissa i rami sani perche' la
 *   correzione non li rompa.
 */
fun main() {
    // --- Stato sessione, riga 1: proposta BARCODE/OFF (risposta reale) ---
    val offJson = """{"code":"4061459025613","status":1,"status_verbose":"product found","product":{"brands":"Milsani","product_name":"Protein Pfirsich Maracuja","nutriments":{"carbohydrates_100g":3.5,"energy-kcal_100g":68,"energy_100g":285.1,"fat_100g":0.4,"proteins_100g":12.4,"salt_100g":0.13,"saturated-fat_100g":0.3,"sugars_100g":3.0,"fiber_100g":0.5}}}"""
    val off = parseOpenFoodFactsProduct(offJson, "4061459025613")
    ck668(off.proposal != null, "proposta OFF presente")
    val offLine = bindLabelLine(labelChatLine(off.proposal!!), 200.0, null)
    ck668(offLine.ready && kotlin.math.abs((offLine.caloriesKcal ?: -1.0) - 136.0) < 0.001,
        "riga OFF legata a 200 g = 136 kcal")

    // --- Stato sessione, riga 2: proposta ETICHETTA da Gemini (risposta reale di forma) ---
    val gemJson = """{"candidates":[{"content":{"parts":[{"text":"{\"nome\":\"Milsani Protein Pfirsich Maracuja\",\"kcal\":68,\"proteine_g\":12.4,\"carboidrati_g\":3.5,\"grassi_g\":0.4,\"zuccheri_g\":3.0,\"fibre_g\":null,\"sale_g\":0.13}"}]},"finishReason":"STOP"}]}"""
    val gem = parseGeminiResponse(gemJson)
    ck668(gem.proposal != null, "proposta Gemini presente")
    val gemLine = bindLabelLine(labelChatLine(gem.proposal!!), 200.0, null)
    ck668(gemLine.ready && kotlin.math.abs((gemLine.caloriesKcal ?: -1.0) - 136.0) < 0.001,
        "riga Gemini legata a 200 g = 136 kcal")

    // --- Commit: singola riga OFF (stato minimo della sessione) ---
    val single = buildChatMeal("id-668-a", "2026-12-27", "postworkout", listOf(offLine))
    ck668(single.meal != null && single.meal!!.items.size == 1 &&
        kotlin.math.abs(single.meal!!.totalCaloriesKcal - 136.0) < 0.001,
        "commit riga OFF sola: pasto da 136 kcal costruito")
    ck668(single.meal!!.mealType == "postworkout" && single.meal!!.source == "chat",
        "commit: tipo Postworkout e fonte chat")

    // --- Commit: DOPPIA PROPOSTA aperta insieme (ipotesi del rilievo) ---
    val double = buildChatMeal("id-668-b", "2026-12-27", "postworkout", listOf(offLine, gemLine))
    ck668(double.meal != null && double.meal!!.items.size == 2 &&
        kotlin.math.abs(double.meal!!.totalCaloriesKcal - 272.0) < 0.001,
        "commit doppia proposta: pasto costruito con ENTRAMBE le righe (272 kcal) — la doppia proposta NON blocca il commit")

    // --- Commit: riga Gemini sola ---
    val gemOnly = buildChatMeal("id-668-c", "2026-12-27", "postworkout", listOf(gemLine))
    ck668(gemOnly.meal != null && gemOnly.meal!!.items.size == 1,
        "commit riga Gemini sola: pasto costruito")

    // --- Ramo di fallimento del commit: il testo DEVE essere visibile ---
    val failed = buildChatMeal("id-668-d", "2026-12-27", "postworkout", emptyList())
    ck668(failed.meal == null && failed.statusText.isNotBlank(),
        "commit senza righe: fallimento dichiarato con testo, mai silenzioso nella logica")
    // Composizione chat ATTUALE (927): parseStatus = testo di legame,
    // savedMessage = testo di fallimento -> il fallimento esce SOLO
    // come secondo testo (coda conversazione, chatSavedMessage).
    val bindingText = "Quantita' legata all'etichetta: Protein Pfirsich Maracuja · 200,0 g — salva il pasto quando vuoi."
    val rendered = chatRenderedStatusTexts(bindingText, failed.statusText)
    ck668(rendered.size == 2 && chatSavedMessage(rendered) == failed.statusText &&
        chatConversationMessages(emptyList(), rendered).first().text == bindingText,
        "fragilita' 927 documentata: il fallimento del commit e' il SECONDO testo (coda), la testa resta il testo di legame")
    // Dopo il lotto 669 il ViewModel mette il fallimento in
    // parseStatus (testa): la stessa composizione lo rende PRIMO.
    val renderedFixed = chatRenderedStatusTexts(failed.statusText, null)
    ck668(chatConversationMessages(emptyList(), renderedFixed).first().text == failed.statusText &&
        chatSavedMessage(renderedFixed) == null,
        "composizione post-669: fallimento in parseStatus = PRIMO messaggio della conversazione, nessuna coda ambigua")

    // --- Guardia sul sorgente del ViewModel (il buco del rilievo) ---
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    val confirmBody = vm.substringAfter("fun confirm(mealType: String)").substringBefore("\n}")
    ck668(confirmBody.contains("commitSaveFailureText"),
        "confirm() instrada OGNI fallimento (commit e persistenza) su commitSaveFailureText: niente piu' esiti silenziosi")
    ck668(confirmBody.contains("catch"),
        "confirm() protegge la persistenza con try/catch: un'eccezione di salvataggio diventa un messaggio visibile")
    println("SaveCommit668Check OK")
}
