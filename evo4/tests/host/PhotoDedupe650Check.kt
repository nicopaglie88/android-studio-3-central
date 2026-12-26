import it.evoluzione.evo4.ui.foodchat.ChatPhoto
import it.evoluzione.evo4.ui.foodchat.LABEL_UNREADABLE_TEXT
import it.evoluzione.evo4.ui.foodchat.PHOTO_NO_TABLE_STOP_TEXT
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.photoRefusalStatus
import java.io.File

fun ck650(cond: Boolean, msg: String) { if (!cond) throw AssertionError("PhotoDedupe650Check: $msg") }

/**
 * Lotti 650+651 (difetti da collaudo 902, screenshot di Nicola
 * 2026-12-26 16:23):
 * (650) dopo «Analizza» su «200g della foto» il rifiuto usciva DUE
 * volte (stop 631 + secondo testo di binding nel ViewModel) e la
 * dichiarazione «Foto N caricata» era anteposta allo stato pur
 * essendo gia' resa dalla riga foto: il rifiuto canonico e' UNO
 * (photoRefusalStatus) e lo stato non duplica la dichiarazione.
 * (651) il muro tecnico di sincronizzazione storico in testa alla
 * chat («scaricati N in M pagine…») si rende SOLO dentro il
 * pannello «Database e fonti ›» (showSources), mai fuori.
 */
fun main() {
    val freeText = ChatPhoto(1, PhotoPhotoKind.FREE_TEXT)
    ck650(photoRefusalStatus(freeText) == PHOTO_NO_TABLE_STOP_TEXT,
        "foto senza tabella: il rifiuto di binding e' IDENTICO allo stop mostrato al caricamento (uno solo)")
    val unreadable = ChatPhoto(2, PhotoPhotoKind.LABEL_UNREADABLE)
    ck650(photoRefusalStatus(unreadable) == LABEL_UNREADABLE_TEXT,
        "tabella non letta: il rifiuto e' il testo onesto unico del 612/617")
    val packaging = ChatPhoto(3, PhotoPhotoKind.PACKAGING, packagingName = "Müller")
    ck650(photoRefusalStatus(packaging)?.contains("senza una tabella letta") == true,
        "confezione senza tabella: un solo testo di rifiuto, col numero foto")
    val label = ChatPhoto(4, PhotoPhotoKind.LABEL)
    ck650(photoRefusalStatus(label) == null,
        "foto con tabella: nessun rifiuto, il binding procede con la proposta")

    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    ck650(vm.contains("photoRefusalStatus(refPhoto)"),
        "il ViewModel usa il rifiuto canonico nel ramo di binding foto")
    ck650(!vm.contains("caricata ma senza una tabella letta: non posso legare"),
        "il secondo testo di rifiuto del ViewModel e' sparito (niente duplicato)")
    ck650(!vm.contains("parseStatus = declaration +"),
        "la dichiarazione foto non e' piu' anteposta allo stato (la rende la riga foto)")

    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    ck650(screen.split("historySyncText").size - 1 == 1,
        "historySyncText ha UN solo rendering nella schermata chat")
    // Lotto 664 (correzioni sulla 926): il pannello fonti e' in FONDO
    // alla card e le sue righe passano da sourcesPanelLines — la riga
    // sync si rende SOLO li', dopo tutto il percorso di inserimento.
    val sourcesIdx = screen.indexOf("sourcesPanelLines(showSources, state.historySyncText)")
    val syncIdx = screen.indexOf("state.historySyncText")
    val mealIdx = screen.indexOf("Pasto fissato")
    ck650(sourcesIdx >= 0 && syncIdx == sourcesIdx + "sourcesPanelLines(showSources, ".length && syncIdx > mealIdx,
        "l'esito sync si rende SOLO dentro il pannello «Database e fonti» in fondo alla card (lotto 664)")
    println("PhotoDedupe650Check OK")
}
