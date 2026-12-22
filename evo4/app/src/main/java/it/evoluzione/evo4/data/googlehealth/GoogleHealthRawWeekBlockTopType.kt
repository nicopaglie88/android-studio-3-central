package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo dominante per blocco di 7 giorni grezzi (passo 280,
 * logica pura): finestra divisa in blocchi consecutivi di
 * 7 giorni dall'inizio (ultimo blocco parziale dichiarato);
 * per blocco il tipo del piano con piu' record elaborati
 * (parita' -> ordine di piano), suoi record e totale blocco.
 * Diverso dai quarti (279, frazioni della finestra) e dal
 * giorno settimana (279, aggregato per weekday): qui blocchi
 * cronologici di calendario da 7 giorni.
 * Onesta': dominanza volume record elaborati per blocco
 * dichiarato, mai valori/qualita'; fuori finestra e fuori
 * piano esclusi; blocco senza record = dominante null
 * dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawWeekBlockTopType(val index: Int, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawWeekBlockTopTypes(val blocks: List<GoogleHealthRawWeekBlockTopType>)

object GoogleHealthRawWeekBlockTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawWeekBlockTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val blocks = mutableListOf<GoogleHealthRawWeekBlockTopType>()
        var offset = 0; var index = 1
        while (offset < entries.size) {
            val size = minOf(7, entries.size - offset)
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
            blocks += GoogleHealthRawWeekBlockTopType(index, slice.size, total, topType, if (topType == null) 0 else topRecords)
            index += 1
        }
        return GoogleHealthRawWeekBlockTopTypes(blocks)
    }
    fun weekBlockTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per blocco 7 giorni:")
            for (b in s.blocks) {
                if (b.topType != null) append(" B${b.index} ${b.topType} ${b.topTypeRecords}/${b.totalRecords} record;")
                else append(" B${b.index} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per blocco cronologico di 7 giorni dall'inizio finestra, ultimo blocco anche parziale, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
