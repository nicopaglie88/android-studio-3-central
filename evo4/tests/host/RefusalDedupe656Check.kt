import it.evoluzione.evo4.ui.foodchat.ChatPhoto
import it.evoluzione.evo4.ui.foodchat.PHOTO_NO_TABLE_STOP_TEXT
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.chatRenderedStatusTexts
import it.evoluzione.evo4.ui.foodchat.ocrChatStatusText
import java.io.File

fun ck656(cond: Boolean, msg: String) { if (!cond) throw AssertionError("RefusalDedupe656Check: $msg") }

fun occurrences(haystack: String, needle: String): Int {
    var count = 0
    var from = 0
    while (true) {
        val i = haystack.indexOf(needle, from)
        if (i < 0) return count
        count++
        from = i + needle.length
    }
}

/**
 * Lotto 656 (difetto di campo su 918, screenshot Nicola 2026-12-26
 * 18:52 — testo ESATTO nel banco, caso-09): il rifiuto foto
 * PHOTO_NO_TABLE_STOP_TEXT compariva DUE volte identico nel corpo
 * analisi, sotto «Analizza». Il check 650 modellava il binding e
 * non lo vedeva; la causa vera e' di COMPOSIZIONE: il ViewModel
 * pubblicava current(parseStatus), che copia lo stesso testo in
 * savedMessage, e la schermata rendeva ENTRAMBI i campi.
 * Questo check compone il corpo reso come fa la schermata
 * (dichiarazione foto + inputStatus + testi di stato dalla
 * composizione chatRenderedStatusTexts) e conta le occorrenze
 * del testo di campo esatto: devono essere UNA.
 */
fun main() {
    // Stato nella forma del guasto 918: stesso rifiuto in entrambi i campi.
    val rendered = chatRenderedStatusTexts(PHOTO_NO_TABLE_STOP_TEXT, PHOTO_NO_TABLE_STOP_TEXT)
    ck656(rendered == listOf(PHOTO_NO_TABLE_STOP_TEXT),
        "stesso testo in parseStatus e savedMessage = reso UNA volta sola")

    // Corpo analisi composto come nello screenshot 18:52.
    val photo = ChatPhoto(1, PhotoPhotoKind.FREE_TEXT)
    val fieldBlocks = listOf("Brennwert / Energia", "4 061459 025613", "Kohlenhydrate")
    val body = buildString {
        append(photo.declarationText()).append('\n')
        append(ocrChatStatusText(fieldBlocks)).append('\n')
        rendered.forEach { append(it).append('\n') }
    }
    ck656(occurrences(body, PHOTO_NO_TABLE_STOP_TEXT) == 1,
        "corpo di campo 18:52 composto: il rifiuto esatto compare UNA volta (era 2 su 918)")
    ck656(occurrences(body, "nessuna tabella nutrizionale riconosciuta") == 1,
        "anche la dichiarazione foto resta singola nel corpo composto")

    // Testi DISTINTI non si perdono: stato + messaggio di salvataggio restano entrambi.
    val distinct = chatRenderedStatusTexts("Stato analisi", "Pasto salvato nel diario")
    ck656(distinct == listOf("Stato analisi", "Pasto salvato nel diario"),
        "testi distinti: entrambi resi, in ordine")
    ck656(chatRenderedStatusTexts(null, null).isEmpty() &&
        chatRenderedStatusTexts("  ", "").isEmpty(),
        "vuoti/bianchi: nessun testo reso")

    // Radice nel ViewModel: mai piu' current(parseStatus) (doppia copia).
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    ck656(!vm.contains("current(parseStatus)"),
        "il ViewModel non copia piu' parseStatus in savedMessage (radice del duplicato)")
    // Schermata: entrambi gli slot passano dalla composizione unica.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck656(screen.contains("chatRenderedStatusTexts(state.parseStatus, state.savedMessage)"),
        "la schermata compone i testi di stato con chatRenderedStatusTexts")
    // Lotto 665: la composizione in messaggi vive nella logica pura —
    // primo testo = messaggio analisi, secondo = messaggio salvataggio.
    val logic = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/ChatInputLogic.kt").readText()
    ck656(logic.contains("statusTexts.firstOrNull()") && logic.contains("statusTexts.getOrNull(1)"),
        "slot analisi = primo testo distinto, slot salvataggio = secondo (mai una ripetizione)")
    ck656(screen.contains("chatConversationMessages(photoTexts, renderedStatusTexts)") &&
        screen.contains("chatSavedMessage(renderedStatusTexts)"),
        "la schermata rende i testi come messaggi di conversazione (lotto 665)")
    println("RefusalDedupe656Check OK")
}
