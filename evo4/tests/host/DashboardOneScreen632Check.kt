import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck632(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardOneScreen632Check: $msg") }

/**
 * Lotto 632 (direttiva di Nicola del 2026-12-26 15:19): la sua
 * richiesta vera per la Dashboard e' UN UNICO PIANO in UNA
 * schermata SENZA scorrere — compattare, scritte piu' piccole se
 * serve; lo scorrimento del lotto 630 resta solo rete di
 * sicurezza. Il budget facciata dichiarato deve stare sotto il
 * bersaglio schermata unica e la schermata non deve nascondere
 * margini extra fuori dalle costanti di budget.
 * AGGIORNAMENTO lotto 703 (E2): la rete di sicurezza e' stata
 * rimossa — sul campo creava da sola il micro-scorrimento
 * residuo; ora la pagina non scorre affatto (PAGE_SCROLLS=false).
 */
fun main() {
    val budget = DashboardLogic.facadeBudgetDp()
    ck632(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP,
        "budget facciata $budget dp sotto il bersaglio schermata unica ${DashboardLogic.ONE_SCREEN_TARGET_DP} dp")
    ck632(!DashboardLogic.PAGE_SCROLLS, "nessuno scorrimento: piano unico vero (lotto 703, rete 630 rimossa)")

    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck632(!screen.contains("MACRO_BAR_TOP_DP.dp + 4.dp"), "macro senza margine extra fuori budget")
    ck632(!screen.contains("HEALTH_ROW_TOP_DP.dp + 3.dp"), "righe salute senza margine extra fuori budget")
    ck632(!screen.contains("displaySmall"), "delta compatto (niente displaySmall): schermata unica")
    println("DashboardOneScreen632Check OK: budget facciata $budget dp")
}
