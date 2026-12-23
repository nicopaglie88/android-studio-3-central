package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Riepilogo ancorato alla FINESTRA REALE dei dati grezzi (passo 340,
 * correzione Nicola 2026-12-23): i dati di Nicola partono da ottobre
 * 2026, quindi i riepiloghi mostrati in Evoluzione dichiarano la
 * finestra effettiva presente nei dati (prima/ultima data valida e
 * giorni presenti) e rimandano alle sole granularita' reali:
 * per anno (funzione generica con blocco di 1 anno), per mese di
 * calendario e per settimana di calendario. Nessun blocco astratto
 * pluriennale/secolare. Nessuna data valida = null.
 * Onesta': la finestra e' quella delle date in finestra con record
 * di copertura (entries), non l'intero storico del backend.
 */
data class GoogleHealthRawRealWindowSummary(val firstDate: String, val lastDate: String, val days: Int)

object GoogleHealthRawRealWindowSummaryLogic {
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawRealWindowSummary? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val valid = entries.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.sorted()
        if (valid.isEmpty()) return null
        return GoogleHealthRawRealWindowSummary(valid.first().toString(), valid.last().toString(), entries.size)
    }
    fun realWindowSummaryText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val w = analyze(build, dates) ?: return null
        return buildString {
            append("finestra reale dati grezzi: ${w.firstDate}..${w.lastDate}, ${w.days} giorni in finestra;")
            append(" riepiloghi solo su questa finestra:")
            val byYear = GoogleHealthRawCalendarBlockTopTypeLogic.calendarBlockTopTypeText(build, dates, 1)
            if (byYear != null) append(" $byYear")
            val byMonth = GoogleHealthRawMonthTopTypeLogic.monthTopTypeText(build, dates)
            if (byMonth != null) append(" $byMonth")
            val byWeek = GoogleHealthRawCalendarWeekTopTypeLogic.calendarWeekTopTypeText(build, dates)
            if (byWeek != null) append(" $byWeek")
            append(" (nessun blocco pluriennale astratto: serie per-N chiusa il 2026-12-23)")
        }
    }
}
