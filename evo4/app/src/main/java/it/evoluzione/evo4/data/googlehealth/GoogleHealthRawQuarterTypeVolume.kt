package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo dominante per quarto di finestra grezzi (passo 279,
 * logica pura): finestra divisa in 4 quarti il piu' uguali
 * (resto ai primi quarti, come passo 276); per quarto il
 * tipo del piano con piu' record elaborati (parita' ->
 * ordine di piano), suoi record e totale quarto.
 * Estende il dominante per meta' (278) ai quarti.
 * Onesta': dominanza volume record elaborati per quarto
 * dichiarato, mai valori/qualita'; fuori finestra e fuori
 * piano esclusi; quarto senza record = dominante null
 * dichiarato; <4 giorni validi = null.
 */
data class GoogleHealthRawQuarterTopType(val index: Int, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawQuarterTypeVolume(val quarters: List<GoogleHealthRawQuarterTopType>)

object GoogleHealthRawQuarterTypeVolumeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawQuarterTypeVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 4) return null
        val base = entries.size / 4; val rest = entries.size % 4
        val quarters = mutableListOf<GoogleHealthRawQuarterTopType>(); var offset = 0
        for (i in 0 until 4) {
            val size = base + if (i < rest) 1 else 0
            val slice = entries.subList(offset, offset + size); offset += size
            val sliceDates = slice.map { it.date }.toSet()
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in sliceDates) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            quarters += GoogleHealthRawQuarterTopType(i + 1, slice.size, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawQuarterTypeVolume(quarters)
    }
    fun quarterTypeVolumeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per quarto finestra:")
            for (q in s.quarters) {
                if (q.topType != null) append(" Q${q.index} ${q.topType} ${q.topTypeRecords}/${q.totalRecords} record;")
                else append(" Q${q.index} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per quarto della finestra dichiarata, resto ai primi quarti, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
