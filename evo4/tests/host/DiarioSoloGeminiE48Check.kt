// Lotto 747 (E48-a, direttiva di Nicola 2026-12-27 17:23): nel Diario
// l'analisi del testo e' SOLO Gemini. Stati onesti dedicati, mai un
// ripiego locale presentato come analisi e mai un invio muto (E27).
import it.evoluzione.evo4.ui.foodchat.geminiAnalyzingText
import it.evoluzione.evo4.ui.foodchat.geminiFailedText
import it.evoluzione.evo4.ui.foodchat.geminiUnavailableText

fun main() {
    val un = geminiUnavailableText()
    check(un.contains("Gemini non disponibile")) { "stato senza chiave: $un" }
    check(un.contains("non analizzo il testo")) { "onesta': nessun altro motore: $un" }
    check(un.contains("Come ieri")) { "percorsi deterministici dichiarati: $un" }
    val fail = geminiFailedText()
    check(fail.contains("Gemini non ha risposto")) { "stato fallimento: $fail" }
    check(fail.contains("non e' stato analizzato")) { "messaggio non perso in silenzio: $fail" }
    check(geminiAnalyzingText().contains("Gemini")) { "attesa visibile E27 invariata" }
    println("DiarioSoloGeminiE48Check OK")
}
