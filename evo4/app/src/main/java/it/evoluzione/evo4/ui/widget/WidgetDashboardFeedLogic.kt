package it.evoluzione.evo4.ui.widget

import it.evoluzione.evo4.ui.home.FreshKind
import it.evoluzione.evo4.ui.home.HomeDashboard

/**
 * ALIMENTAZIONE DEL WIDGET DALLA HOME DASHBOARD (passo 472, fronte 3).
 *
 * Divario chiuso: l'auto-feed del passo 377 leggeva la VECCHIA Home
 * (HomeState/HomeAssembler); dalla Home dashboard stile EVO 2.0
 * (passi 467-469) la schermata Oggi rende HomeDashboard, e i suoi
 * dati veri non arrivavano al widget da questa via. Ora:
 * - passi SOLO dalla sezione ATTIVITA' della dashboard di OGGI
 *   (selectedIso == todayIso): una dashboard di un altro giorno non
 *   alimenta mai il widget, che mostra i dati di oggi;
 * - passi alimentati SOLO se il LED della metrica e' verde (FRESH):
 *   un dato fermo (LED rosso, STALE) o mai arrivato (MISSING, «N/D»)
 *   NON viene presentato sul widget come attuale; e' dichiarato
 *   nel testo di stato, mai corretto ne' inventato;
 * - split cardio/quotidiani alimentato SOLO se entrambe le righe
 *   sono presenti, leggibili e sommano al totale: somma diversa o
 *   riga illeggibile = rifiuto conteggiato, mai uno split corretto;
 * - valore passi illeggibile (formato diverso dall'intero IT della
 *   dashboard) = rifiuto conteggiato, mai arrotondato;
 * - delta, prossima azione e verdetto del mattino NON si alimentano
 *   da questa via (la dashboard non li porta): restano all'auto-feed
 *   Home del passo 377 e qui sono dichiarati non alimentati.
 * Nessuna rete, nessuna API Android in questo file.
 */

data class WidgetDashboardFeedResult(
    val data: DeclaredWidgetData,
    val fedFields: List<String>,
    val rejectedCount: Int,
    val statusText: String,
)

/** Intero formattato IT dalla dashboard («21.300») -> Long; null se non e' un intero leggibile. */
fun parseDashboardIntIT(text: String): Long? {
    val t = text.trim()
    if (t.isEmpty() || t == "N/D") return null
    if (!t.all { it.isDigit() || it == '.' || it == ' ' || it == ' ' }) return null
    val digits = t.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    return digits.toLongOrNull()
}

fun widgetDataFromDashboard(dash: HomeDashboard): WidgetDashboardFeedResult {
    var rejected = 0
    val fed = ArrayList<String>()
    val notes = ArrayList<String>()

    if (dash.selectedIso != dash.todayIso) {
        return WidgetDashboardFeedResult(
            DeclaredWidgetData(), emptyList(), 0,
            "Widget NON alimentato dalla dashboard: il giorno mostrato (${dash.selectedIso}) non e' oggi (${dash.todayIso}); " +
                "il widget mostra solo i dati di oggi, mai quelli di un altro giorno")
    }

    val activity = dash.sections.firstOrNull { it.title == "ATTIVITÀ" }
    val stepsMetric = activity?.big?.firstOrNull { it.label == "Passi" }
    var stepsData: DeclaredWidgetData? = null
    when {
        activity == null || stepsMetric == null -> notes += "passi NON alimentati (sezione ATTIVITA' o metrica Passi assente in dashboard)"
        stepsMetric.fresh == FreshKind.MISSING -> notes += "passi NON alimentati (dato mai arrivato in dashboard, LED rosso)"
        stepsMetric.fresh == FreshKind.STALE -> notes += "passi NON alimentati (dato fermo in dashboard, LED rosso: mai presentato come attuale sul widget)"
        else -> {
            val total = parseDashboardIntIT(stepsMetric.valueText)
            if (total == null) { rejected++; notes += "passi NON alimentati (valore dashboard illeggibile, rifiutato mai arrotondato)" }
            else {
                var cardio: Long? = null
                var daily: Long? = null
                val cardioRow = activity.rows.firstOrNull { it.label == "Passi cardio (sedute)" }
                val dailyRow = activity.rows.firstOrNull { it.label == "Passi quotidiani" }
                if (cardioRow != null || dailyRow != null) {
                    val c = cardioRow?.let { parseDashboardIntIT(it.valueText) }
                    val d = dailyRow?.let { parseDashboardIntIT(it.valueText) }
                    if (c == null || d == null || c + d != total) rejected++
                    else { cardio = c; daily = d }
                }
                fed += "passi"
                if (cardio != null) fed += "passi_split"
                stepsData = DeclaredWidgetData(
                    totalSteps = total, cardioSteps = cardio, dailySteps = daily,
                    stepsSource = activity.sourceLabel,
                )
            }
        }
    }

    val statusText = buildString {
        append("Widget alimentato dalla Home dashboard (passo 472): campi alimentati ${fed.size} (${fed.joinToString(", ").ifEmpty { "nessuno" }})")
        for (n in notes) append("; $n")
        if (stepsData?.cardioSteps == null && stepsData != null) append("; split passi NON alimentato (righe assenti o incoerenti col totale)")
        if (rejected > 0) append("; $rejected valori dashboard rifiutati (illeggibili o split incoerente), mai corretti ne' arrotondati")
        append("; delta, prossima azione e mattino NON alimentati da questa via (la dashboard non li porta), restano all'auto-feed Home del passo 377")
    }
    return WidgetDashboardFeedResult(stepsData ?: DeclaredWidgetData(), fed, rejected, statusText)
}
