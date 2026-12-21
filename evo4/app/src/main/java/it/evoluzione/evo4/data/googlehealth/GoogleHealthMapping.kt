package it.evoluzione.evo4.data.googlehealth

import it.evoluzione.evo4.data.fitbit.FitbitMapping
import it.evoluzione.evo4.data.health.HealthConnectMapping
import it.evoluzione.evo4.data.model.DailyValueRecord

/**
 * Mappatura Google Health API v4 -> record giornalieri del backend
 * `evoluzione` (passo 236, lato dati puro). Sostituisce per il canale
 * server la mappatura Fitbit legacy dei passi 30-32: la Fitbit Web API
 * e' spenta dal 2026-11-02 e questa e' la base del fetcher nuovo.
 *
 * Regole oneste (stesse dei canali esistenti):
 * - source «google_health»: canale reale distinto da «health_connect»,
 *   «zepp» e dal defunto «fitbit», mai confuso;
 * - campo assente (null) = nessun record prodotto, MAI uno zero inventato;
 * - fuori range plausibile (stessi range di HealthConnectMapping) =
 *   scartato e dichiarato in [GoogleHealthMappingResult.rejected];
 * - i totali giornalieri steps/distanza sono SOMME EVO dei punti
 *   intraday grezzi attribuiti al giorno in tempo civile (vedi
 *   [GoogleHealthPayloadParsing]), non i rollup di Google: i grezzi
 *   restano archiviati e l'elaborazione e' ricalcolabile;
 * - piani (floors_climbed) = eccezione dichiarata (passo 243): floors
 *   e' rollup-only lato Google, il valore e' il countSum del
 *   DailyRollupDataPoint del giorno (aggregato Google, unica forma
 *   esposta), marcato come tale nel parsing; resta un record
 *   google_health come gli altri, mai confuso con una somma EVO;
 * - NON mappati di proposito (dichiarato, non dimenticato): il tipo
 *   `total-calories` di Google e' il totale giornaliero, NON le calorie
 *   attive: mapparlo su active_calories_kcal falserebbe il dato, come
 *   gia' deciso per caloriesOut Fitbit al passo 30; `active-energy-burned`
 *   (solo parte attiva, senza BMR) non ha ancora un codice parametro
 *   verificato nel backend: fuori finche' non esiste, mai forzato.
 */
data class GoogleHealthDaySummary(
    val recordDate: String, // ISO yyyy-MM-dd
    val steps: Long? = null,
    val distanceKm: Double? = null,
    val floors: Long? = null,
    val restingHrBpm: Long? = null,
    val sleepTotalMin: Long? = null,
    val sleepDeepMin: Long? = null,
    val sleepLightMin: Long? = null,
    val sleepRemMin: Long? = null,
    val sleepWakeMin: Long? = null,
    val weightKg: Double? = null,
    val spo2AvgPercent: Double? = null,
    val hrvDailyRmssdMs: Double? = null,
)

data class GoogleHealthMappingResult(
    val records: List<DailyValueRecord>,
    /** «code: motivo» per ogni valore presente ma scartato: dichiarato, mai nascosto. */
    val rejected: List<String>,
)

object GoogleHealthMapping {
    const val SOURCE: String = "google_health"

    fun mapDay(day: GoogleHealthDaySummary): GoogleHealthMappingResult {
        if (!FitbitMapping.isIsoDate(day.recordDate)) {
            return GoogleHealthMappingResult(emptyList(), listOf("recordDate: data non ISO '${day.recordDate}'"))
        }
        val records = mutableListOf<DailyValueRecord>()
        val rejected = mutableListOf<String>()
        fun add(code: String, value: Double?, unit: String, valid: Boolean, reason: String) {
            if (value == null) return
            if (!valid || value.isNaN()) rejected += "$code: $reason"
            else records += DailyValueRecord(code, day.recordDate, value, unit, SOURCE)
        }
        add("steps", day.steps?.toDouble(), "passi",
            day.steps != null && day.steps in 0..HealthConnectMapping.MAX_STEPS_PER_DAY, "passi fuori range")
        add("distance_km", day.distanceKm, "km",
            day.distanceKm != null && day.distanceKm in 0.0..(HealthConnectMapping.MAX_DISTANCE_METERS / 1_000.0), "distanza fuori range")
        add("floors_climbed", day.floors?.toDouble(), "piani",
            day.floors != null && day.floors in 0..HealthConnectMapping.MAX_FLOORS_PER_DAY, "piani fuori range")
        add("resting_hr_bpm", day.restingHrBpm?.toDouble(), "bpm",
            day.restingHrBpm != null && day.restingHrBpm in HealthConnectMapping.MIN_HR_BPM..HealthConnectMapping.MAX_HR_BPM, "FC a riposo fuori range")
        add("sleep_duration_min", day.sleepTotalMin?.toDouble(), "min",
            day.sleepTotalMin != null && day.sleepTotalMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "durata sonno fuori range")
        add("sleep_deep_min", day.sleepDeepMin?.toDouble(), "min",
            day.sleepDeepMin != null && day.sleepDeepMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "sonno profondo fuori range")
        add("sleep_light_min", day.sleepLightMin?.toDouble(), "min",
            day.sleepLightMin != null && day.sleepLightMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "sonno leggero fuori range")
        add("sleep_rem_min", day.sleepRemMin?.toDouble(), "min",
            day.sleepRemMin != null && day.sleepRemMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "sonno REM fuori range")
        add("sleep_awake_min", day.sleepWakeMin?.toDouble(), "min",
            day.sleepWakeMin != null && day.sleepWakeMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "veglia notturna fuori range")
        add("weight_kg", day.weightKg, "kg",
            day.weightKg != null && day.weightKg in HealthConnectMapping.MIN_WEIGHT_KG..HealthConnectMapping.MAX_WEIGHT_KG, "peso fuori range")
        add("spo2_percent", day.spo2AvgPercent, "%",
            day.spo2AvgPercent != null && day.spo2AvgPercent in HealthConnectMapping.MIN_SPO2_PERCENT..HealthConnectMapping.MAX_SPO2_PERCENT, "SpO2 fuori range")
        add("hrv_ms", day.hrvDailyRmssdMs, "ms",
            day.hrvDailyRmssdMs != null && day.hrvDailyRmssdMs in 0.0..HealthConnectMapping.MAX_HRV_MS, "HRV fuori range")
        return GoogleHealthMappingResult(records, rejected)
    }

    /** Più giorni in ordine di data crescente; i rifiuti restano per-giorno nel risultato. */
    fun mapDays(days: List<GoogleHealthDaySummary>): GoogleHealthMappingResult {
        val sorted = days.sortedBy { it.recordDate }
        val records = sorted.flatMap { mapDay(it).records }
        val rejected = sorted.flatMap { day -> mapDay(day).rejected.map { "${day.recordDate} $it" } }
        return GoogleHealthMappingResult(records, rejected)
    }
}
