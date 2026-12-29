import it.evoluzione.evo4.navigation.BottomBarItem
import it.evoluzione.evo4.navigation.EvoBottomBar
import it.evoluzione.evo4.navigation.EvoDestination
import it.evoluzione.evo4.navigation.EvoStartDestination
import java.io.File

// Lotto 910 (E94, scheda n. 16): l'app si apre sempre sulla Dashboard.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    check(EvoStartDestination == EvoDestination.DASHBOARD) { "avvio su ${EvoStartDestination}, atteso DASHBOARD" }
    // La barra non cambia: 5 destinazioni nell'ordine vigente + Insert.
    val dests = EvoBottomBar.filterIsInstance<BottomBarItem.Dest>().map { it.destination }
    check(dests == listOf(EvoDestination.OGGI, EvoDestination.ALLENAMENTO, EvoDestination.DASHBOARD,
        EvoDestination.DIARIO, EvoDestination.ALTRO)) { "ordine barra cambiato: $dests" }
    check(EvoBottomBar.last() is BottomBarItem.Insert) { "Insert non e' piu' in fondo alla barra" }
    // Cablaggio: MainActivity nasce con la Dashboard attiva.
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("var showDashboard by remember { mutableStateOf(true) }")) {
        "MainActivity non nasce piu' sulla Dashboard" }
    println("AvvioDashboard910 OK: avvio=Dashboard, barra invariata, flag iniziale attivo")
}
