package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo dominante per meta' di finestra grezzi (passo 278,
 * logica pura): la finestra (date in ordine) e' divisa in
 * prima meta' (arrotondata per difetto, come passi 270/277)
 * e seconda meta'; per ciascuna meta', il tipo del piano
 * con piu' record elaborati (parita' -> ordine di piano),
 * i suoi record e il totale record della meta'.
 *
 * Base = record del mapping del build (codici ricondotti
 * ai tipi come in copertura passo 256) + date della finestra
 * dichiarate dal chiamante. Diverso dal volume record per
 * meta' (passo 277, solo totali e medie) e dai tipi esclusivi
 * per meta' (passo 275, presenza): qui si nomina il tipo
 * dominante di ciascuna meta' per VOLUME di record.
 *
 * Onesta':
 * - dominanza del volume dei record elaborati per meta'
 *   della finestra dichiarata, mai valori, qualita' o
 *   abitudini;
 * - record fuori finestra e codici fuori piano esclusi;
 * - meta' senza record = tipo dominante null dichiarato;
 * - finestra con meno di 2 giorni validi = null: una meta'
 *   vuota non viene inventata.
 */
data class GoogleHealthRawHalfTopType(
    val days: Int,
    val totalRecords: Int,
    val topType: String?,
    val topTypeRecords: Int,
)

data class GoogleHealthRawHalfTypeVolume(
    val first: GoogleHealthRawHalfTopType,
    val second: GoogleHealthRawHalfTopType,
)

object GoogleHealthRawHalfTypeVolumeLogic {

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
    ): GoogleHealthRawHalfTypeVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val firstSize = entries.size / 2
        fun half(slice: List<GoogleHealthRawDayCoverageEntry>): GoogleHealthRawHalfTopType {
            val halfDates = slice.map { it.date }.toSet()
            val counts = mutableMapOf<String, Int>()
            var total = 0
            for (record in build.outcome.mapping.records) {
                if (record.recordDate !in halfDates) continue
                val type = CODE_TO_TYPE[record.parameterCode] ?: continue
                counts[type] = (counts[type] ?: 0) + 1
                total += 1
            }
            var topType: String? = null
            var topRecords = 0
            for (type in GoogleHealthApiPlan.DATA_TYPES) {
                val c = counts[type] ?: 0
                // Parita' di volume: vince il primo in ordine di piano.
                if (c > topRecords) {
                    topRecords = c
                    topType = type
                }
            }
            return GoogleHealthRawHalfTopType(
                days = slice.size,
                totalRecords = total,
                topType = topType,
                topTypeRecords = if (topType == null) 0 else topRecords,
            )
        }
        return GoogleHealthRawHalfTypeVolume(
            first = half(entries.subList(0, firstSize)),
            second = half(entries.subList(firstSize, entries.size)),
        )
    }

    fun halfTypeVolumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        fun halfText(label: String, half: GoogleHealthRawHalfTopType): String =
            if (half.topType != null) {
                "$label dominante ${half.topType} ${half.topTypeRecords}/${half.totalRecords} record"
            } else {
                "$label nessun record"
            }
        return buildString {
            append("tipo dominante record grezzi per meta' finestra:")
            append(" ${halfText("prima meta'", s.first)};")
            append(" ${halfText("seconda meta'", s.second)}")
            append(" (dominanza del volume dei record elaborati per meta' della finestra dichiarata, prima meta' per difetto, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
