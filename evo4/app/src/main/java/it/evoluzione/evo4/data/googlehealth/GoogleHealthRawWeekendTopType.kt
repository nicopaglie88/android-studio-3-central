package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante weekend/feriali per volume grezzi
 * (passo 280, logica pura): separatamente per giorni
 * feriali e weekend presenti in finestra, il tipo del
 * piano con piu' record elaborati (parita' -> ordine di
 * piano), suoi record e totale del gruppo. Diverso
 * dall'incrocio weekend (269, presenza per giorni) e dal
 * volume weekend (271, solo totali/medie): qui dominanza
 * per VOLUME record.
 * Onesta': dominanza volume record elaborati, mai valori
 * o abitudini; fuori finestra/piano esclusi; gruppo senza
 * record = dominante null dichiarato; gruppo assente dalla
 * finestra = riga assente dichiarata nel testo; nessuna
 * data valida = null.
 */
data class GoogleHealthRawWeekendTopType(val weekend: Boolean, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawWeekendTopTypes(val rows: List<GoogleHealthRawWeekendTopType>)

object GoogleHealthRawWeekendTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawWeekendTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByGroup = linkedMapOf<Boolean, MutableSet<String>>()
        val daysByGroup = linkedMapOf<Boolean, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val we = p.dayOfWeek.value >= 6
            datesByGroup.getOrPut(we) { mutableSetOf() }.add(e.date)
            daysByGroup[we] = (daysByGroup[we] ?: 0) + 1
        }
        if (datesByGroup.isEmpty()) return null
        val rows = listOf(false, true).filter { it in datesByGroup }.map { we ->
            val ds = datesByGroup.getValue(we)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawWeekendTopType(we, daysByGroup[we] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawWeekendTopTypes(rows)
    }
    fun weekendTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi weekend/feriali:")
            for (row in s.rows) {
                val label = if (row.weekend) "weekend" else "feriali"
                if (row.topType != null) append(" $label ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" $label nessun record;")
            }
            if (s.rows.size == 1) append(" (altro gruppo assente dalla finestra);")
            append(" (dominanza del volume dei record elaborati per gruppo di giorni presente in finestra, parita' -> ordine di piano, non valori ne' abitudini)")
        }
    }
}
