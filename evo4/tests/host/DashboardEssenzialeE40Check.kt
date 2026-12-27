import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ckE40a(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardEssenzialeE40Check: $msg") }

/**
 * Lotto 727 (fronte E40-a, direttiva di Nicola 2026-12-27 15:43,
 * piano RICERCA-E40-ESSENZIALE): Dashboard essenziale —
 * Bilancio = hero delta + barra + riga unica Assunte/Obiettivo +
 * 2 celle (Consumate/Presunte); la cella «Assunte» duplicava la
 * riga, il sottotitolo spiegava invece di mostrare, le macro
 * stanno nel dettaglio (Diario, rotta del tap Bilancio) e non
 * in facciata. Dati e funzioni di logica NON persi: macroText e
 * macroFraction restano per il dettaglio.
 */
fun main() {
    ckE40a(DashboardLogic.BALANCE_CELL_LABELS == listOf("Consumate", "Presunte"),
        "celle Bilancio = 2 senza duplicato Assunte: ${DashboardLogic.BALANCE_CELL_LABELS}")
    ckE40a(DashboardLogic.intakeObjectiveText(136.0, 2203.0) == "Assunte 136 · Obiettivo 2.203 kcal",
        "riga unica Assunte/Obiettivo invariata")
    ckE40a(DashboardLogic.macroText(85.0, 170) == "85 / 170 g",
        "macroText resta per il dettaglio: ${DashboardLogic.macroText(85.0, 170)}")
    ckE40a(DashboardLogic.macroFraction(85.0, 170) == 0.5f, "macroFraction resta per il dettaglio")
    ckE40a(DashboardLogic.tapRouteFor(DashboardLogic.Block.BALANCE) == "diario",
        "tap Bilancio -> Diario (dove vivono assunte e macro)")
    val budget = DashboardLogic.facadeBudgetDp()
    ckE40a(budget <= 480, "budget facciata essenziale $budget dp (era 561, bersaglio piano unico 600)")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ckE40a(!screen.contains("MacroBar624"), "nessuna macro in facciata")
    ckE40a(!screen.contains("BALANCE_SUBTITLE"), "nessun sottotitolo esplicativo in facciata")
    ckE40a(!screen.contains("BALANCE_CELL_LABELS[2]"), "terza cella duplicata rimossa dalla schermata")
    ckE40a(screen.contains("DashboardLogic.intakeObjectiveText"), "riga Assunte/Obiettivo presente")
    println("DashboardEssenzialeE40Check OK: budget $budget dp")
}
