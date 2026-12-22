package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo dominante per mese di calendario grezzi (passo 281,
 * logica pura): giorni della finestra raggruppati per mese
 * di calendario (yyyy-MM, in ordine cronologico); per mese
 * il tipo del piano con piu' record elaborati (parita' ->
 * ordine di piano), suoi record e totale mese. Diverso dai
 * blocchi 7 giorni (280, relativi all'inizio finestra):
 * qui mesi di calendario veri.
 * Onesta': dominanza volume record elaborati per mese
 * dichiarato, mai valori/qualita'; fuori finestra e fuori
 * piano esclusi; mese senza record = dominante null
 * dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawMonthTopType(val month: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawMonthTopTypes(val rows: List<GoogleHealthRawMonthTopType>)

object GoogleHealthRawMonthTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawMonthTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByMonth = linkedMapOf<String, MutableSet<String>>()
        val daysByMonth = linkedMapOf<String, Int>()
        for (e in entries) {
            val m = e.date.substring(0, 7)
            datesByMonth.getOrPut(m) { mutableSetOf() }.add(e.date)
            daysByMonth[m] = (daysByMonth[m] ?: 0) + 1
        }
        val rows = datesByMonth.keys.sorted().map { m ->
            val ds = datesByMonth.getValue(m)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawMonthTopType(m, daysByMonth[m] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawMonthTopTypes(rows)
    }
    fun monthTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per mese:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.month} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.month} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per mese di calendario presente in finestra, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
