import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ckE2(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardOnePlaneE2Check: $msg") }

/**
 * Lotto 703 (fronte E2, misura di campo sulla 938, 2026-12-27):
 * la Dashboard aveva un micro-scorrimento di ~20 dp creato da
 * solo dallo spacer di coda da 96 dp del lotto 630, e l'ultima
 * scheda finiva sotto la barra di navigazione di sistema
 * (navigationBarsPadding assente). Piano unico vero (I-DAS-01):
 * niente scroll, niente spacer, inset inferiore presente, budget
 * facciata sotto il bersaglio.
 */
fun main() {
    ckE2(!DashboardLogic.PAGE_SCROLLS, "la Dashboard non scorre (PAGE_SCROLLS=false)")
    ckE2(DashboardLogic.SCROLL_END_SPACER_DP == 0, "spacer di coda azzerato: ${DashboardLogic.SCROLL_END_SPACER_DP}")
    val budget = DashboardLogic.facadeBudgetDp()
    ckE2(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP, "budget facciata $budget sotto bersaglio ${DashboardLogic.ONE_SCREEN_TARGET_DP}")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ckE2(!screen.contains("verticalScroll"), "schermata senza verticalScroll")
    ckE2(!screen.contains("SCROLL_END_SPACER_DP"), "schermata senza spacer di coda")
    ckE2(screen.contains("navigationBarsPadding()"), "inset barra di navigazione presente (I-APP-01)")
    ckE2(screen.contains("statusBarsPadding()"), "inset barra di stato presente (I-APP-01)")
    println("DashboardOnePlaneE2Check OK: piano unico, budget $budget dp")
}
