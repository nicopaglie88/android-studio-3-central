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
    // Lotto 869 (K5/K7): budget ricalcolato sulla struttura nuova —
    // sparkline fuori (−11) ma tessera Minuti a tre righe separate
    // (+52): 466 dp dichiarati, sempre sotto il bersaglio 600.
    ck742(budget == 466, "budget facciata dopo K5/K7 = 466 dp (giro 2: 425): $budget")
    ck742(budget <= DashboardLogic.ONE_SCREEN_TARGET_DP, "sotto il bersaglio piano unico")
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    // Lotto 869 (K6): struttura unica StatTile — il valore a 22sp e'
    // definito UNA volta e vale per Peso/Passi/Distanza.
    ck742(screen.split("fontSize = 22.sp").size - 1 == 1, "valori tessere uniformi a 22sp (struttura unica K6)")
    // Aggiornato lotto 790 (check obsoleto dichiarato): dal lotto 768
    // le icone Minuti usano la costante MINUTES_ICON_DP (18), non piu'
    // il letterale 20.dp — l'asserzione sul letterale era rossa a HEAD.
    // Lotto 869 (K7): le tre righe Minuti passano dalla sola
    // MinutesRow — la costante icona e' usata una volta, per tutte.
    ck742(screen.split("DashboardLogic.MINUTES_ICON_DP").size - 1 == 1, "icone Minuti dalla costante MINUTES_ICON_DP (riga unica K7)")
    ck742(screen.contains("DashboardLogic.intakeObjectiveText"), "riga Assunte/Obiettivo conservata")
    ck742(screen.contains("DashboardLogic.sleepHealthLines"), "righe Sonno-Salute conservate")
    ck742(DashboardLogic.BALANCE_CELL_LABELS == listOf("Consumate", "Presunte"), "celle Bilancio invariate")
    println("DashboardGiro2E40Check OK: budget $budget dp")
}
