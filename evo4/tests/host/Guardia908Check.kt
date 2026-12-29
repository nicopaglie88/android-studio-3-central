import java.io.File

// Lotto 908 (E93): guardia cablaggio — modello, schermata e contenitore
// collegano davvero il canale sessioni a «Ultime sedute» e all'analisi.
private fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError("FAIL: $msg") }

fun main() {
    val base = "app/src/main/java/it/evoluzione/evo4"
    val logic = File("$base/ui/allenamento/AllenamentoLogic.kt").readText()
    val screen = File("$base/ui/allenamento/AllenamentoScreen.kt").readText()
    val vm = File("$base/ui/sessioni/ManualSessionViewModel.kt").readText()
    val main = File("$base/MainActivity.kt").readText()
    check(logic.contains("fun recentActivityRows"), "funzione pura recentActivityRows nella logica")
    check(logic.contains("ManualSessionType.CARDIO") && logic.contains("ManualSessionType.CAMMINATA"), "filtro Cardio/Camminata dichiarato")
    check(screen.contains("state.recentActivity.forEach"), "schermata rende le righe attivita'")
    check(screen.contains("state.onOpenActivity?.invoke(row.merged)"), "tap riga attivita' -> analisi della sua MergedSession")
    check(vm.contains("fun showSummary"), "showSummary espone l'analisi esistente")
    check(main.contains("recentActivityRows(manualControl?.closed"), "MainActivity alimenta recentActivity dal registro sessioni")
    check(main.contains("onOpenActivity = { manualSessionViewModel.showSummary(it) }"), "MainActivity collega il tap al riepilogo")
    println("Guardia908 OK")
}
