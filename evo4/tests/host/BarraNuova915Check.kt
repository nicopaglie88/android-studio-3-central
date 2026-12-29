import it.evoluzione.evo4.ui.home.*
import it.evoluzione.evo4.navigation.*
import java.io.File

/** Lotto 915 (E97, scheda n. 19): barra nuova — ordine Oggi·Allenamento·Diario·Dashboard, Altro separato ex-Inserisci, «+» cerchietto verde SOPRA la barra, icone curate. */
fun main() {
    val routes = EvoBottomBar.map {
        when (it) {
            is BottomBarItem.Dest -> it.destination.route
            BottomBarItem.Other -> EvoOtherDestination.route
            BottomBarItem.Insert -> "insert"
        }
    }
    check(routes == listOf("oggi", "allenamento", "diario", "dashboard", "altro")) { "ordine barra scheda 19: $routes" }
    check(EvoBottomBar.last() == BottomBarItem.Other) { "Altro separato in fondo" }
    check(EvoBottomBar.none { it == BottomBarItem.Insert }) { "Insert non e' piu' una voce della barra" }
    check(NAV_BAR_LABELS == listOf("Oggi", "Allenamento", "Diario", "Dashboard", "Altro")) { "etichette: $NAV_BAR_LABELS" }
    NAV_BAR_LABELS.forEach { check(navLabelStaysWhole(it)) { "etichetta intera: $it" } }
    check(floatingBarIconName("diario") == "restaurant") { "icona Diario curata" }
    check(floatingBarIconName("dashboard") == "grid") { "icona Dashboard curata" }
    check(floatingBarIconName("oggi") == "home" && floatingBarIconName("allenamento") == "fitness" && floatingBarIconName("altro") == "more") { "altre icone invariate" }
    val plus = barPlusSpec()
    check(plus.diameterDp == 56 && plus.iconSizeDp == 28) { "cerchietto 56/28: $plus" }
    check(plus.bottomOffsetDp > BAR_FIXED_HEIGHT_DP) { "il «+» sta SOPRA la barra: ${plus.bottomOffsetDp}" }
    check(plus.endMarginDp in 8..24) { "«+» a destra, area Altro" }
    check(EvoStartDestination == EvoDestination.DASHBOARD) { "regressione 910: avvio Dashboard invariato" }
    check(barVisibleAfterScroll(visible = false, scrollDownDp = 50, atTop = false)) { "barra sempre visibile" }
    val bar = File("app/src/main/java/it/evoluzione/evo4/ui/home/FloatingBottomBar.kt").readText()
    check(bar.contains("barPlusSpec()") && bar.contains("onQuickAdd()")) { "cerchietto sopra la barra collegato al menu esistente" }
    check(bar.contains("BottomBarItem.Other") && bar.contains("EvoTokens.Divider")) { "Altro separato oltre la linea" }
    check(!bar.contains("\"Inserisci\"")) { "nessuna voce Inserisci integrata nella barra" }
    check(bar.contains("RestaurantMenu") && bar.contains("GridView")) { "icone curate rese" }
    check(bar.contains("navigationBarsPadding()")) { "insets di sistema sulla barra (I-APP-01)" }
    val main = File("app/src/main/java/it/evoluzione/evo4/MainActivity.kt").readText()
    check(main.contains("showQuickAddGlobal = true")) { "il «+» apre il menu di inserimento esistente" }
    println("BarraNuova915Check OK")
}
