package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per decade del mese grezzi (passo 281,
 * logica pura): giorni della finestra aggregati per decade
 * del mese (D1 = giorni 1-10, D2 = 11-20, D3 = 21-fine mese,
 * aggregate su tutti i mesi presenti); per decade il tipo
 * del piano con piu' record elaborati (parita' -> ordine di
 * piano), suoi record e totale decade. Diverso dal mese
 * (281A, per mese singolo) e dal giorno settimana (279).
 * Onesta': dominanza volume record elaborati per decade
 * dichiarato, mai valori/abitudini; fuori finestra e fuori
 * piano esclusi; decade senza record = dominante null
 * dichiarato; decade assente = riga assente; nessuna data
 * valida = null.
 */
data class GoogleHealthRawMonthDecadeTopType(val decade: Int, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawMonthDecadeTopTypes(val rows: List<GoogleHealthRawMonthDecadeTopType>)

object GoogleHealthRawMonthDecadeTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>): GoogleHealthRawMonthDecadeTopTypes? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByDecade = linkedMapOf<Int, MutableSet<String>>()
        val daysByDecade = linkedMapOf<Int, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val d = when { p.dayOfMonth <= 10 -> 1; p.dayOfMonth <= 20 -> 2; else -> 3 }
            datesByDecade.getOrPut(d) { mutableSetOf() }.add(e.date)
            daysByDecade[d] = (daysByDecade[d] ?: 0) + 1
        }
        if (datesByDecade.isEmpty()) return null
        val rows = listOf(1, 2, 3).filter { it in datesByDecade }.map { d ->
            val ds = datesByDecade.getValue(d)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawMonthDecadeTopType(d, daysByDecade[d] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawMonthDecadeTopTypes(rows)
    }
    fun monthDecadeTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("tipo dominante record grezzi per decade del mese:")
            for (row in s.rows) {
                if (row.topType != null) append(" D${row.decade} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" D${row.decade} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per decade del mese aggregata sui mesi presenti, D1 giorni 1-10, D2 11-20, D3 21-fine mese, parita' -> ordine di piano, non valori ne' abitudini)")
        }
    }
}
