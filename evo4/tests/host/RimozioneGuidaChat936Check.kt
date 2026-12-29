import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 936 (sezione B, scheda n. 24): rimozione Guida diario da chat.
 * Il catalogo Altro non deve piu' contenere la voce «Guida diario da chat»
 * ne' la rotta «guidachat»; le altre voci restano.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Guida diario da chat" }) {
        "voce Guida diario da chat ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "guidachat" }) {
        "rotta guidachat ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 32) { "catalogo Altro atteso a 32 voci dopo le rimozioni fino al lotto 938: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneGuidaChat936Check OK")
}
