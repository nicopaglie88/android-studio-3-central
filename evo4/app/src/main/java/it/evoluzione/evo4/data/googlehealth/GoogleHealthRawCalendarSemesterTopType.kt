package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per semestre di calendario grezzi (passo
 * 283, logica pura): giorni della finestra raggruppati per
 * semestre di calendario (yyyy-H1: gen-giu, yyyy-H2: lug-dic);
 * per semestre il tipo del piano con piu' record elaborati
 * (parita' -> ordine di piano), suoi record e totale semestre.
 * Diverso dalle meta' finestra (278, meta' uguali della
 * finestra): qui semestri di calendario veri, primo/ultimo
 * possono essere parziali. Onesta': dominanza volume record
 * elaborati per semestre dichiarato, mai valori/qualita';
 * fuori finestra e fuori piano esclusi; semestre senza
 * record = dominante null dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarSemesterTopType(val semester: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarSemesterTopTypes(val rows: List<GoogleHealthRawCalendarSemesterTopType>)

object GoogleHealthRawCalendarSemesterTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarSemesterTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesBySemester = linkedMapOf<String, MutableSet<String>>()
        val daysBySemester = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val k = "${p.year}-H${(p.monthValue - 1) / 6 + 1}"
            datesBySemester.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysBySemester[k] = (daysBySemester[k] ?: 0) + 1
        }
        if (datesBySemester.isEmpty()) return null
        val rows = datesBySemester.keys.sorted().map { k ->
            val ds = datesBySemester.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawCalendarSemesterTopType(k, daysBySemester[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarSemesterTopTypes(rows)
    }
    fun calendarSemesterTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per semestre di calendario:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.semester} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.semester} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per semestre di calendario presente in finestra, primo/ultimo possono essere parziali, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
