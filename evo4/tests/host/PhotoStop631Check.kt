import it.evoluzione.evo4.ui.foodchat.PHOTO_NO_TABLE_STOP_TEXT
import it.evoluzione.evo4.ui.foodchat.PhotoFlowAction
import it.evoluzione.evo4.ui.foodchat.PhotoPhotoKind
import it.evoluzione.evo4.ui.foodchat.classifyPhotoBlocks
import it.evoluzione.evo4.ui.foodchat.photoFlowAction
import java.io.File

fun ck631(cond: Boolean, msg: String) { if (!cond) throw AssertionError("PhotoStop631Check: $msg") }

/**
 * Lotto 631 (direttiva di Nicola del 2026-12-26 15:19, SESTA prova
 * foto fallita): la foto della confezione (codice a barre + nome
 * storpiato) NON aveva tabella, ma il flusso ha analizzato il suo
 * testo grezzo OCR come testo digitato: «alimento» col nome dal
 * codice a barre e quantita' «4 g» pescata dai numeri del codice.
 * REGOLA: foto senza tabella = STOP totale, mai ripiego sul testo
 * grezzo. Blocchi sotto = forma dello screenshot reale di Nicola
 * (testo di confezione/codice a barre, nessuna parola da tabella).
 */
fun main() {
    val fieldBlocks = listOf(
        "Wö61459025613", "Nenet /bega", "/nengja", "400 g",
    )
    val cls = classifyPhotoBlocks(fieldBlocks)
    ck631(cls.kind == PhotoPhotoKind.FREE_TEXT,
        "la foto di confezione/codice a barre si classifica FREE_TEXT: ${cls.kind}")
    ck631(photoFlowAction(cls.kind) == PhotoFlowAction.STOP_NO_TABLE,
        "FREE_TEXT -> azione di flusso STOP_NO_TABLE")
    ck631(photoFlowAction(PhotoPhotoKind.LABEL) == PhotoFlowAction.PROPOSE_LABEL, "etichetta -> proposta")
    ck631(photoFlowAction(PhotoPhotoKind.PACKAGING) == PhotoFlowAction.NAME_ONLY, "confezione -> solo nome")
    ck631(photoFlowAction(PhotoPhotoKind.LABEL_UNREADABLE) == PhotoFlowAction.HONEST_UNREADABLE,
        "tabella illeggibile -> dichiarazione onesta")
    ck631(PHOTO_NO_TABLE_STOP_TEXT.contains("NON viene trattato come un alimento"),
        "il testo di stop dichiara che il grezzo non diventa cibo")
    ck631(PHOTO_NO_TABLE_STOP_TEXT.contains("tabella nutrizionale"),
        "il testo di stop indica la via giusta (foto della tabella o testo digitato)")

    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    ck631(!vm.contains("analyze(cls.joinedText"),
        "il ViewModel non analizza MAI il testo unito della foto come testo digitato")
    ck631(vm.contains("PHOTO_NO_TABLE_STOP_TEXT"),
        "il ramo FREE_TEXT del ViewModel usa il testo di stop dichiarato")
    println("PhotoStop631Check OK")
}
