import it.evoluzione.evo4.ui.altro.*

/**
 * Lotto 941 (sezione B, rimozione 9b, scheda n. 24): rimozione
 * Flussi maestro (pacchetto ui/flussimaestro, famiglia QA interna).
 * Il catalogo Altro non deve piu' contenere la voce «Flussi maestro»
 * ne' la rotta «flussimaestro». Scritto PRIMA della rimozione
 * (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Flussi maestro" }) {
        "voce Flussi maestro ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "flussimaestro" }) {
        "rotta flussimaestro ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 26) { "catalogo Altro atteso a 29 voci dopo la rimozione: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    println("RimozioneFlussiMaestro941Check OK")
}
