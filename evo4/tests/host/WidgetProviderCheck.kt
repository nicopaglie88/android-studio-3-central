import it.evoluzione.evo4.ui.widget.DeclaredWidgetData
import it.evoluzione.evo4.ui.widget.EvoWidgetUpdateSpec
import it.evoluzione.evo4.ui.widget.WidgetShortcutRoutes
import it.evoluzione.evo4.ui.widget.buildWidgetShortcutsState
import it.evoluzione.evo4.ui.widget.widgetRenderLines

fun main() {
    check(EvoWidgetUpdateSpec.providerClassName == "it.evoluzione.evo4.widget.EvoWidgetProvider" &&
        EvoWidgetUpdateSpec.prefsName == "evo4_widget" && EvoWidgetUpdateSpec.dataKey == "data" &&
        EvoWidgetUpdateSpec.routesKey == "routes" && EvoWidgetUpdateSpec.updatePeriodMillis == 1_800_000) {
        "spec provider: classe reale, stessa fonte prefs della schermata, periodo 30 minuti" }

    val full = DeclaredWidgetData(
        deltaKcal = -350.0, totalSteps = 12000, cardioSteps = 4000, dailySteps = 8000,
        stepsSource = "Health Connect", stepsTimeLabel = "alle 12:30",
        nextActionTitle = "Inizia Allenamento A", nextActionRoute = "allenamento")
    val r = widgetRenderLines(full, WidgetShortcutRoutes)
    check(r.providerConnected && r.contentComplete && r.clickRoute == "allenamento") {
        "render completo: provider collegato, contenuti completi, tocco sulla rotta dell'azione: ${r.statusText}" }
    check(r.deltaLine.contains("−350 kcal") && r.stepsLine.contains("Health Connect") &&
        r.actionLine.contains("Inizia Allenamento A")) { "render completo: righe dai contenuti dichiarati" }

    val empty = widgetRenderLines(DeclaredWidgetData(), emptySet())
    check(empty.providerConnected && !empty.contentComplete && empty.clickRoute == "oggi" &&
        empty.deltaLine.contains("NON dichiarato") && empty.stepsLine.contains("NON dichiarati")) {
        "render vuoto onesto: provider collegato ma nessun valore inventato, tocco su oggi: ${empty.statusText}" }

    val badRoute = widgetRenderLines(full.copy(nextActionRoute = "boh"), WidgetShortcutRoutes)
    check(badRoute.clickRoute == "oggi" && !badRoute.contentComplete) {
        "rotta azione sconosciuta: mai mappata, tocco ripiega su oggi dichiarato" }
    // Allineamento passo 345: logica contenuti e provider dichiarano lo stesso stato.
    val s = buildWidgetShortcutsState(full, WidgetShortcutRoutes)
    check(s.widgetProviderConnected && s.widgetProviderConnected == r.providerConnected &&
        s.statusText.contains("provider widget Android reale collegato dal passo 343") &&
        !r.statusText.contains("NON collegato")) {
        "allineamento 345: stato provider coerente tra logica contenuti, schermata e provider reale" }
    println("WidgetProviderCheck OK: provider widget Android reale collegato con spec verificata (classe, fonte prefs condivisa, periodo 30 min), righe RemoteViews dai soli contenuti dichiarati, valori mancanti NON dichiarati anche sul widget, tocco sulla rotta reale dell'azione o su oggi")
}
