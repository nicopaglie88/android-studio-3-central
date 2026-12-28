import it.evoluzione.evo4.ui.diario.FOOD_CHAT_URL
import it.evoluzione.evo4.ui.diario.foodChatCardAction
import it.evoluzione.evo4.ui.diario.foodChatCardSubtitle
import it.evoluzione.evo4.ui.diario.foodChatCardTitle

/** K8 (pacchetto K): testi e URL della riga-scheda ChatGPT nel Diario. */
fun main() {
    check(FOOD_CHAT_URL == "https://chatgpt.com/") { "ingresso generale ChatGPT (forma corretta 875; URL esatto via Worker al lotto 881): $FOOD_CHAT_URL" }
    check(foodChatCardTitle() == "Inserimento Alimenti con ChatGPT") { foodChatCardTitle() }
    check(foodChatCardSubtitle() == "Apri la chat qui dentro, senza uscire dall'app") { foodChatCardSubtitle() }
    check(foodChatCardAction() == "Apri ›") { foodChatCardAction() }
    println("DiarioChatGptK873Check OK: URL e testi scheda ChatGPT (mockup 36)")
}
