import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 938 (sezione B, scheda n. 24): rimozione Cancellazione guidata.
 * Il catalogo Altro non deve piu' contenere la voce «Cancellazione
 * guidata» ne' la rotta «cancellazione»; la struttura Impostazioni non
 * deve piu' contenere la voce «cancellazione» nel gruppo dati_storici.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Cancellazione guidata" }) {
        "voce Cancellazione guidata ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "cancellazione" }) {
        "rotta cancellazione ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 24) { "catalogo Altro atteso a 29 voci dopo le rimozioni fino al lotto 940: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    val settingsIds = SettingsGroupsSpec.flatMap { g -> g.entries.map { it.id } }
    check("cancellazione" !in settingsIds) {
        "voce cancellazione ancora nella struttura Impostazioni: $settingsIds"
    }
    check(SettingsGroupsSpec.size == 7) { "gruppi Impostazioni attesi a 7 (invariati): ${SettingsGroupsSpec.size}" }
    check(settingsIds.size == 22) {
        "voci struttura Impostazioni attese a 22 dopo la rimozione: ${settingsIds.size}"
    }
    check(SettingsGroupsSpec.first { it.id == "dati_storici" }.entries.map { it.id } == listOf("storici")) {
        "gruppo dati_storici atteso con la sola voce storici: ${SettingsGroupsSpec.first { it.id == "dati_storici" }.entries.map { it.id }}"
    }
    println("RimozioneCancellazione938Check OK")
}
