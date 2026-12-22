package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per anno di calendario grezzi (passo
 * 283, logica pura): giorni della finestra raggruppati per
 * anno di calendario (yyyy); per anno il tipo del piano con
 * piu' record elaborati (parita' -> ordine di piano), suoi
 * record e totale anno. Diverso dai semestri/trimestri di
 * calendario (282/283): qui l'intero anno civile, primo/ultimo
 * possono essere parziali. Onesta': dominanza volume record
 * elaborati per anno dichiarato, mai valori/qualita'; fuori
 * finestra e fuori piano esclusi; anno senza record =
 * dominante null dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarYearTopType(val year: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarYearTopTypes(val rows: List<GoogleHealthRawCalendarYearTopType>)

object GoogleHealthRawCalendarYearTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarYearTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByYear = linkedMapOf<String, MutableSet<String>>()
        val daysByYear = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val k = "${p.year}"
            datesByYear.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysByYear[k] = (daysByYear[k] ?: 0) + 1
        }
        if (datesByYear.isEmpty()) return null
        val rows = datesByYear.keys.sorted().map { k ->
            val ds = datesByYear.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawCalendarYearTopType(k, daysByYear[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarYearTopTypes(rows)
    }
    fun calendarYearTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per anno di calendario:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.year} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.year} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per anno di calendario presente in finestra, primo/ultimo possono essere parziali, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
