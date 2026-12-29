import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.impostazioni.SettingsGroupsSpec

/**
 * Lotto 935 (sezione B, scheda n. 24): rimozione Registro modifiche.
 * Il catalogo Altro non deve piu' contenere la voce «Registro modifiche»
 * ne' la rotta «registro»; la struttura Impostazioni non deve piu'
 * contenere la voce «registro» (stessa superficie); le altre voci restano.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Registro modifiche" }) {
        "voce Registro modifiche ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "registro" }) {
        "rotta registro ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 32) { "catalogo Altro atteso a 32 voci dopo le rimozioni fino al lotto 938: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    val settingsIds = SettingsGroupsSpec.flatMap { g -> g.entries.map { it.id } }
    check("registro" !in settingsIds) {
        "voce registro ancora nella struttura Impostazioni: $settingsIds"
    }
    check(settingsIds.size == 22) { "struttura Impostazioni attesa a 22 voci dopo le rimozioni fino al lotto 938: ${settingsIds.size}" }
    println("RimozioneRegistro935Check OK")
}
