import it.evoluzione.evo4.ui.home.HomeRefreshBarLogic
import java.io.File

// Lotto 911 (E99): guardia cablaggio — l'orario del canale arriva
// davvero nella striscia Aggiorna di Dashboard e Home, forma invariata.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    check(HomeRefreshBarLogic.lastUpdateLabel("08:30") == "agg. 08:30") { "etichetta orario" }
    check(HomeRefreshBarLogic.lastUpdateLabel(null) == null) { "senza orario nessuna etichetta" }
    check(HomeRefreshBarLogic.lastUpdateLabel("  ") == null) { "orario vuoto nessuna etichetta" }
    check(HomeRefreshBarLogic.ROW_HEIGHT_DP == 44) { "altezza striscia cambiata: ${HomeRefreshBarLogic.ROW_HEIGHT_DP}" }

    val base = "app/src/main/java/it/evoluzione/evo4"
    val vm = File("$base/ui/evoluzione/EvoluzioneViewModel.kt").readText()
    val state = File("$base/ui/evoluzione/EvoluzioneLogic.kt").readText()
    val home = File("$base/ui/home/HomeScreen.kt").readText()
    val dash = File("$base/ui/home/DashboardScreen.kt").readText()
    val main = File("$base/MainActivity.kt").readText()
    check(state.contains("val lastSourceUpdateText: String? = null")) { "campo di stato assente" }
    check(vm.contains("lastSourceTimeText(status)?.let")) { "ViewModel non trattiene l'orario dal giro diretto" }
    check(vm.contains("copy(lastSourceUpdateText = t)")) { "ViewModel non pubblica l'orario nello stato" }
    check(home.contains("HomeRefreshBarLogic.lastUpdateLabel(lastUpdateText)")) { "striscia non rende l'etichetta" }
    check(home.contains("Arrangement.SpaceBetween")) { "disposizione sinistra/destra assente" }
    // Lotto 912: l'orario viaggia NELLO STATO Home (firme Screen intatte).
    val homeLogic = File("$base/ui/home/HomeLogic.kt").readText()
    check(homeLogic.contains("val refreshLastUpdateText: String? = null")) { "campo HomeState assente" }
    check(dash.contains("state.refreshLastUpdateText")) { "Dashboard non legge l'orario dallo stato" }
    check(home.contains("state.refreshLastUpdateText")) { "Home non legge l'orario dallo stato" }
    check(main.contains("currentDash.copy(refreshLastUpdateText = dashEvoState?.lastSourceUpdateText)")) { "MainActivity non inietta l'orario per la Dashboard" }
    check(main.contains("current.copy(refreshLastUpdateText = homeEvoState?.lastSourceUpdateText)")) { "MainActivity non inietta l'orario per la Home" }
    println("Guardia911 OK: canale -> stato -> MainActivity -> striscia (Dashboard e Home), altezza 44 invariata")
}
