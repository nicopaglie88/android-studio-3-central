import it.evoluzione.evo4.ui.impostazioni.*
import it.evoluzione.evo4.ui.altro.buildAltroState

/**
 * Lotto 568 (audit A11): Gruppi Impostazioni senza codici checklist
 * ne' formule interne nei testi visibili; testata Altro con
 * singolare/plurale corretti.
 */
fun main() {
    val partial = buildSettingsGroupsState(listOf(
        "app_aggiornamenti/aggiornamenti" to SettingsEntryState.CONFIGURED,
        "app_aggiornamenti/versione" to SettingsEntryState.DEFAULT))
    check(!partial.statusText.contains("P1-") && !partial.statusText.contains("mai presunt") &&
        !partial.statusText.contains("NON dichiarat")) { "status gruppi pulito: ${partial.statusText}" }
    check(partial.groups.all { !it.statusText.contains("P1-") && !it.statusText.contains("checklist") }) {
        "status per gruppo senza codici: ${partial.groups.map { it.statusText }}"
    }
    check(partial.groups.first { it.group.id == "app_aggiornamenti" }.statusText == "App e aggiornamenti: 2 voci con stato su 3") {
        "status gruppo app_aggiornamenti: ${partial.groups.first { it.group.id == "app_aggiornamenti" }.statusText}"
    }
    check(buildAltroState(1, 1).headerText == "Dati locali: 1 giorno · 1 scheda") {
        "singolare: ${buildAltroState(1, 1).headerText}"
    }
    check(buildAltroState(2, 1).headerText == "Dati locali: 2 giorni · 1 scheda") {
        "misto: ${buildAltroState(2, 1).headerText}"
    }
    check(buildAltroState(0, 1).headerText.contains("Schede locali: 1 scheda")) {
        "solo scheda singolare: ${buildAltroState(0, 1).headerText}"
    }
    println("SettingsAltro568Check OK: gruppi Impostazioni senza codici P1 ne' formule interne, testata Altro con singolare/plurale corretti")
}
