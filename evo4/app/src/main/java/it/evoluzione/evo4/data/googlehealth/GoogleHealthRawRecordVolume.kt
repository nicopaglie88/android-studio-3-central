package it.evoluzione.evo4.data.googlehealth

/**
 * Volume di record elaborati per giorno nella finestra
 * (passo 269, logica pura): conteggio dei record del mapping
 * (DailyValueRecord) per ciascuna data della finestra, totale
 * e media per giorno, giorno con piu' record (a parita' vince
 * il piu' recente, con data dichiarata), giorni con almeno un
 * record e giorni senza.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dalla densita' per tipo
 * (passo 268, righe grezze in archivio per giorno presente):
 * qui si contano i RECORD ELABORATI nella finestra, giorno
 * per giorno.
 *
 * Onesta':
 * - volume dell'elaborazione, mai valori ne' qualita': piu'
 *   record in un giorno non significa giornata «migliore»;
 * - i record con data fuori dalla finestra dichiarata non
 *   sono conteggiati: nessuna data inventata, il totale e'
 *   solo della finestra;
 * - un giorno senza record e' un esito dell'elaborazione
 *   (come in copertura passo 256), mai «dati persi»;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawRecordVolume(
    val totalRecords: Int,
    val days: Int,
    val daysWithRecords: Int,
    val emptyDays: Int,
    val averagePerDay: Double,
    val maxDate: String?,
    val maxCount: Int,
)

object GoogleHealthRawRecordVolumeLogic {

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawRecordVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        val countsByDate: Map<String, Int> =
            build.outcome.mapping.records
                .filter { it.recordDate in windowDates }
                .groupingBy { it.recordDate }
                .eachCount()
        var total = 0
        var withRecords = 0
        var maxCount = -1
        var maxDate: String? = null
        for (entry in entries) {
            val count = countsByDate[entry.date] ?: 0
            total += count
            if (count > 0) withRecords++
            if (count >= maxCount) {
                maxCount = count
                maxDate = entry.date
            }
        }
        return GoogleHealthRawRecordVolume(
            totalRecords = total,
            days = entries.size,
            daysWithRecords = withRecords,
            emptyDays = entries.size - withRecords,
            averagePerDay = if (entries.isEmpty()) 0.0 else total.toDouble() / entries.size,
            maxDate = maxDate,
            maxCount = if (maxCount < 0) 0 else maxCount,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun volumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record elaborati grezzi:")
            append(" ${s.totalRecords} record in ${s.days} giorni (media ${fmt(s.averagePerDay)} a giorno)")
            append("; giorno con piu' record: ${s.maxCount} il ${s.maxDate}")
            append("; giorni senza record ${s.emptyDays}")
            append(" (conteggio dei record prodotti dall'elaborazione nella finestra, non righe grezze ne' valori)")
        }
    }
}
