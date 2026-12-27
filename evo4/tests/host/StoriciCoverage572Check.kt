import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.storici.*

/**
 * Lotto 572 (audit A12): la testata Storici dichiara la COPERTURA reale
 * dello storico locale (data piu' vecchia → piu' recente presenti sul
 * telefono), cosi' il divario con l'archivio server (da ottobre 2026)
 * e' visibile e mai presunto.
 */
fun main() {
    check(storiciCoverageText(emptyList()) == null) { "nessuna data: null" }
    check(storiciCoverageText(listOf("2026-12-20")) == "del dom 20 dic 2026") { "un giorno solo: ${storiciCoverageText(listOf("2026-12-20"))}" }
    check(storiciCoverageText(listOf("2026-12-20", "2026-11-05", "2026-12-01")) ==
        "dal gio 5 nov 2026 al dom 20 dic 2026") { "intervallo ordinato: ${storiciCoverageText(listOf("2026-12-20", "2026-11-05", "2026-12-01"))}" }
    check(storiciCoverageText(listOf("non-una-data", "2026-12-20")) == "del dom 20 dic 2026") {
        "date non ISO ignorate" }

    fun snap(date: String, vararg vals: Pair<String, Double>) = DaySnapshot.from(
        vals.map { DailyValueRecord(it.first, date, it.second, null, "health_connect") }, date)
    val state = buildStorici(
        listOf(snap("2026-11-05", "weight_kg" to 90.0), snap("2026-12-20", "weight_kg" to 88.0)),
        emptyMap(), emptyList())
    check(state.headerText.contains("dal gio 5 nov 2026 al dom 20 dic 2026")) {
        "testata con copertura: ${state.headerText}" }

    val empty = buildStorici(emptyList(), emptyMap(), emptyList())
    check(empty.headerText == "Nessuno storico ancora presente su questo dispositivo") {
        "vuoto invariato: ${empty.headerText}" }

    println("StoriciCoverage572Check OK (aggiornato E52/780: date italiane): copertura in testata, giorno singolo e vuoto onesti")
}
