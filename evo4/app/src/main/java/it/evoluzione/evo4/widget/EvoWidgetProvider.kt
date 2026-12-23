package it.evoluzione.evo4.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import it.evoluzione.evo4.MainActivity
import it.evoluzione.evo4.R
import it.evoluzione.evo4.ui.widget.EvoWidgetUpdateSpec
import it.evoluzione.evo4.ui.widget.parseDeclaredRoutes
import it.evoluzione.evo4.ui.widget.parseWidgetData
import it.evoluzione.evo4.ui.widget.parseWidgetFedAt
import it.evoluzione.evo4.ui.widget.widgetRenderLines

/**
 * Provider widget Android reale (passo 343): registrato nel manifest,
 * disegna con RemoteViews le righe calcolate da widgetRenderLines sui
 * contenuti dichiarati salvati dalla schermata «Widget e scorciatoie»
 * (SharedPreferences evo4_widget, chiavi data/routes). Nessun valore
 * viene inventato: cio' che non e' dichiarato resta «NON dichiarato»
 * anche sul widget. Il tocco apre MainActivity.
 */
class EvoWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val prefs = context.getSharedPreferences(EvoWidgetUpdateSpec.prefsName, Context.MODE_PRIVATE)
        val lines = widgetRenderLines(
            parseWidgetData(prefs.getString(EvoWidgetUpdateSpec.dataKey, null)),
            parseDeclaredRoutes(prefs.getString(EvoWidgetUpdateSpec.routesKey, null)),
            parseWidgetFedAt(prefs.getString(EvoWidgetUpdateSpec.fedAtKey, null)),
            System.currentTimeMillis(),
        )
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        for (id in ids) {
            val views = RemoteViews(context.packageName, R.layout.widget_evo)
            views.setTextViewText(R.id.widget_title, lines.titleLine)
            views.setTextViewText(R.id.widget_delta, lines.deltaLine)
            views.setTextViewText(R.id.widget_steps, lines.stepsLine)
            views.setTextViewText(R.id.widget_action, lines.actionLine)
            views.setTextViewText(R.id.widget_morning, lines.morningLine)
            views.setTextViewText(R.id.widget_freshness, lines.freshnessLine)
            views.setOnClickPendingIntent(R.id.widget_root, pending)
            manager.updateAppWidget(id, views)
        }
    }
}
