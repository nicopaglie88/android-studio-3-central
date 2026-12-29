import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 940 (sezione B, rimozione 9a, scheda n. 24): rimozione
 * Prove screenshot (pacchetto ui/screenshotqa, famiglia QA interna).
 * Il catalogo Altro non deve piu' contenere la voce «Prove screenshot»
 * ne' la rotta «screenshotqa». Scritto PRIMA della rimozione
 * (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Prove screenshot" }) {
        "voce Prove screenshot ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "screenshotqa" }) {
        "rotta screenshotqa ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 29) { "catalogo Altro atteso a 29 voci dopo la rimozione: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneScreenshotQa940Check OK")
}
