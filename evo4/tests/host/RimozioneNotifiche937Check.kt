import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.impostazioni.*

/**
 * Lotto 937 (sezione B, scheda n. 24): rimozione Notifiche.
 * Il catalogo Altro non deve piu' contenere la voce «Notifiche» ne' la
 * rotta «notifiche»; la struttura Impostazioni non deve piu' contenere
 * il gruppo «notifiche» ne' averlo tra i gruppi quotidiani.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Notifiche" }) {
        "voce Notifiche ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "notifiche" }) {
        "rotta notifiche ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 29) { "catalogo Altro atteso a 29 voci dopo le rimozioni fino al lotto 940: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    check(SettingsGroupsSpec.none { it.id == "notifiche" }) {
        "gruppo notifiche ancora nella struttura Impostazioni: ${SettingsGroupsSpec.map { it.id }}"
    }
    check(SettingsGroupsSpec.size == 7) { "gruppi Impostazioni attesi a 7 dopo la rimozione: ${SettingsGroupsSpec.size}" }
    check(SettingsGroupsSpec.sumOf { it.entries.size } == 22) {
        "voci struttura Impostazioni attese a 22 dopo le rimozioni fino al lotto 938: ${SettingsGroupsSpec.sumOf { it.entries.size }}"
    }
    check("notifiche" !in DailySettingsGroupIds) {
        "notifiche ancora tra i gruppi quotidiani: $DailySettingsGroupIds"
    }
    println("RimozioneNotifiche937Check OK")
}
