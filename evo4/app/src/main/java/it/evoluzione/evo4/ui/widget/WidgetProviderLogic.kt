package it.evoluzione.evo4.ui.widget

/**
 * Logica pura del PROVIDER WIDGET ANDROID REALE (passo 343, fronte 3):
 * trasforma i contenuti dichiarati (stessa logica di
 * WidgetShortcutsLogic, riusata senza duplicarla) nelle righe che
 * l'AppWidgetProvider disegna con RemoteViews.
 * - il provider e' collegato da questo passo: EvoWidgetProvider e'
 *   registrato nel manifest con widget_evo_info (aggiornamento
 *   periodico 30 minuti dichiarato in WidgetUpdateSpec);
 * - le righe mostrano SOLO valori pronti secondo
 *   buildWidgetShortcutsState: delta/passi/azione non dichiarati o
 *   rifiutati restano «NON dichiarato» anche sul widget, mai inventati;
 * - tocco sul widget: rotta della prossima azione se pronta e reale,
 *   altrimenti la rotta «oggi» (home), mai una rotta sconosciuta;
 * - fonte dati del provider: SharedPreferences «evo4_widget» chiavi
 *   data/routes, le stesse scritte dalla schermata Widget e
 *   scorciatoie (unica fonte, nessun dato duplicato).
 */

data class WidgetUpdateSpec(
    val providerClassName: String,
    val prefsName: String,
    val dataKey: String,
    val routesKey: String,
    val updatePeriodMillis: Int,
    /** Chiave dell'istante di alimentazione dai dati veri (passo 377). */
    val fedAtKey: String = "fed_at",
)

val EvoWidgetUpdateSpec = WidgetUpdateSpec(
    providerClassName = "it.evoluzione.evo4.widget.EvoWidgetProvider",
    prefsName = "evo4_widget",
    dataKey = "data",
    routesKey = "routes",
    updatePeriodMillis = 1_800_000,
)

data class WidgetRenderLines(
    val titleLine: String,
    val deltaLine: String,
    val stepsLine: String,
    val actionLine: String,
    /** Provider widget Android reale collegato da questo passo. */
    val providerConnected: Boolean = true,
    val contentComplete: Boolean,
    val clickRoute: String,
    val statusText: String,
    /** Freschezza dei dati (passo 377): «mai alimentati» finche' l'auto-feed non persiste l'istante. */
    val freshnessLine: String = "Dati widget: mai alimentati dai dati veri (solo contenuti dichiarati a mano, se presenti)",
    /** Passo 397: riga verdetto analisi del mattino; «NON dichiarato» finche' l'auto-feed non lo alimenta. */
    val morningLine: String = "Mattino: NON dichiarato, mai inventato",
)

fun widgetRenderLines(data: DeclaredWidgetData, declaredRoutes: Set<String>): WidgetRenderLines {
    val s = buildWidgetShortcutsState(data, declaredRoutes)
    fun line(id: String): String = s.items.first { it.id == id }.statusText
    val clickRoute = if (s.nextActionReady && data.nextActionRoute in WidgetShortcutRoutes)
        data.nextActionRoute!! else "oggi"
    return WidgetRenderLines(
        titleLine = "EVO 4.0",
        deltaLine = line("delta"),
        stepsLine = line("passi"),
        actionLine = line("prossima_azione"),
        morningLine = line("mattino"),
        contentComplete = s.contentComplete,
        clickRoute = clickRoute,
        statusText = "Widget Android reale collegato (provider ${EvoWidgetUpdateSpec.providerClassName}, " +
            "aggiornamento periodico ${EvoWidgetUpdateSpec.updatePeriodMillis / 60000} minuti, fonte ${EvoWidgetUpdateSpec.prefsName}); " +
            "righe dai soli contenuti dichiarati: " + s.statusText.substringBefore("; provider widget") + "; " +
            "tocco sul widget apre la rotta «$clickRoute»",
    )
}

/** Render con freschezza (passo 377): la riga freschezza viene dall'istante persistito, mai presunta. */
fun widgetRenderLines(
    data: DeclaredWidgetData, declaredRoutes: Set<String>,
    fedAtEpochMillis: Long?, nowEpochMillis: Long,
): WidgetRenderLines {
    val base = widgetRenderLines(data, declaredRoutes)
    val freshness = widgetFreshness(fedAtEpochMillis, nowEpochMillis)
    return base.copy(
        freshnessLine = freshness.statusText,
        statusText = base.statusText + "; " + freshness.statusText,
    )
}
