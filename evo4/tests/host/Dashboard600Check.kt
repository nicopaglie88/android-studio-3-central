import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck600(cond: Boolean, msg: String) { if (!cond) throw AssertionError("Dashboard600Check: $msg") }

/** Lotto 600 (residuo D1 provato sul campo sulla build 880, 2026-12-25 20:45):
 * la compressione 596 non bastava — MINUTI e SONNO-SALUTE tagliate a meta'
 * dalla barra fluttuante. Seconda compressione dichiarata: budget stimato
 * della facciata ridotto di almeno 120 dp rispetto al budget 596 (~721 dp),
 * niente spacer di clearance in coda alla pagina non scorrevole. */
fun main() {
    ck600(DashboardLogic.RING_SIZE_DP == 68 && DashboardLogic.RING_SIZE_DP < 84, "anello ulteriormente ridotto")
    // Lotto 742 (E40 giro 2, 2026-12-27): terza compressione —
    // i valori esatti del lotto 600 (7/8/5/4) sono superati dai
    // nuovi (5/6/4/3); qui si asserisce che non si torna indietro.
    ck600(DashboardLogic.BILANCIO_V_PADDING_DP <= 7 && DashboardLogic.TILE_PADDING_DP <= 8, "padding ulteriormente ridotti")
    ck600(DashboardLogic.SECTION_GAP_DP <= 5 && DashboardLogic.PAGE_V_PADDING_DP <= 4, "spaziature ulteriormente ridotte")
    ck600(DashboardLogic.DASHBOARD_CLEARANCE_SPACER_DP == 0, "nessuno spacer di clearance in Dashboard")
    val budget = DashboardLogic.facadeBudgetDp()
    ck600(budget <= 600, "budget facciata contenuto: $budget dp")
    ck600(721 - budget >= 120, "risparmio >= 120 dp sul budget 596: ${721 - budget} dp")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck600(!screen.contains("FLOATING_BAR_CONTENT_CLEARANCE_DP"), "spacer di clearance rimosso dalla schermata")
    // Lotto 742: l'asserzione su MACRO_BAR_TOP_DP era stantia dal
    // lotto 727 (macro fuori dalla facciata Dashboard, restano nel
    // Diario) — resta la barra VS dalle costanti di budget.
    ck600(screen.contains("DashboardLogic.VS_BAR_HEIGHT_DP.dp"), "barre interne dalle costanti di budget")
    // Lotto 869 (K5): la sparkline Peso e' FUORI dalla Dashboard per
    // direttiva di Nicola (variazione scritta al suo posto) — resta
    // l'asserzione sulle righe salute dalle costanti di budget.
    ck600(!screen.contains("SparkCanvas") && screen.contains("DashboardLogic.HEALTH_ROW_TOP_DP.dp"), "K5: niente sparkline in Dashboard; righe salute dalle costanti di budget")
    println("Dashboard600Check OK: budget facciata $budget dp (596: ~721 dp)")
}
