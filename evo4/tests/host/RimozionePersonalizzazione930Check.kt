import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 930 (sezione B, scheda n. 24): rimozione Personalizzazione.
 * Il catalogo Altro non deve piu' contenere la voce «Personalizzazione»
 * ne' la rotta «personalizzazione»; le altre voci restano in ordine.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Personalizzazione" }) {
        "voce Personalizzazione ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "personalizzazione" }) {
        "rotta personalizzazione ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 23) { "catalogo Altro atteso a 29 voci dopo le rimozioni fino al lotto 940: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozionePersonalizzazione930Check OK")
}
