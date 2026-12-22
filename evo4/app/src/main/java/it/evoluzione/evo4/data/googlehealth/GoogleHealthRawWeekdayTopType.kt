package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per giorno della settimana grezzi
 * (passo 279, logica pura): per ciascun giorno della
 * settimana presente in finestra (lun->dom), il tipo del
 * piano con piu' record elaborati in quei giorni (parita'
 * -> ordine di piano), suoi record e totale del giorno
 * settimana. Diverso dal volume per giorno settimana
 * (275, solo totali/medie) e dall'incrocio tipo x giorno
 * settimana (266, presenza): qui dominanza per VOLUME.
 * Onesta': dominanza volume record elaborati, mai valori
 * o abitudini; fuori finestra/piano esclusi; giorno
 * settimana senza record = dominante null dichiarato;
 * nessuna data valida = null.
 */
data class GoogleHealthRawWeekdayTopType(val weekdayIndex: Int, val weekdayName: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawWeekdayTopTypes(val rows: List<GoogleHealthRawWeekdayTopType>)

object GoogleHealthRawWeekdayTopTypeLogic {
    private val NAMES = listOf("lunedi'", "martedi'", "mercoledi'", "giovedi'", "venerdi'", "sabato", "domenica")
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawWeekdayTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByWeekday = linkedMapOf<Int, MutableSet<String>>()
        val daysByWeekday = linkedMapOf<Int, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val idx = p.dayOfWeek.value - 1
            datesByWeekday.getOrPut(idx) { mutableSetOf() }.add(e.date)
            daysByWeekday[idx] = (daysByWeekday[idx] ?: 0) + 1
        }
        if (datesByWeekday.isEmpty()) return null
        val rows = datesByWeekday.keys.sorted().map { idx ->
            val ds = datesByWeekday.getValue(idx)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawWeekdayTopType(idx, NAMES[idx], daysByWeekday[idx] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawWeekdayTopTypes(rows)
    }
    fun weekdayTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per giorno settimana:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.weekdayName} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.weekdayName} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per giorno della settimana presente in finestra, parita' -> ordine di piano, non valori ne' abitudini)")
        }
    }
}
