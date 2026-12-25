package it.evoluzione.evo4.data.health

import it.evoluzione.evo4.data.model.DailyValueRecord
import java.time.LocalDate

/**
 * Mappatura Health Connect -> record giornalieri del backend `evoluzione`
 * (passo 26, lato dati: nessuna dipendenza dall'API Android Health Connect).
 *
 * Il lettore Android (passo successivo, da verificare su dispositivo/build)
 * aggrega i record Health Connect di un giorno in [HcDayAggregate]; questa
 * logica pura li traduce nei codici parametro REALI del backend — codici e
 * unità riverificati in sola lettura sulla tabella `parameters` il
 * 2026-12-19 (passo 26) — con source «health_connect», la stessa source dei
 * dati storici reali (daily 2026-10-10→12-18).
 *
 * Regole oneste:
 * - campo assente (null) = nessun record prodotto, MAI uno zero inventato;
 * - valore fuori range plausibile = scartato e dichiarato in [HcMappingResult.rejected],
 *   mai tagliato in silenzio a un valore diverso;
 * - la data del sonno è la data di FINE sessione (convenzione Health Connect:
 *   la notte a cavallo appartiene al giorno in cui ci si sveglia) — il
 *   lettore passa già `recordDate` = data di fine per gli aggregati sonno;
 * - l'uscita è fatta per l'upsert idempotente su chiave naturale
 *   (code, date): riapplicare lo stesso aggregato non crea duplicati.
 */
data class HcDayAggregate(
    val recordDate: String, // ISO yyyy-MM-dd
    val steps: Long? = null,
    val distanceMeters: Double? = null,
    val floorsClimbed: Long? = null,
    val activeCaloriesKcal: Double? = null,
    /** Totale giornaliero Fitbit da TotalCaloriesBurnedRecord (lotto 602, sistema EVO 2.0): aggregato deduplicato HC del giorno, mai somma calcolata dall'app. */
    val totalCaloriesKcal: Double? = null,
    val sleepDurationMin: Long? = null,
    val sleepDeepMin: Long? = null,
    val sleepLightMin: Long? = null,
    val sleepRemMin: Long? = null,
    val sleepAwakeMin: Long? = null,
    val restingHrBpm: Long? = null,
    val averageHrBpm: Long? = null,
    val spo2Percent: Double? = null,
    val hrvMs: Double? = null,
    val weightKg: Double? = null,
    /** Pacchetto app che ha scritto la pesata scelta (metadati HC, passo 235): distingue la fonte Zepp. */
    val weightOriginPackage: String? = null,
    /** Istante REALE (ISO) della misura piu' recente letta quel giorno (passo 380): fine sonno, pesata, SpO2 o HRV; null = nessun istante reale letto, mai inventato. */
    val latestMeasuredAtIso: String? = null,
    /** Istante REALE (ISO) della pesata scelta quel giorno (passo 380); null = nessuna pesata letta. */
    val weightMeasuredAtIso: String? = null,
)

data class HcMappingResult(
    val records: List<DailyValueRecord>,
    /** «code: motivo» per ogni valore presente ma scartato: dichiarato, mai nascosto. */
    val rejected: List<String>,
)

object HealthConnectMapping {
    const val SOURCE: String = "health_connect"

    // Range plausibili (non fisiologici limite): fuori = errore di lettura, non dato.
    const val MAX_STEPS_PER_DAY: Long = 100_000L
    const val MAX_DISTANCE_METERS: Double = 300_000.0
    const val MAX_FLOORS_PER_DAY: Long = 1_000L
    const val MAX_ACTIVE_KCAL: Double = 10_000.0
    const val MAX_TOTAL_KCAL: Double = 15_000.0
    const val MAX_SLEEP_MIN: Long = 1_440L
    const val MIN_HR_BPM: Long = 25L
    const val MAX_HR_BPM: Long = 230L
    const val MIN_SPO2_PERCENT: Double = 50.0
    const val MAX_SPO2_PERCENT: Double = 100.0
    const val MAX_HRV_MS: Double = 500.0
    const val MIN_WEIGHT_KG: Double = 30.0
    const val MAX_WEIGHT_KG: Double = 300.0

    fun isIsoDate(value: String): Boolean =
        runCatching { LocalDate.parse(value) }.isSuccess

