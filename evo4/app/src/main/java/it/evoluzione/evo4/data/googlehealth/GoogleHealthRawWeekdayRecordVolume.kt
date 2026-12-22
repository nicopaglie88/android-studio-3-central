package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Volume di record elaborati per giorno della settimana
 * (passo 275, logica pura): i record del mapping nella
 * finestra sono raggruppati per giorno della settimana
 * (lunedi' -> domenica): per ciascun giorno della settimana
 * presente in finestra, numero di giorni, record totali e
 * media record per giorno; giorno della settimana con media
 * piu' alta (parita' -> primo in ordine lun->dom).
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dall'andamento
 * settimanale di copertura (passo 265, media dei TIPI
 * presenti): qui si contano i RECORD elaborati. Diverso
 * anche dal volume per giorno (passo 269, totale finestra):
 * qui l'unita' e' il giorno della settimana.
 *
 * Onesta':
 * - volume dell'elaborazione per giorno della settimana,
 *   mai valori, qualita' o abitudini dell'atleta;
 * - i giorni della settimana assenti dalla finestra non
 *   sono conteggiati ne' inventati: compaiono solo quelli
 *   con almeno un giorno in finestra;
 * - record fuori finestra esclusi; nessuna data valida =
 *   null.
 */
data class GoogleHealthRawWeekdayVolume(
    val weekdayIndex: Int,
    val weekdayName: String,
    val days: Int,
    val records: Int,
    val averagePerDay: Double,
)

data class GoogleHealthRawWeekdayRecordVolume(
    val rows: List<GoogleHealthRawWeekdayVolume>,
    val topWeekdayName: String?,
    val topAveragePerDay: Double,
    val totalRecords: Int,
)

object GoogleHealthRawWeekdayRecordVolumeLogic {

    private val NAMES = listOf(
        "lunedi'", "martedi'", "mercoledi'", "giovedi'",
        "venerdi'", "sabato", "domenica",
    )

    fun analyze(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): GoogleHealthRawWeekdayRecordVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        val countsByDate: Map<String, Int> =
            build.outcome.mapping.records
                .filter { it.recordDate in windowDates }
                .groupingBy { it.recordDate }
                .eachCount()
        val daysByWeekday = linkedMapOf<Int, Int>()
        val recordsByWeekday = linkedMapOf<Int, Int>()
        var total = 0
        for (entry in entries) {
            val parsed = runCatching { LocalDate.parse(entry.date) }.getOrNull()
                ?: continue
            val idx = parsed.dayOfWeek.value - 1
            val count = countsByDate[entry.date] ?: 0
            daysByWeekday[idx] = (daysByWeekday[idx] ?: 0) + 1
            recordsByWeekday[idx] = (recordsByWeekday[idx] ?: 0) + count
            total += count
        }
        if (daysByWeekday.isEmpty()) return null
        val rows = daysByWeekday.keys.sorted().map { idx ->
            val d = daysByWeekday.getValue(idx)
            val r = recordsByWeekday[idx] ?: 0
            GoogleHealthRawWeekdayVolume(
                weekdayIndex = idx,
                weekdayName = NAMES[idx],
                days = d,
                records = r,
                averagePerDay = if (d == 0) 0.0 else r.toDouble() / d,
            )
        }
        var top: GoogleHealthRawWeekdayVolume? = null
        for (row in rows) {
            if (top == null || row.averagePerDay > top.averagePerDay) top = row
        }
        return GoogleHealthRawWeekdayRecordVolume(
            rows = rows,
            topWeekdayName = top?.weekdayName,
            topAveragePerDay = top?.averagePerDay ?: 0.0,
            totalRecords = total,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun weekdayVolumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record grezzi per giorno settimana:")
            for (row in s.rows) {
                append(" ${row.weekdayName} ${row.records} record/${row.days} giorni media ${fmt(row.averagePerDay)};")
            }
            if (s.topWeekdayName != null) {
                append(" media piu' alta ${s.topWeekdayName} (${fmt(s.topAveragePerDay)} record a giorno, parita' -> primo lun->dom)")
            }
            append(" (volume dei record elaborati per giorno della settimana presente in finestra, non valori ne' abitudini)")
        }
    }
}
