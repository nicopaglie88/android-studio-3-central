import it.evoluzione.evo4.ui.home.DashboardLogic
import java.io.File

fun ck630(cond: Boolean, msg: String) { if (!cond) throw AssertionError("DashboardScroll630Check: $msg") }

/**
 * Lotto 630 (DIFETTO CONFERMATO SUL CAMPO da Nicola il 2026-12-26
 * 14:52 sulla build 897): la Dashboard NON scorreva nemmeno col
 * dito e il blocco SONNO · SALUTE era irraggiungibile (tagliato
 * sul bordo inferiore). Causa provata dal codice: la colonna
 * radice di DashboardScreen non aveva verticalScroll e il
 * contenitore in MainActivity riserva alla Dashboard clearance
 * inferiore 0 (pagina «facciata»). Fix: colonna scorrevole +
 * spazio di coda pari alla clearance della barra fluttuante,
 * insets di sistema rispettati (statusBarsPadding in testa).
 * Controllo anche sulla tab Evoluzione (lotto 625): la sua
 * colonna deve restare scorrevole col contenuto tecnico in coda
 * dentro lo scorrimento.
 */
fun main() {
    ck630(DashboardLogic.PAGE_SCROLLS, "la Dashboard dichiara lo scorrimento")
    ck630(DashboardLogic.SCROLL_END_SPACER_DP >= 96,
        "spazio di coda >= clearance barra fluttuante (96): ${DashboardLogic.SCROLL_END_SPACER_DP}")

    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    ck630(screen.contains(".verticalScroll(rememberScrollState())"),
        "colonna radice Dashboard scorrevole")
    ck630(screen.contains("statusBarsPadding()"), "inset barra di stato rispettato in testa")
    ck630(screen.contains("DashboardLogic.SCROLL_END_SPACER_DP.dp"),
        "spazio di coda allo scorrimento in schermata")
    val scrollIdx = screen.indexOf(".verticalScroll(rememberScrollState())")
    val sleepIdx = screen.indexOf("\"SONNO · SALUTE\"")
    val spacerIdx = screen.indexOf("DashboardLogic.SCROLL_END_SPACER_DP.dp")
    ck630(scrollIdx in 0 until sleepIdx && sleepIdx < spacerIdx,
        "ordine: scorrimento sulla radice, Sonno-Salute dentro, spazio in coda")

    val evo = File("app/src/main/java/it/evoluzione/evo4/ui/evoluzione/EvoluzioneScreen.kt").readText()
    ck630(evo.contains(".verticalScroll(rememberScrollState())"),
        "anche la tab Evoluzione scorre (contenuto sotto il bordo raggiungibile)")
    println("DashboardScroll630Check OK")
}
