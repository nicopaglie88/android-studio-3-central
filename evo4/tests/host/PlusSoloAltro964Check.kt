import it.evoluzione.evo4.ui.home.barPlusVisible
import java.io.File

/**
 * Lotto 964 (E108/T6-44, fuga dal ricollaudo chat 6 sulla 1167,
 * punto C3): il cerchietto «+» deve comparire SOLO nella scheda
 * Altro — assente da Dashboard, Allenamento, Diario e Oggi.
 * Test di regressione scritto PRIMA della correzione (metodo N):
 * rosso sul codice pre-correzione (funzione assente / render
 * incondizionato), verde dopo.
 */
fun main() {
    check(barPlusVisible("altro")) { "il «+» deve essere visibile nella scheda Altro" }
    for (route in listOf("oggi", "allenamento", "diario", "dashboard")) {
        check(!barPlusVisible(route)) { "il «+» deve essere ASSENTE dalla scheda $route" }
    }
    // Rotte non-scheda e valori vuoti: mai visibile per ripiego.
    for (route in listOf("", "misura", "evoluzione", "storici")) {
        check(!barPlusVisible(route)) { "il «+» non deve comparire per la rotta $route (non e' la scheda Altro)" }
    }
    // Guardia sorgente: la barra rende il cerchietto SOLO sotto la
    // condizione pura, mai incondizionatamente.
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("if (barPlusVisible(selectedRoute))")) {
        "FloatingBottomBar deve rendere il «+» solo se barPlusVisible(selectedRoute)"
    }
    println("PlusSoloAltro964Check OK: «+» visibile solo in Altro, assente da Oggi/Allenamento/Diario/Dashboard")
}
