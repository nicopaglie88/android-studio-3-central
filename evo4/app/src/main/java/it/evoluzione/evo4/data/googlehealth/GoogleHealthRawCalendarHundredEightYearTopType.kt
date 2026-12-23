package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per periodo di 108 anni di calendario grezzi (passo
 * 339, logica pura): giorni della finestra raggruppati per
 * periodo di 108 anni di calendario (blocchi allineati); per blocco il tipo del piano con
 * piu' record elaborati (parita' -> ordine di piano), suoi
 * record e totale blocco. Diverso da anno/semestre di calendario (282/283): qui blocchi pluriennali allineati, primo/ultimo possono essere parziali. Onesta': dominanza volume record
 * elaborati per periodo di 108 anni di calendario dichiarato, mai valori/qualita'; fuori
 * finestra e fuori piano esclusi; blocco senza record =
 * dominante null dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarHundredEightYearTopType(val period: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarHundredEightYearTopTypes(val rows: List<GoogleHealthRawCalendarHundredEightYearTopType>)

object GoogleHealthRawCalendarHundredEightYearTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarHundredEightYearTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByYear = linkedMapOf<String, MutableSet<String>>()
        val daysByYear = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val start = (p.year / 108) * 108; val k = "$start-${start + 107}"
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
            GoogleHealthRawCalendarHundredEightYearTopType(k, daysByYear[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarHundredEightYearTopTypes(rows)
    }
    fun calendarHundredEightYearTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per periodo di 108 anni di calendario:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.period} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.period} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per periodo di 108 anni di calendario presente in finestra, primo/ultimo possono essere parziali, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
