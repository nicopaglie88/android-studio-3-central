import it.evoluzione.evo4.ui.home.HomeRefreshBarLogic
import java.io.File

// Lotto 923 (A4/T6-39): guardia — l'orario dell'ultimo aggiornamento
// impostato dal giro diretto sopravvive alla ricostruzione di stato
// di refresh(): campo VM gemello + riapplicazione nella copy finale,
// stessa forma dei campi delega del lotto 839.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    check(HomeRefreshBarLogic.lastUpdateLabel("15:06") == "agg. 15:06") { "etichetta orario" }
    check(HomeRefreshBarLogic.lastUpdateLabel(null) == null) { "senza orario nessuna etichetta" }

    val base = "app/src/main/java/it/evoluzione/evo4"
    val vm = File("$base/ui/evoluzione/EvoluzioneViewModel.kt").readText()
    check(vm.contains("private var lastSourceUpdateText: String? = null")) { "campo VM assente" }
    check(vm.contains("lastSourceUpdateText = t")) { "runDirectRefresh non alimenta il campo VM" }
    check(vm.contains("copy(lastSourceUpdateText = t)")) { "pubblicazione immediata sullo stato assente" }
    // La riapplicazione deve stare nella copy finale di refresh(),
    // dopo la chiamata currentEvoluzioneState.
    val idxBuilder = vm.indexOf("_state.value = currentEvoluzioneState(")
    val idxReapply = vm.indexOf("lastSourceUpdateText = lastSourceUpdateText,", idxBuilder)
    check(idxBuilder >= 0 && idxReapply > idxBuilder) { "riapplicazione nella copy finale di refresh() assente" }
    println("AggiornaOrario923 OK: orario tenuto in sessione e riapplicato a ogni ricostruzione di stato")
}
