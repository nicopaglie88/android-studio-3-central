package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate
import java.time.temporal.WeekFields

/**
 * Tipo dominante per settimana di calendario grezzi (passo 282,
 * logica pura): giorni della finestra raggruppati per
 * settimana di calendario ISO (lunedi'-domenica, anno
 * settimanale ISO); per settimana il tipo del piano con piu'
 * record elaborati (parita' -> ordine di piano), suoi record
 * e totale settimana. Diverso dai blocchi 7 giorni (280,
 * relativi all'inizio finestra): qui settimane di calendario
 * vere, la prima/ultima possono essere parziali.
 * Onesta': dominanza volume record elaborati per settimana
 * dichiarato, mai valori/abitudini; fuori finestra e fuori
 * piano esclusi; settimana senza record = dominante null
 * dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarWeekTopType(val week: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarWeekTopTypes(val rows: List<GoogleHealthRawCalendarWeekTopType>)

object GoogleHealthRawCalendarWeekTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    private fun weekLabel(p: LocalDate): String {
        val wf = WeekFields.ISO
        val y = p.get(wf.weekBasedYear())
        val w = p.get(wf.weekOfWeekBasedYear())
        return "%d-W%02d".format(y, w)
    }
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarWeekTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByWeek = linkedMapOf<String, MutableSet<String>>()
        val daysByWeek = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val k = weekLabel(p)
            datesByWeek.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysByWeek[k] = (daysByWeek[k] ?: 0) + 1
        }
        if (datesByWeek.isEmpty()) return null
        val rows = datesByWeek.keys.sorted().map { k ->
            val ds = datesByWeek.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawCalendarWeekTopType(k, daysByWeek[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarWeekTopTypes(rows)
    }
    fun calendarWeekTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per settimana di calendario:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.week} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.week} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per settimana di calendario ISO lunedi'-domenica presente in finestra, prima/ultima possono essere parziali, parita' -> ordine di piano, non valori ne' abitudini)")
        }
    }
}
