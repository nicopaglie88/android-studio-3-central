package it.evoluzione.evo4.data.googlehealth

/**
 * Concentrazione dei record elaborati per tipo grezzi
 * (passo 277, logica pura): per ciascun tipo del piano,
 * record totali nella finestra e record nel suo giorno
 * piu' carico; concentrazione = quota % dei record del
 * tipo caduti in quel singolo giorno (data dichiarata, a
 * parita' di carico vince la prima data). Tipo piu'
 * concentrato (parita' -> ordine di piano); tipi del piano
 * senza record conteggiati ed esclusi dal confronto.
 *
 * Base = record del mapping del build (codici ricondotti
 * ai tipi come in copertura passo 256) + date della
 * finestra dichiarate dal chiamante. Diverso dal volume
 * per tipo (passo 270, solo totali e quota sul totale) e
 * dalla densita' righe (passo 268, righe grezze archivio):
 * qui si misura quanto i record ELABORATI di un tipo si
 * addensano in un giorno.
 *
 * Onesta':
 * - concentrazione dell'elaborazione nella finestra
 *   dichiarata, mai valori, qualita' o abitudini;
 * - record fuori finestra e codici fuori piano esclusi;
 * - nessun record in finestra = tipo top null dichiarato
 *   nel testo; nessuna data valida = null.
 */
data class GoogleHealthRawTypeConcentration(
    val type: String,
    val totalRecords: Int,
    val topDayRecords: Int,
    val topDayDate: String?,
    val concentrationPercent: Double,
)

data class GoogleHealthRawTypeRecordConcentration(
    val byType: List<GoogleHealthRawTypeConcentration>,
    val mostConcentratedType: String?,
    val mostConcentrationPercent: Double,
    val typesWithoutRecords: Int,
)

object GoogleHealthRawTypeRecordConcentrationLogic {

    /** Codice record del mapping -> tipo del piano (come passo 256). */
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps",
        "distance_km" to "distance",
        "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate",
        "sleep_duration_min" to "sleep",
        "weight_kg" to "weight",
        "spo2_percent" to "daily-oxygen-saturation",
        "hrv_ms" to "daily-heart-rate-variability",
    )

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawTypeRecordConcentration? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        // type -> date -> count, nell'ordine delle date finestra.
        val counts = linkedMapOf<String, MutableMap<String, Int>>()
        for (type in GoogleHealthApiPlan.DATA_TYPES) counts[type] = mutableMapOf()
        for (record in build.outcome.mapping.records) {
            if (record.recordDate !in windowDates) continue
            val type = CODE_TO_TYPE[record.parameterCode] ?: continue
            val byDate = counts.getValue(type)
            byDate[record.recordDate] = (byDate[record.recordDate] ?: 0) + 1
        }
        val byType = mutableListOf<GoogleHealthRawTypeConcentration>()
        var without = 0
        var topType: String? = null
        var topPercent = 0.0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val byDate = counts.getValue(type)
            val total = byDate.values.sum()
            if (total == 0) {
                without += 1
                byType += GoogleHealthRawTypeConcentration(type, 0, 0, null, 0.0)
                continue
            }
            var topDay = 0
            var topDate: String? = null
            for (entry in entries) {
                val c = byDate[entry.date] ?: 0
                if (c > topDay) {
                    topDay = c
                    topDate = entry.date
                }
            }
            val percent = topDay.toDouble() * 100.0 / total
            byType += GoogleHealthRawTypeConcentration(type, total, topDay, topDate, percent)
            // Parita' di concentrazione: vince il primo in ordine di piano.
            if (topType == null || percent > topPercent) {
                topType = type
                topPercent = percent
            }
        }
        return GoogleHealthRawTypeRecordConcentration(
            byType = byType,
            mostConcentratedType = topType,
            mostConcentrationPercent = if (topType == null) 0.0 else topPercent,
            typesWithoutRecords = without,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun concentrationText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("concentrazione record grezzi per tipo:")
            if (s.mostConcentratedType != null) {
                val top = s.byType.first { it.type == s.mostConcentratedType }
                append(" piu' concentrato ${top.type} ${fmt(s.mostConcentrationPercent)}% dei suoi ${top.totalRecords} record in un giorno (${top.topDayRecords} il ${top.topDayDate}, parita' -> ordine di piano);")
            } else {
                append(" nessun tipo con record in finestra;")
            }
            append(" tipi senza record ${s.typesWithoutRecords}")
            append(" (concentrazione dei record elaborati nella finestra dichiarata, non valori ne' qualita')")
        }
    }
}
