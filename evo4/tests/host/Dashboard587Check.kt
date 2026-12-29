import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

/** Lotto 587: ogni blocco della Dashboard porta al suo dettaglio — mappa rotte pura (Peso->Misura, Passi/Distanza->Oggi, Bilancio->Diario, allenamento/minuti->Allenamento, Salute-Sonno->andamento) e celle Peso/Passi/Distanza toccabili nella schermata. */
fun main() {
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.WEIGHT) == "misura") { "peso -> misura (dettaglio misura, lotto 894 scheda n. 6)" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.STEPS) == "oggi") { "passi -> oggi" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.DISTANCE) == "oggi") { "distanza -> oggi" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE) == "diario") { "bilancio -> diario" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_WORKOUT) == "allenamento") { "attivo -> allenamento" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.ACTIVE_MINUTES) == "allenamento") { "minuti -> allenamento" }
    check(DashboardLogic.tapRouteFor(DashboardLogic.Block.HEALTH_SLEEP) == "andamento") { "salute-sonno -> andamento" }
    check(DashboardLogic.Block.entries.size == 7) { "7 blocchi mappati" }
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    check(screen.contains("tapRouteFor(DashboardLogic.Block.WEIGHT)")) { "cella Peso toccabile in schermata" }
    check(screen.contains("tapRouteFor(DashboardLogic.Block.STEPS)")) { "cella Passi toccabile in schermata" }
    check(screen.contains("tapRouteFor(DashboardLogic.Block.DISTANCE)")) { "cella Distanza toccabile in schermata" }
    println("Dashboard587Check OK")
}
