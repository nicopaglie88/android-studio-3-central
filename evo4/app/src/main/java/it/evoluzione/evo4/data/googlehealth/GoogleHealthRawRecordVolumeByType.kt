package it.evoluzione.evo4.data.googlehealth

/**
 * Volume di record elaborati per tipo nella finestra
 * (passo 270, logica pura): conteggio dei record del mapping
 * (DailyValueRecord) con data nella finestra, raggruppati
 * per tipo del piano (codici record ricondotti ai tipi come
 * in copertura passo 256); tipo con piu' record (a parita'
 * vince il primo in ordine di piano) con quota % sul totale
 * record della finestra, tipi del piano senza record.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dal volume per giorno
 * (passo 269, record per data), dalla densita' per tipo
 * (passo 268, RIGHE GREZZE in archivio per giorno presente)
 * e dalla quota righe archivio (passo 267): qui si contano
 * i RECORD ELABORATI nella finestra, per tipo.
 *
 * Onesta':
 * - volume dell'elaborazione per tipo, mai valori ne'
 *   qualita': piu' record di un tipo non significano dato
 *   «migliore»;
 * - i record con data fuori dalla finestra dichiarata e i
 *   codici non ricondotti a un tipo del piano non sono
 *   conteggiati: il totale e' solo della finestra e del
 *   piano;
 * - nessun record in finestra = tipo top null dichiarato
 *   nel testo, nessun tipo inventato;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawRecordVolumeByType(
    val totalRecords: Int,
    val countsByType: Map<String, Int>,
    val topType: String?,
    val topCount: Int,
    val topSharePercent: Double,
    val typesWithoutRecords: Int,
)

object GoogleHealthRawRecordVolumeByTypeLogic {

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
    ): GoogleHealthRawRecordVolumeByType? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val windowDates = entries.map { it.date }.toSet()
        val counts = linkedMapOf<String, Int>()
        for (type in GoogleHealthApiPlan.DATA_TYPES) counts[type] = 0
        var total = 0
        for (record in build.outcome.mapping.records) {
            if (record.recordDate !in windowDates) continue
            val type = CODE_TO_TYPE[record.parameterCode] ?: continue
            counts[type] = (counts[type] ?: 0) + 1
            total++
        }
        var top: String? = null
        var topCount = 0
        for (type in GoogleHealthApiPlan.DATA_TYPES) {
            val count = counts[type] ?: 0
            if (count > topCount) {
                topCount = count
                top = type
            }
        }
        return GoogleHealthRawRecordVolumeByType(
            totalRecords = total,
            countsByType = counts,
            topType = top,
            topCount = topCount,
            topSharePercent = if (total == 0) 0.0 else topCount.toDouble() * 100.0 / total,
            typesWithoutRecords = counts.values.count { it == 0 },
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun volumeByTypeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record elaborati grezzi per tipo:")
            if (s.topType != null) {
                append(" ${s.topType} con piu' record (${s.topCount} su ${s.totalRecords}, ${fmt(s.topSharePercent)}%)")
            } else {
                append(" nessun record in finestra")
            }
            append("; tipi del piano senza record ${s.typesWithoutRecords}")
            append(" (conteggio dei record prodotti dall'elaborazione nella finestra per tipo, non righe grezze ne' valori)")
        }
    }
}
