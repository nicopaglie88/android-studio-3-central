import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 931 (sezione B, scheda n. 24): rimozione Stato sync unico.
 * Il catalogo Altro non deve piu' contenere la voce «Stato sync unico»
 * ne' la rotta «statosync»; le altre voci restano in ordine.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Stato sync unico" }) {
        "voce Stato sync unico ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "statosync" }) {
        "rotta statosync ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 31) { "catalogo Altro atteso a 31 voci dopo le rimozioni fino al lotto 939: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneStatoSync931Check OK")
}
