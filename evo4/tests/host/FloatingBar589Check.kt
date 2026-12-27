import it.evoluzione.evo4.ui.home.*
import java.io.File

/** Lotto 589 (Nicola 2026-12-25 16:11, vista reale 872): barra piu' sottile, SOLE ICONE vere (il segnaposto «•» rendeva le voci puntini minuscoli — guasto provato nel codice), centrale Dashboard piu' grande; lotto 590: Dashboard con insets superiori (titolo mai sotto la barra di stato) e spaziature compatte (striscia Salute-Sonno non coperta dalla barra). */
fun main() {
    check(floatingBarIconName("oggi") == "home") { "icona oggi" }
    check(floatingBarIconName("allenamento") == "fitness") { "icona allenamento" }
    check(floatingBarIconName("dashboard") == "dashboard") { "icona dashboard" }
    check(floatingBarIconName("diario") == "book") { "icona diario" }
    check(floatingBarIconName("altro") == "more") { "icona altro" }
    check(floatingBarIconName("insert") == "add") { "icona inserisci" }
    check(floatingBarIconName("sconosciuta") == "dot") { "rotta ignota onesta" }
    check(!File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText().contains("FLOATING_BAR_CENTER_SIZE_DP")) { "centrale rialzata superata dal mockup 27: nessuna voce rialzata" }
    check(FLOATING_BAR_ICON_SIZE_DP >= 24) { "icone leggibili: $FLOATING_BAR_ICON_SIZE_DP" }
    check(FLOATING_BAR_VERTICAL_PADDING_DP < 8) { "barra piu' sottile: $FLOATING_BAR_VERTICAL_PADDING_DP" }
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(!bar.contains("Text(\"•\"")) { "segnaposto puntino rimosso" }
    check(bar.contains("Icons.Filled.Home") && bar.contains("Icons.Filled.MenuBook") && bar.contains("Icons.Filled.MoreHoriz")) { "icone vere in barra" }
    check(!bar.contains("FLOATING_BAR_CENTER_SIZE_DP")) { "centrale non rialzata (mockup 27)" }
    val dash = File("app/src/main/java/it/evoluzione/evo4/ui/home/DashboardScreen.kt").readText()
    check(dash.contains("statusBarsPadding()")) { "titolo Dashboard sotto la barra di stato mai piu'" }
    check(dash.contains("spacedBy(DashboardLogic.SECTION_GAP_DP.dp)")) { "spaziature Dashboard compatte" }
    println("FloatingBar589Check OK")
}
