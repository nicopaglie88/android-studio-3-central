package it.evoluzione.evo4.data.googlehealth

/**
 * Volume di record elaborati per meta' di finestra grezzi
 * (passo 277, logica pura): la finestra (date in ordine) e'
 * divisa in prima meta' (arrotondata per difetto, come il
 * confronto meta' passo 270) e seconda meta'; per ciascuna
 * meta': giorni, record totali e media record per giorno;
 * differenza tra le medie dichiarata con segno.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dal confronto meta'
 * finestra (passo 270, media dei TIPI presenti e giorni
 * completi/vuoti): qui si contano i RECORD elaborati per
 * meta'. Diverso anche dai quarti di record (passo 276).
 *
 * Onesta':
 * - volume dell'elaborazione per meta' della finestra
 *   dichiarata, mai valori, qualita' o giudizio;
 * - finestra con meno di 2 giorni validi = null: una meta'
 *   vuota non viene inventata;
 * - record fuori finestra esclusi; la divisione e'
 *   dichiarata nel testo, cosi' il confronto e'
 *   riproducibile.
 */
data class GoogleHealthRawHalfVolume(
    val days: Int,
    val records: Int,
    val averagePerDay: Double,
)

data class GoogleHealthRawHalfRecordVolume(
    val first: GoogleHealthRawHalfVolume,
    val second: GoogleHealthRawHalfVolume,
    val averageDelta: Double,
    val totalRecords: Int,
)

object GoogleHealthRawHalfRecordVolumeLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawHalfRecordVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 2) return null
        val windowDates = entries.map { it.date }.toSet()
        val countsByDate: Map<String, Int> =
            build.outcome.mapping.records
                .filter { it.recordDate in windowDates }
                .groupingBy { it.recordDate }
                .eachCount()
        val firstSize = entries.size / 2
        fun half(slice: List<GoogleHealthRawDayCoverageEntry>): GoogleHealthRawHalfVolume {
            val records = slice.sumOf { countsByDate[it.date] ?: 0 }
            return GoogleHealthRawHalfVolume(
                days = slice.size,
                records = records,
                averagePerDay = if (slice.isEmpty()) 0.0
                    else records.toDouble() / slice.size,
            )
        }
        val first = half(entries.subList(0, firstSize))
        val second = half(entries.subList(firstSize, entries.size))
        return GoogleHealthRawHalfRecordVolume(
            first = first,
            second = second,
            averageDelta = second.averagePerDay - first.averagePerDay,
            totalRecords = first.records + second.records,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    private fun fmtSigned(value: Double): String =
        (if (value > 0) "+" else "") + fmt(value)

    fun halfRecordVolumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record grezzi per meta' finestra (totale ${s.totalRecords}):")
            append(" prima meta' ${s.first.records} record/${s.first.days} giorni media ${fmt(s.first.averagePerDay)};")
            append(" seconda meta' ${s.second.records} record/${s.second.days} giorni media ${fmt(s.second.averagePerDay)};")
            append(" differenza medie ${fmtSigned(s.averageDelta)} record a giorno")
            append(" (volume dei record elaborati per meta' della finestra dichiarata, prima meta' per difetto, non valori ne' qualita')")
        }
    }
}
