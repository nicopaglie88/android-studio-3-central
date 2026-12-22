package it.evoluzione.evo4.data.googlehealth

/**
 * Tipo dominante per giorno grezzi (passo 273, logica pura):
 * per ogni giorno della finestra con almeno un record, il
 * tipo del piano con piu' record elaborati quel giorno
 * (parita' -> ordine di piano); giorni «vinti» per tipo e
 * tipo campione (piu' giorni vinti, parita' -> ordine di
 * piano); giorni senza record esclusi e conteggiati.
 *
 * Base = record del mapping del build (codici ricondotti ai
 * tipi come in copertura passo 256). Diverso dal volume per
 * tipo sull'intera finestra (passo 270, totali): qui la
 * dominanza e' PER GIORNO e poi riassunta in giorni vinti.
 *
 * Onesta':
 * - dominanza del conteggio dei record elaborati nel giorno,
 *   mai valori ne' importanza del tipo;
 * - nessun giorno con record = campione null dichiarato;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawDailyTopType(
    val topByDate: Map<String, String>,
    val daysWonByType: Map<String, Int>,
    val championType: String?,
    val championDays: Int,
    val daysWithRecords: Int,
    val daysWithoutRecords: Int,
)

object GoogleHealthRawDailyTopTypeLogic {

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
    ): GoogleHealthRawDailyTopType? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        val countsByDate = mutableMapOf<String, MutableMap<String, Int>>()
        for (record in build.outcome.mapping.records) {
            if (record.recordDate !in windowDates) continue
            val type = CODE_TO_TYPE[record.parameterCode] ?: continue
            val perType = countsByDate.getOrPut(record.recordDate) { mutableMapOf() }
            perType[type] = (perType[type] ?: 0) + 1
        }
        val topByDate = linkedMapOf<String, String>()
        val won = linkedMapOf<String, Int>()
        for (type in GoogleHealthApiPlan.DATA_TYPES) won[type] = 0
        for (entry in entries) {
            val perType = countsByDate[entry.date] ?: continue
            var best: String? = null
            var bestCount = 0
            for (type in GoogleHealthApiPlan.DATA_TYPES) {
                val count = perType[type] ?: 0
                if (count > bestCount) {
                    bestCount = count
                    best = type
                }
            }
            if (best != null) {
                topByDate[entry.date] = best
                won[best] = (won[best] ?: 0) + 1
            }
        }
        var champion: String? = null
        var championDays = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val count = won[type] ?: 0
            if (count > championDays) {
                championDays = count
                champion = type
            }
        }
        return GoogleHealthRawDailyTopType(
            topByDate = topByDate,
            daysWonByType = won,
            championType = champion,
            championDays = championDays,
            daysWithRecords = topByDate.size,
            daysWithoutRecords = entries.size - topByDate.size,
        )
    }

    fun dailyTopText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante per giorno grezzi:")
            if (s.championType != null) {
                append(" campione ${s.championType} dominante in ${s.championDays} giorni su ${s.daysWithRecords} con record")
            } else {
                append(" nessun giorno con record in finestra")
            }
            append("; giorni senza record ${s.daysWithoutRecords}")
            append(" (dominanza del conteggio dei record elaborati nel giorno, non valori ne' importanza del tipo)")
        }
    }
}