    fun mapDay(day: HcDayAggregate): HcMappingResult {
        if (!isIsoDate(day.recordDate)) {
            return HcMappingResult(emptyList(), listOf("recordDate: data non ISO '${day.recordDate}'"))
        }
        val records = mutableListOf<DailyValueRecord>()
        val rejected = mutableListOf<String>()
        fun add(code: String, value: Double?, unit: String, valid: Boolean, reason: String, source: String = SOURCE) {
            if (value == null) return
            if (!valid || value.isNaN()) rejected += "$code: $reason"
            else records += DailyValueRecord(code, day.recordDate, value, unit, source)
        }
        add("steps", day.steps?.toDouble(), "passi",
            day.steps != null && day.steps in 0..MAX_STEPS_PER_DAY, "passi fuori range 0-$MAX_STEPS_PER_DAY")
        add("distance_km", day.distanceMeters?.let { it / 1_000.0 }, "km",
            day.distanceMeters != null && day.distanceMeters in 0.0..MAX_DISTANCE_METERS, "distanza fuori range")
        add("floors_climbed", day.floorsClimbed?.toDouble(), "piani",
            day.floorsClimbed != null && day.floorsClimbed in 0..MAX_FLOORS_PER_DAY, "piani fuori range")
        add("active_calories_kcal", day.activeCaloriesKcal, "kcal",
            day.activeCaloriesKcal != null && day.activeCaloriesKcal in 0.0..MAX_ACTIVE_KCAL, "calorie attive fuori range")
        // Lotto 602: totale del giorno letto da Health Connect (sistema
        // EVO 2.0, source «health_connect»): la Home lo preferisce
        // all'archivio server, che resta riserva (TotalCaloriesSourceLogic).
        add("total_calories_kcal", day.totalCaloriesKcal, "kcal",
            day.totalCaloriesKcal != null && day.totalCaloriesKcal in 0.0..MAX_TOTAL_KCAL, "calorie totali fuori range")
        add("sleep_duration_min", day.sleepDurationMin?.toDouble(), "min",
            day.sleepDurationMin != null && day.sleepDurationMin in 0..MAX_SLEEP_MIN, "durata sonno fuori range 0-$MAX_SLEEP_MIN")
        add("sleep_deep_min", day.sleepDeepMin?.toDouble(), "min",
            day.sleepDeepMin != null && day.sleepDeepMin in 0..MAX_SLEEP_MIN, "sonno profondo fuori range")
        add("sleep_light_min", day.sleepLightMin?.toDouble(), "min",
            day.sleepLightMin != null && day.sleepLightMin in 0..MAX_SLEEP_MIN, "sonno leggero fuori range")
        add("sleep_rem_min", day.sleepRemMin?.toDouble(), "min",
            day.sleepRemMin != null && day.sleepRemMin in 0..MAX_SLEEP_MIN, "sonno REM fuori range")
        add("sleep_awake_min", day.sleepAwakeMin?.toDouble(), "min",
            day.sleepAwakeMin != null && day.sleepAwakeMin in 0..MAX_SLEEP_MIN, "veglia notturna fuori range")
        add("resting_hr_bpm", day.restingHrBpm?.toDouble(), "bpm",
            day.restingHrBpm != null && day.restingHrBpm in MIN_HR_BPM..MAX_HR_BPM, "FC a riposo fuori range $MIN_HR_BPM-$MAX_HR_BPM")
        add("average_hr_bpm", day.averageHrBpm?.toDouble(), "bpm",
            day.averageHrBpm != null && day.averageHrBpm in MIN_HR_BPM..MAX_HR_BPM, "FC media fuori range $MIN_HR_BPM-$MAX_HR_BPM")
        add("spo2_percent", day.spo2Percent, "%",
            day.spo2Percent != null && day.spo2Percent in MIN_SPO2_PERCENT..MAX_SPO2_PERCENT, "SpO2 fuori range $MIN_SPO2_PERCENT-$MAX_SPO2_PERCENT")
        add("hrv_ms", day.hrvMs, "ms",
            day.hrvMs != null && day.hrvMs in 0.0..MAX_HRV_MS, "HRV fuori range")
        // Peso: la source segue l'ORIGINE REALE nei metadati HC (passo 235):
        // pacchetto Zepp -> source «zepp» (fonte distinta e visibile, come
        // chiesto da Nicola); origine ignota/altra -> «health_connect».
        // Mai Zepp attribuita senza origine Zepp verificata.
        add("weight_kg", day.weightKg, "kg",
            day.weightKg != null && day.weightKg in MIN_WEIGHT_KG..MAX_WEIGHT_KG, "peso fuori range $MIN_WEIGHT_KG-$MAX_WEIGHT_KG kg",
            source = HealthConnectOrigin.weightSource(day.weightOriginPackage))
        return HcMappingResult(records, rejected)
    }

    /** Più giorni in ordine di data crescente; i rifiuti restano per-giorno nel risultato. */
    fun mapDays(days: List<HcDayAggregate>): HcMappingResult {
        val sorted = days.sortedBy { it.recordDate }
        val records = sorted.flatMap { mapDay(it).records }
        val rejected = sorted.flatMap { day -> mapDay(day).rejected.map { "${day.recordDate} $it" } }
        return HcMappingResult(records, rejected)
    }
}
