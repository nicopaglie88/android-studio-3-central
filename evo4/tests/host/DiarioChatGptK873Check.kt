import it.evoluzione.evo4.ui.diario.foodChatCardAction
import it.evoluzione.evo4.ui.diario.foodChatCardSubtitle
import it.evoluzione.evo4.ui.diario.foodChatCardTitle

/** K8 (pacchetto K): testi della riga-scheda ChatGPT nel Diario.
 * Lotto 881: l'URL esatto NON e' piu' una costante dell'app (forma
 * primaria via Worker, FoodChatUrlK881Check); qui restano i testi. */
fun main() {
    check(foodChatCardTitle() == "Inserimento Alimenti con ChatGPT") { foodChatCardTitle() }
    check(foodChatCardSubtitle() == "Apri la chat qui dentro, senza uscire dall'app") { foodChatCardSubtitle() }
    check(foodChatCardAction() == "Apri ›") { foodChatCardAction() }
    println("DiarioChatGptK873Check OK: testi scheda ChatGPT (mockup 36)")
}
