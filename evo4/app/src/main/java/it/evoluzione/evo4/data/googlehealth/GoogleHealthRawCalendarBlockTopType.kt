package it.evoluzione.evo4.data.googlehealth

import java.time.LocalDate

/**
 * Tipo dominante per blocco di calendario grezzi, FUNZIONE GENERICA
 * parametrizzata sull'ampiezza del blocco in anni (passo 340,
 * correzione Nicola 2026-12-23): sostituisce l'intera famiglia di
 * classi per-N (5..109 anni, secolo, millennio), chiusa e non piu'
 * da proseguire. Blocchi allineati: start = anno - (anno % blockYears),
 * periodo "start-(start+blockYears-1)". Stesse regole della famiglia:
 * per blocco il tipo del piano con piu' record elaborati
 * (parita' -> ordine di piano), suoi record e totale blocco;
 * fuori finestra e fuori piano esclusi; blocco senza record =
 * dominante null dichiarato; nessuna data valida = null.
 * blockYears < 1 = null (parametro non valido dichiarato, mai crash).
 * Onesta': dominanza del volume dei record elaborati, mai
 * valori/qualita'. L'uso in Evoluzione e' ancorato alla finestra
 * reale dei dati (vedi GoogleHealthRawRealWindowSummaryLogic):
 * la funzione resta generica, ma nessun riepilogo astratto su
 * secoli/millenni viene piu' mostrato.
 */
data class GoogleHealthRawCalendarBlockTopType(val period: String, val days: Int, val totalRecords: Int, val topType: String?, val topTypeRecords: Int)
data class GoogleHealthRawCalendarBlockTopTypes(val blockYears: Int, val rows: List<GoogleHealthRawCalendarBlockTopType>)

object GoogleHealthRawCalendarBlockTopTypeLogic {
    private val CODE_TO_TYPE: Map<String, String> = mapOf(
        "steps" to "steps", "distance_km" to "distance", "floors_climbed" to "floors",
        "resting_hr_bpm" to "daily-resting-heart-rate", "sleep_duration_min" to "sleep",
        "weight_kg" to "weight", "spo2_percent" to "daily-oxygen-saturation", "hrv_ms" to "daily-heart-rate-variability",
    )
    fun analyze(build: GoogleHealthRawImportBuild, dates: List<String>, blockYears: Int): GoogleHealthRawCalendarBlockTopTypes? {
        if (blockYears < 1) return null
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val datesByBlock = linkedMapOf<String, MutableSet<String>>()
        val daysByBlock = linkedMapOf<String, Int>()
        for (e in entries) {
            val p = runCatching { LocalDate.parse(e.date) }.getOrNull() ?: continue
            val start = p.year - (p.year % blockYears); val k = "$start-${start + blockYears - 1}"
            datesByBlock.getOrPut(k) { mutableSetOf() }.add(e.date)
            daysByBlock[k] = (daysByBlock[k] ?: 0) + 1
        }
        if (datesByBlock.isEmpty()) return null
        val rows = datesByBlock.keys.sorted().map { k ->
            val ds = datesByBlock.getValue(k)
            val counts = mutableMapOf<String, Int>(); var total = 0
            for (r in build.outcome.mapping.records) {
                if (r.recordDate !in ds) continue
                val t = CODE_TO_TYPE[r.parameterCode] ?: continue
                counts[t] = (counts[t] ?: 0) + 1; total += 1
            }
            var topType: String? = null; var topRecords = 0
            for (t in GoogleHealthApiPlan.DATA_TYPES) { val c = counts[t] ?: 0; if (c > topRecords) { topRecords = c; topType = t } }
            GoogleHealthRawCalendarBlockTopType(k, daysByBlock[k] ?: 0, total, topType, if (topType == null) 0 else topRecords)
        }
        return GoogleHealthRawCalendarBlockTopTypes(blockYears, rows)
    }
    fun calendarBlockTopTypeText(build: GoogleHealthRawImportBuild, dates: List<String>, blockYears: Int): String? {
        val s = analyze(build, dates, blockYears) ?: return null
        return buildString {
            append("tipo dominante record grezzi per blocco di calendario di $blockYears anni:")
            for (row in s.rows) {
                if (row.topType != null) append(" ${row.period} ${row.topType} ${row.topTypeRecords}/${row.totalRecords} record;")
                else append(" ${row.period} nessun record;")
            }
            append(" (dominanza del volume dei record elaborati per blocco di $blockYears anni presente in finestra, primo/ultimo possono essere parziali, parita' -> ordine di piano, non valori ne' qualita')")
        }
    }
}
