package it.evoluzione.evo4.data.googlehealth

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Volume di record elaborati grezzi weekend vs feriali
 * (passo 271, logica pura): conteggio dei record del mapping
 * (DailyValueRecord) con data nella finestra, separati tra
 * giorni feriali (lun-ven) e weekend (sab-dom): record per
 * gruppo, media record per giorno del gruppo, quota % del
 * weekend sul totale finestra; giorni per gruppo dichiarati.
 *
 * Base = record del mapping del build + date della finestra
 * dichiarate dal chiamante. Diverso dal confronto weekend
 * (passo 266, media TIPI presenti per gruppo), dal tipo
 * dominante per gruppo (passo 269) e dal volume per giorno
 * (passo 269) / per tipo (passo 270): qui si contano i RECORD
 * ELABORATI, separati per gruppo di giorni.
 *
 * Onesta':
 * - volume dell'elaborazione per gruppo di giorni, mai
 *   valori ne' abitudini dell'atleta;
 * - record con data fuori dalla finestra dichiarata e codici
 *   non ricondotti a un tipo del piano non sono conteggiati;
 * - un gruppo assente dalla finestra (es. finestra di soli
 *   feriali) = null: medie su zero giorni non inventate;
 * - nessuna data valida = null.
 */
data class GoogleHealthRawWeekendRecordVolume(
    val weekdayDays: Int,
    val weekendDays: Int,
    val weekdayRecords: Int,
    val weekendRecords: Int,
    val weekdayAveragePerDay: Double,
    val weekendAveragePerDay: Double,
    val weekendSharePercent: Double,
)

object GoogleHealthRawWeekendRecordVolumeLogic {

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
    ): GoogleHealthRawWeekendRecordVolume? {
        val entries = GoogleHealthRawDayCoverageLogic.entries(build, dates)
        if (entries.isEmpty()) return null
        val weekdayDates = mutableSetOf<String>()
        val weekendDates = mutableSetOf<String>()
        for (entry in entries) {
            val dow = runCatching { LocalDate.parse(entry.date).dayOfWeek }.getOrNull() ?: continue
            if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
                weekendDates += entry.date
            } else {
                weekdayDates += entry.date
            }
        }
        if (weekdayDates.isEmpty() || weekendDates.isEmpty()) return null
        var weekdayRecords = 0
        var weekendRecords = 0
        for (record in build.outcome.mapping.records) {
            if (record.parameterCode !in CODE_TO_TYPE) continue
            when (record.recordDate) {
                in weekdayDates -> weekdayRecords++
                in weekendDates -> weekendRecords++
            }
        }
        val total = weekdayRecords + weekendRecords
        return GoogleHealthRawWeekendRecordVolume(
            weekdayDays = weekdayDates.size,
            weekendDays = weekendDates.size,
            weekdayRecords = weekdayRecords,
            weekendRecords = weekendRecords,
            weekdayAveragePerDay = weekdayRecords.toDouble() / weekdayDates.size,
            weekendAveragePerDay = weekendRecords.toDouble() / weekendDates.size,
            weekendSharePercent = if (total == 0) 0.0 else weekendRecords.toDouble() * 100.0 / total,
        )
    }

    private fun fmt(value: Double): String =
        String.format(java.util.Locale.ITALY, "%.1f", value)

    fun weekendVolumeText(
        build: GoogleHealthRawImportBuild,
        dates: List<String>,
    ): String? {
        val s = analyze(build, dates) ?: return null
        return buildString {
            append("volume record elaborati grezzi weekend/feriali:")
            append(" feriali ${s.weekdayRecords} record su ${s.weekdayDays} giorni (media ${fmt(s.weekdayAveragePerDay)} a giorno)")
            append("; weekend ${s.weekendRecords} record su ${s.weekendDays} giorni (media ${fmt(s.weekendAveragePerDay)} a giorno, ${fmt(s.weekendSharePercent)}% del totale finestra)")
            append(" (conteggio dei record prodotti dall'elaborazione per gruppo di giorni, non valori ne' abitudini)")
        }
    }
}
