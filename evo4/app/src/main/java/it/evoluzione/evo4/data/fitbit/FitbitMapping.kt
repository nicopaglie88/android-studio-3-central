package it.evoluzione.evo4.data.fitbit

import it.evoluzione.evo4.data.health.HealthConnectMapping
import it.evoluzione.evo4.data.model.DailyValueRecord
import java.time.LocalDate

/**
 * Mappatura Fitbit Web API -> record giornalieri del backend `evoluzione`
 * (passo 30, lato dati puro: nessuna rete, nessun token, nessun OAuth qui).
 *
 * Contesto deciso (GOAL): aggancio Fitbit DIRETTO via Web API lato server
 * (Supabase Edge Functions + sync periodica), senza Google Fit/Health
 * Connect. Questa logica pura è il pezzo verificabile su host: il fetcher
 * server (passo successivo, richiede app Fitbit registrata e consenso
 * OAuth di Nicola — intervento suo, non aggirabile) produrrà per ogni
 * giorno un [FitbitDaySummary] dai payload ufficiali:
 * - GET /1/user/-/activities/date/{date}.json  -> summary (steps, floors,
 *   distances[activity=totalDistance], restingHeartRate in heart)
 * - GET /1/user/-/sleep/date/{date}.json       -> summary.stages
 *   (deep/light/rem/wake) e totalMinutesAsleep
 * - GET /1/user/-/body/log/weight/date/{date}.json -> ultima pesata
 * - GET /1/user/-/spo2/date/{date}/all.json    -> avg.value
 * - GET /1/user/-/hrv/date/{date}/all.json     -> summary.dailyRmssd
 *
 * Regole oneste:
 * - source «fitbit»: canale reale distinto da health_connect, mai confuso;
 * - campo assente (null) = nessun record prodotto, MAI uno zero inventato;
 * - fuori range plausibile (stessi range di HealthConnectMapping) =
 *   scartato e dichiarato in [FitbitMappingResult.rejected];
 * - distanza Fitbit: l'API restituisce la distanza nell'unità impostata
 *   sull'account Fitbit; per l'account di Nicola (metrica) è km e viene
 *   registrata come tale SENZA conversioni — se l'unità account cambiasse,
 *   il fetcher server deve dichiararlo, questa mappatura non indovina;
 * - NON mappati di proposito (dichiarato, non dimenticato):
 *   caloriesOut Fitbit è il totale giornaliero, NON le calorie attive:
 *   mapparlo su active_calories_kcal falserebbe il dato, quindi resta
 *   fuori finché il backend non ha un codice per il totale;
 *   i minuti attivi (fairly/veryActive) non hanno un codice parametro
 *   verificato nel backend: fuori, mai forzati su codici esistenti;
 * - il dettaglio intraday minuto-per-minuto richiede approvazione Fitbit
 *   aggiuntiva (nota già presente in sezione Evoluzione): questa
 *   mappatura usa solo i riassunti giornalieri, disponibili con gli scope
 *   standard activity/sleep/heartrate/weight/oxygen_saturation/
 *   heart_rate_variability in sola lettura.
 */
data class FitbitDaySummary(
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

data class FitbitMappingResult(
    val records: List<DailyValueRecord>,
    /** «code: motivo» per ogni valore presente ma scartato: dichiarato, mai nascosto. */
    val rejected: List<String>,
)

object FitbitMapping {
    const val SOURCE: String = "fitbit"

    fun isIsoDate(value: String): Boolean =
        runCatching { LocalDate.parse(value) }.isSuccess

    fun mapDay(day: FitbitDaySummary): FitbitMappingResult {
        if (!isIsoDate(day.recordDate)) {
            return FitbitMappingResult(emptyList(), listOf("recordDate: data non ISO '${day.recordDate}'"))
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
        // Fitbit «wake» nelle fasi sonno = veglia intrasleep: stesso codice della veglia HC.
        add("sleep_awake_min", day.sleepWakeMin?.toDouble(), "min",
            day.sleepWakeMin != null && day.sleepWakeMin in 0..HealthConnectMapping.MAX_SLEEP_MIN, "veglia notturna fuori range")
        add("weight_kg", day.weightKg, "kg",
            day.weightKg != null && day.weightKg in HealthConnectMapping.MIN_WEIGHT_KG..HealthConnectMapping.MAX_WEIGHT_KG, "peso fuori range")
        add("spo2_percent", day.spo2AvgPercent, "%",
            day.spo2AvgPercent != null && day.spo2AvgPercent in HealthConnectMapping.MIN_SPO2_PERCENT..HealthConnectMapping.MAX_SPO2_PERCENT, "SpO2 fuori range")
        add("hrv_ms", day.hrvDailyRmssdMs, "ms",
            day.hrvDailyRmssdMs != null && day.hrvDailyRmssdMs in 0.0..HealthConnectMapping.MAX_HRV_MS, "HRV fuori range")
        return FitbitMappingResult(records, rejected)
    }

    /** Più giorni in ordine di data crescente; i rifiuti restano per-giorno nel risultato. */
    fun mapDays(days: List<FitbitDaySummary>): FitbitMappingResult {
        val sorted = days.sortedBy { it.recordDate }
        val records = sorted.flatMap { mapDay(it).records }
        val rejected = sorted.flatMap { day -> mapDay(day).rejected.map { "${day.recordDate} $it" } }
        return FitbitMappingResult(records, rejected)
    }
}

/**
 * Piano chiamate giornaliere della Web API Fitbit (percorsi ufficiali v1,
 * sola lettura). Puro: costruisce solo i percorsi; rete e OAuth stanno nel
 * fetcher server futuro. Data non ISO = nessun percorso, mai date inventate.
 */
object FitbitApiPlan {
    val SCOPES: List<String> = listOf(
        "activity", "sleep", "heartrate", "weight", "oxygen_saturation", "heart_rate_variability",
    )

    fun endpointsFor(dateIso: String): List<String> {
        if (!FitbitMapping.isIsoDate(dateIso)) return emptyList()
        return listOf(
            "/1/user/-/activities/date/$dateIso.json",
            "/1/user/-/sleep/date/$dateIso.json",
            "/1/user/-/body/log/weight/date/$dateIso.json",
            "/1/user/-/spo2/date/$dateIso/all.json",
            "/1/user/-/hrv/date/$dateIso/all.json",
        )
    }
}
