import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 943 (sezione B, rimozione 9d, scheda n. 24): rimozione
 * Accettazione (pacchetto ui/accettazione, famiglia QA interna —
 * ultimo sotto-lotto della rimozione 9).
 * Il catalogo Altro non deve piu' contenere la voce «Porte di
 * accettazione» ne' la rotta «accettazione».
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Porte di accettazione" }) {
        "voce Porte di accettazione ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "accettazione" }) {
        "rotta accettazione ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 25) { "catalogo Altro atteso a 25 voci dopo la rimozione: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneAccettazione943Check OK")
}
