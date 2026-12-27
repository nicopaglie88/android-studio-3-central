import it.evoluzione.evo4.ui.foodchat.*
import java.io.File

/**
 * Lotti 664+665 — CORREZIONI DI NICOLA SULLA 926 (2026-12-26 23:23,
 * screenshot delle 23:23):
 * (1) blocco «Database e fonti» CHIUSO di default e fuori dal
 *     percorso di inserimento: nel pannello/chat non compaiono ne'
 *     il muro di spiegazioni ne' la riga tecnica di sincronizzazione;
 *     resta solo dietro la sua voce, in fondo alla card, da aprire
 *     apposta;
 * (2) CHAT ALIMENTI RIPRISTINATA: superficie conversazionale com'era
 *     prima della 924 — messaggi, proposte e salvataggi in forma di
 *     chat — con dentro le semplificazioni nuove: elenco a scomparsa
 *     del pasto in testa, riga icone fotocamera/galleria/microfono/
 *     codice a barre, pannello unico e vista compatta invariati.
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (1) fonti: chiuse di default, righe solo se aperte apposta
    check(!SOURCES_PANEL_DEFAULT_OPEN, "il pannello fonti e' CHIUSO di default")
    check(sourcesPanelLines(false, "scaricati 10 in 2 pagine").isEmpty(),
        "fonti chiuse: nessuna riga resa (ne' spiegazioni ne' sync)")
    check(sourcesPanelLines(false, null).isEmpty(), "fonti chiuse senza sync: nessuna riga")
    val open = sourcesPanelLines(true, "scaricati 10 in 2 pagine")
    check(open == CHAT_SOURCES_PANEL_LINES + "scaricati 10 in 2 pagine",
        "fonti aperte apposta: spiegazioni + riga sync, in quest'ordine")
    check(sourcesPanelLines(true, null) == CHAT_SOURCES_PANEL_LINES,
        "fonti aperte senza sync: solo le spiegazioni")
    check(sourcesPanelLines(true, "  ") == CHAT_SOURCES_PANEL_LINES,
        "sync bianca: non resa")

    val card = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    // la voce fonti sta UNA volta sola, in fondo alla card: dopo il
    // campo di scrittura e dopo «Salva» (fuori dal percorso)
    check(card.split("\"Database e fonti ›\"").size - 1 == 1, "la voce fonti compare una sola volta nella card")
    val sourcesIdx = card.indexOf("\"Database e fonti ›\"")
    check(sourcesIdx > card.indexOf("chatSendEnabled"), "la voce fonti sta dopo il riquadro di invio (in fondo, E21)")
    check(sourcesIdx > card.indexOf("Text(\"Salva\""), "la voce fonti sta dopo «Salva» (fuori dal percorso)")
    check(card.indexOf("sourcesPanelLines(showSources, state.historySyncText)") > sourcesIdx,
        "le righe fonti si rendono solo sotto la loro voce, via sourcesPanelLines")
    check(card.contains("mutableStateOf(SOURCES_PANEL_DEFAULT_OPEN)"),
        "lo stato del pannello nasce dal default chiuso")
    check(card.contains("remember(fixedMealType)"),
        "cambiando pasto il pannello fonti si richiude da solo")

    // (2) conversazione: ordine e ruoli dei messaggi
    val msgs = chatConversationMessages(
        listOf("Foto 1 caricata: testo letto"),
        listOf("Yogurt trovato nel database", "Pasto salvato nel diario"))
    check(msgs == listOf(
        ChatConversationMessage(true, "Foto 1 caricata: testo letto"),
        ChatConversationMessage(false, "Yogurt trovato nel database")),
        "conversazione: foto = messaggio di Nicola, esito = messaggio assistente, in ordine")
    check(chatSavedMessage(listOf("Yogurt trovato nel database", "Pasto salvato nel diario")) ==
        "Pasto salvato nel diario", "il salvataggio chiude la conversazione")
    check(chatSavedMessage(listOf("solo esito")) == null, "un solo testo: nessun salvataggio separato")
    check(chatConversationMessages(emptyList(), emptyList()).isEmpty(), "conversazione vuota onesta")

    // schermata: bolle, proposte in bolla, campo in fondo
    check(card.contains("chatConversationMessages(photoTexts, renderedStatusTexts)"),
        "la card rende la conversazione dalla logica pura")
    check(card.contains("EvoTokens.SurfaceAlt"), "le bolle assistente usano SurfaceAlt")
    check(card.contains("if (message.fromUser) EvoTokens.Primary else EvoTokens.SurfaceAlt"),
        "bolle di Nicola in verde, dell'assistente in SurfaceAlt")
    check(card.contains("chatSavedMessage(renderedStatusTexts)"), "il salvataggio e' un messaggio della chat")
    val inputIdx = card.lastIndexOf("TextField(text, { text = it }")
    check(inputIdx > card.indexOf("state.lines.forEachIndexed"),
        "il campo di scrittura sta DOPO le proposte (in fondo, forma chat)")
    check(inputIdx > card.indexOf("Text(\"Salva\""), "il campo sta dopo il blocco di salvataggio delle proposte")
    // E21: elenco a scomparsa sostituito dalla scelta nel riepilogo;
    // ingressi conservati sotto il «+», microfono nel riquadro.
    check(!card.contains("ExposedDropdownMenuBox"),
        "E21: elenco a scomparsa sostituito dalla scelta nel riepilogo Diario")
    check(card.contains("PhotoCamera") && card.contains("Icons.Filled.Image") &&
        card.contains("Icons.Filled.Mic") && card.contains("QrCodeScanner"),
        "ingressi fotocamera/galleria/microfono/barcode conservati (662 -> E21)")
    check(!card.contains("\"Come ieri\""), "chip «Come ieri» assente (682/E26, richiesta di Nicola)")
    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    check(diario.contains("panelMealCode") && diario.contains("bottomBar"),
        "pannello unico e vista compatta del Diario invariati (658+659)")

    println("DIARIO CHAT 664+665 OK — fonti chiuse di default e in fondo alla card; " +
        "chat conversazionale ripristinata (messaggi/proposte/salvataggio), campo in fondo")
}
