package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per trimestre di calendario grezzi (passo
 * 282, logica pura): giorni della finestra raggruppati per
 * trimestre di calendario (yyyy-Q1..Q4: gen-mar, apr-giu,
 * lug-set, ott-dic); per trimestre il tipo del piano con
 * piu' record elaborati (parita' -> ordine di piano), suoi
 * record e totale trimestre. Diverso dai quarti finestra
 * (279, quarti uguali della finestra): qui trimestri di
 * calendario veri, primo/ultimo possono essere parziali.
 * Onesta': dominanza volume record elaborati per trimestre
 * dichiarato, mai valori/qualita'; fuori finestra e fuori
 * piano esclusi; trimestre senza record = dominante null
 * dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarQuarterTopType(val quarter: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarQuarterTopTypes(val rows: List<GoogleHealthRawCalendarQuarterTopType>)

object GoogleHealthRawCalendarQuarterTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarQuarterTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByQuarter = linkedMapOf<String, MutableSet<String>>()
        val daysByQuarter = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val k = "${p.year}-Q${(p.monthValue - 1) / 3 + 1}"
            datesByQuarter.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysByQuarter[k] = (daysByQuarter[k] ?: 0) + 1
        }
        if (datesByQuarter.isEmpty()) return null
        val rows = datesByQuarter.keys.sorted().map { k ->
            val ds = datesByQuarter.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawCalendarQuarterTopType(k, daysByQuarter[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarQuarterTopTypes(rows)
    }
    fun calendarQuarterTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per trimestre di calendario:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.quarter} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.quarter} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per trimestre di calendario presente in finestra, primo/ultimo possono essere parziali, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
