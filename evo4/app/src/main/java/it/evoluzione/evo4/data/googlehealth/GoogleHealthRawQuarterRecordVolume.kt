package it.evoluzione.evo4.data.googlehealth

/**
 * Volume di record elaborati per quarto di finestra grezzi
 * (passo 276, logica pura): la finestra (date in ordine) e'
 * divisa in 4 quarti il piu' possibile uguali (i giorni di
 * resto vanno ai primi quarti, dichiarato); per ciascun
 * quarto: giorni, record totali e media record per giorno;
 * quarto con media piu' alta (parita' -> primo quarto in
 * ordine cronologico).
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dai quarti di finestra
 * (passo 274, media dei TIPI presenti e giorni coperti):
 * qui si contano i RECORD elaborati per quarto. Diverso
 * anche dal volume per giorno settimana (passo 275).
 *
 * Onesta':
 * - volume dell'elaborazione per quarto della finestra
 *   dichiarata, mai valori, qualita' o giudizio;
 * - finestra con meno di 4 giorni validi = null: un quarto
 *   vuoto non viene inventato;
 * - record fuori finestra esclusi; la divisione e'
 *   dichiarata nel testo, cosi' il confronto e'
 *   riproducibile.
 */
data class GoogleHealthRawQuarterVolume(
    val index: Int,
    val days: Int,
    val records: Int,
    val averagePerDay: Double,
)

data class GoogleHealthRawQuarterRecordVolume(
    val quarters: List<GoogleHealthRawQuarterVolume>,
    val topQuarterIndex: Int?,
    val topAveragePerDay: Double,
    val totalRecords: Int,
)

object GoogleHealthRawQuarterRecordVolumeLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawQuarterRecordVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.size < 4) return null
        val windowDates = entries.map { it.date }.toSet()
        val countsByDate: Map<String, Int> =
            build.outcome.mapping.records
                .filter { it.recordDate in windowDates }
                .groupingBy { it.recordDate }
                .eachCount()
        val base = entries.size / 4
        val rest = entries.size % 4
        val quarters = mutableListOf<GoogleHealthRawQuarterVolume>()
        var offset = 0
        var total = 0
        for (i in 0 until 4) {
            val size = base + if (i < rest) 1 else 0
            val slice = entries.subList(offset, offset + size)
            offset += size
            val records = slice.sumOf { countsByDate[it.date] ?: 0 }
            total += records
            quarters += GoogleHealthRawQuarterVolume(
                index = i + 1,
                days = slice.size,
                records = records,
                averagePerDay = if (slice.isEmpty()) 0.0
                    else records.toDouble() / slice.size,
            )
        }
        var top: GoogleHealthRawQuarterVolume? = null
        for (q in quarters) {
            if (top == null || q.averagePerDay > top.averagePerDay) top = q
        }
        return GoogleHealthRawQuarterRecordVolume(
            quarters = quarters,
            topQuarterIndex = top?.index,
            topAveragePerDay = top?.averagePerDay ?: 0.0,
            totalRecords = total,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun quarterVolumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record grezzi per quarto finestra (totale ${s.totalRecords}):")
            for (q in s.quarters) {
                append(" Q${q.index} ${q.records} record/${q.days} giorni media ${fmt(q.averagePerDay)};")
            }
            if (s.topQuarterIndex != null) {
                append(" media piu' alta Q${s.topQuarterIndex} (${fmt(s.topAveragePerDay)} record a giorno, parita' -> primo quarto)")
            }
            append(" (volume dei record elaborati per quarto della finestra dichiarata, resto ai primi quarti, non valori ne' qualita')")
        }
    }
}
