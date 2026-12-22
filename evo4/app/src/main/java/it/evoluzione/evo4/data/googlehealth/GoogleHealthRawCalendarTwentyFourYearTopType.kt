package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Passo 297 (lotto 297): tipo dominante record grezzi per ventiquattrennio di calendario.
 * Giorni finestra raggruppati per ventiquattrennio di calendario (blocchi allineati start=(year/24)*24,
 * k="$start-${start+23}"); per blocco il tipo del piano con piu' record elaborati (parita' -> ordine di piano), suoi
 * record e totale blocco. Diverso da anno/semestre/trimestre/mese/settimana/giorno di calendario e da
 * biennio/triennio/quadriennio/quinquennio/sessennio/settennio/ottennio/novennio/decennio/undicennio/
 * dodicennio/tredicennio/quattordicennio/quindicennio/sedicennio/diciassettennio/diciottennio:
 * qui blocchi ventiquattrennali allineati, primo/ultimo possono essere parziali.
 * Onesta': dominanza volume record elaborati per ventiquattrennio di calendario dichiarato, mai valori/qualita';
 * fuori finestra e fuori piano esclusi; blocco senza record = dominante null dichiarato; nessuna data valida = null.
 */
data class GoogleHealthRawCalendarTwentyFourYearTopType(
    val period: String,
    val days: Int,
    val totalRecords: Int,
    val topType: String?,
    val topTypeRecords: Int
)

data class GoogleHealthRawCalendarTwentyFourYearTopTypes(val rows: List<GoogleHealthRawCalendarTwentyFourYearTopType>)

object GoogleHealthRawCalendarTwentyFourYearTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )

    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawCalendarTwentyFourYearTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByYear = linkedMapOf<String, MutableSet<String>>()
        val daysByYear = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val start = (p.year / 24) * 24; val k = "$start-${start + 23}"
            datesByYear.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysByYear[k] = (daysByYear[k] ?: 0) + 1
        }
        if (datesByYear.isEmpty()) return null
        val rows = datesByYear.keys.sorted().map { k ->
            val ds = datesByYear.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (e in entries) {
                if (e.date !in ds) continue
                for (r in e.records) {
                    val t = CODE_TO_TYPE[r.code] ?: continue
                    counts[t] = (counts[t] ?: 0) + 1; total++
                }
            }
            var top: String? = null; var topN = 0
            for (t in CODE_TO_TYPE.values) {
                val n = counts[t] ?: 0
                if (n > topN) { top = t; topN = n }
            }
            GoogleHealthRawCalendarTwentyFourYearTopType(k, daysByYear[k] ?: 0, total, top, topN)
        }
        return GoogleHealthRawCalendarTwentyFourYearTopTypes(rows)
    }

    fun calendarTwentyFourYearTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val r = analyze(build, dates) ?: return null
        return "tipo dominante record grezzi per ventiquattrennio di calendario: " +
            r.rows.joinToString(", ") { "${it.period} ${it.topType ?: "nessuno"} ${it.topTypeRecords}/${it.totalRecords} (${it.days}g)" } +
            " (dominanza volume record elaborati per ventiquattrennio di calendario presente in finestra, mai valori/qualita'; fuori finestra e fuori piano esclusi)"
    }
}
