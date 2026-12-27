import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck742(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardGiro2E40Check: $msg") }

/**
 * Lotto 742 (E40 giro 2, feedback campo di Nicola sulla 971,
 * 2026-12-27 17:05: «Dashboard ancora troppo grande»): terza
 * compressione a sole misure — costanti ridotte, valori
 * statistica 22sp, icone Minuti 20dp; budget facciata
 * dichiarato 460 -> 425 dp. Contenuti, ordine, rotte e testi
 * invariati (nessuna rimozione).
 */
fun main() {
    ck742(DashboardLogic.BILANCIO_V_PADDING_DP == 5, "padding Bilancio 5: ${DashboardLogic.BILANCIO_V_PADDING_DP}")
    ck742(DashboardLogic.TILE_PADDING_DP == 6, "padding tessere 6: ${DashboardLogic.TILE_PADDING_DP}")
    ck742(DashboardLogic.SECTION_GAP_DP == 4, "gap sezioni 4: ${DashboardLogic.SECTION_GAP_DP}")
    ck742(DashboardLogic.PAGE_V_PADDING_DP == 3, "padding pagina 3: ${DashboardLogic.PAGE_V_PADDING_DP}")
    ck742(DashboardLogic.SPARK_HEIGHT_DP == 8, "sparkline 8: ${DashboardLogic.SPARK_HEIGHT_DP}")
    ck742(DashboardLogic.HEALTH_ROW_TOP_DP == 2, "margine righe salute 2: ${DashboardLogic.HEALTH_ROW_TOP_DP}")
    ck742(DashboardLogic.BILANCIO_SPACER_DP == 2, "spacer Bilancio 2: ${DashboardLogic.BILANCIO_SPACER_DP}")
    val budget = DashboardLogic.facadeBudgetDp()
    ck742(budget == 425, "budget facciata giro 2 = 425 dp (era 460): $budget")
    ck742(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP, "sotto il bersaglio piano unico")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck742(screen.split("fontSize = 22.sp").size - 1 == 2, "valori Peso e tessere a 22sp")
    // Aggiornato lotto 790 (check obsoleto dichiarato): dal lotto 768
    // le icone Minuti usano la costante MINUTES_ICON_DP (18), non piu'
    // il letterale 20.dp — l'asserzione sul letterale era rossa a HEAD.
    ck742(screen.split("DashboardLogic.MINUTES_ICON_DP").size - 1 == 3, "icone Minuti dalla costante MINUTES_ICON_DP")
    ck742(screen.contains("DashboardLogic.intakeObjectiveText"), "riga Assunte/Obiettivo conservata")
    ck742(screen.contains("DashboardLogic.sleepHealthLines"), "righe Sonno-Salute conservate")
    ck742(DashboardLogic.BALANCE_CELL_LABELS == listOf("Consumate", "Presunte"), "celle Bilancio invariate")
    println("DashboardGiro2E40Check OK: budget $budget dp")
}
