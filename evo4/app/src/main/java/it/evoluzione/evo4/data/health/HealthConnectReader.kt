package it.evoluzione.evo4.data.health

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/**
 * Lettore Android Health Connect vero (passo 27): produce [HcDayAggregate]
 * per [HealthConnectMapping] usando connect-client 1.1.0 (dipendenza in
 * build.gradle, API verificate sull'AAR ufficiale Google Maven).
 *
 * Onestà dei dati:
 * - disponibilità e permessi sono letti dal sistema, mai presunti: se HC non
 *   è disponibile o mancano permessi, [readDay] produce comunque solo i campi
 *   leggibili e il chiamante dichiara lo stato (nessun valore inventato);
 * - aggregati assenti = campo null (mai zero), come da contratto mapping;
 * - il sonno appartiene alla data di FINE sessione (convenzione HC già
 *   dichiarata nel mapping): le sessioni lette sono quelle che terminano nel
 *   giorno; senza fasi, la durata viene dall'aggregato SLEEP_DURATION_TOTAL;
 * - peso = ultima pesata del giorno (il canale tipico è la bilancia Zepp via
 *   HC); SpO2 = media dei campioni del giorno; HRV = ultimo campione del
 *   giorno; FC media/riposo = medie aggregate HC.
 *
 * La compilazione di questo file è verificata su host contro classes.jar
 * della 1.1.0; il comportamento su dispositivo resta da collaudare nella
 * prima build/dispositivo reale (permessi runtime inclusi).
 */
class HealthConnectReader(private val context: Context) {

    fun availability(): HcAvailability =
        HealthConnectPlan.availabilityFromSdkStatus(HealthConnectClient.getSdkStatus(context))

    private fun clientOrNull(): HealthConnectClient? =
        if (availability() == HcAvailability.AVAILABLE) HealthConnectClient.getOrCreate(context) else null

    suspend fun grantedPermissions(): Set<String> =
        clientOrNull()?.permissionController?.getGrantedPermissions() ?: emptySet()

    suspend fun missingPermissions(): Set<String> =
        HealthConnectPlan.missingPermissions(grantedPermissions())

    suspend fun readDay(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): HcDayAggregate {
        val client = clientOrNull() ?: return HcDayAggregate(recordDate = date.toString())
        val start = date.atStartOfDay(zone).toInstant()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant()
        val range = TimeRangeFilter.between(start, end)

        val agg = client.aggregate(
            AggregateRequest(
                metrics = setOf(
                    StepsRecord.COUNT_TOTAL,
                    DistanceRecord.DISTANCE_TOTAL,
                    FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL,
                    ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL,
                    TotalCaloriesBurnedRecord.ENERGY_TOTAL,
                    RestingHeartRateRecord.BPM_AVG,
                    HeartRateRecord.BPM_AVG,
                    SleepSessionRecord.SLEEP_DURATION_TOTAL,
                ),
                timeRangeFilter = range,
            )
        )

        // Sonno: sessioni che terminano nel giorno (data di fine = recordDate).
        val sleepSessions = client.readRecords(
            ReadRecordsRequest(SleepSessionRecord::class, range)
        ).records.filter { rec ->
            LocalDate.ofInstant(rec.endTime, zone) == date
        }
        val segments = sleepSessions.flatMap { rec ->
            rec.stages.map { stage ->
                SleepStageSegment(
                    stageType = stage.stage,
                    minutes = Duration.between(stage.startTime, stage.endTime).toMinutes(),
                )
            }
        }
        val sleep = HealthConnectPlan.aggregateSleep(segments)
        val sleepDuration = sleep.durationMin
            ?: agg[SleepSessionRecord.SLEEP_DURATION_TOTAL]?.toMinutes()

        val weights = client.readRecords(ReadRecordsRequest(WeightRecord::class, range)).records
        val lastWeightRecord = weights.maxByOrNull { it.time }
        val lastWeight = lastWeightRecord?.weight?.inKilograms
        // Origine reale della pesata scelta (passo 235): dai metadati HC,
        // cosi' il mapping puo' attribuire la fonte Zepp solo se vera.
        val weightOrigin = lastWeightRecord?.metadata?.dataOrigin?.packageName

        val spo2 = client.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, range)).records
        val hrv = client.readRecords(
            ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, range)
        ).records

        // Istanti REALI di misura del giorno (passo 380, alimentazione
        // freschezza): fine delle sessioni di sonno del giorno, ora
        // della pesata, ore SpO2/HRV. Nessun istante = null dichiarato,
        // mai la data del giorno con un'ora inventata.
        val measuredInstants = ArrayList<java.time.Instant>()
        sleepSessions.forEach { measuredInstants.add(it.endTime) }
        lastWeightRecord?.let { measuredInstants.add(it.time) }
        spo2.forEach { measuredInstants.add(it.time) }
        hrv.forEach { measuredInstants.add(it.time) }

        return HcDayAggregate(
            recordDate = date.toString(),
            steps = agg[StepsRecord.COUNT_TOTAL],
            distanceMeters = agg[DistanceRecord.DISTANCE_TOTAL]?.inMeters,
            floorsClimbed = agg[FloorsClimbedRecord.FLOORS_CLIMBED_TOTAL]?.let { Math.round(it) },
            activeCaloriesKcal = agg[ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL]?.inKilocalories,
            totalCaloriesKcal = agg[TotalCaloriesBurnedRecord.ENERGY_TOTAL]?.inKilocalories,
            sleepDurationMin = sleepDuration,
            sleepDeepMin = sleep.deepMin,
            sleepLightMin = sleep.lightMin,
            sleepRemMin = sleep.remMin,
            sleepAwakeMin = sleep.awakeMin,
            restingHrBpm = agg[RestingHeartRateRecord.BPM_AVG],
            averageHrBpm = agg[HeartRateRecord.BPM_AVG],
            spo2Percent = HealthConnectPlan.mean(spo2.map { it.percentage.value }),
            hrvMs = hrv.maxByOrNull { it.time }?.heartRateVariabilityMillis,
            weightKg = lastWeight,
            weightOriginPackage = weightOrigin,
            latestMeasuredAtIso = measuredInstants.maxOrNull()?.toString(),
            weightMeasuredAtIso = lastWeightRecord?.time?.toString(),
        )
    }

    /**
     * Ultimo respiro reale da Health Connect (passo 410): legge i
     * RespiratoryRateRecord nella finestra a ritroso dichiarata in
     * [HealthConnectPlan] e delega alla logica pura la selezione
     * (freschezza <= 5 min, banda plausibile). HC non disponibile,
     * permesso respiro non concesso o nessun campione valido = null
     * («respiro n.d.» nel monitoraggio), mai un valore inventato.
     * Un errore di lettura si propaga al chiamante, che lo dichiara.
     */
    suspend fun readLatestBreathRate(nowSec: Long = System.currentTimeMillis() / 1000): Double? {
        val client = clientOrNull() ?: return null
        val end = java.time.Instant.ofEpochSecond(nowSec)
        val start = java.time.Instant.ofEpochSecond(nowSec - HealthConnectPlan.BREATH_LOOKBACK_SEC)
        val records = client.readRecords(
            ReadRecordsRequest(RespiratoryRateRecord::class, TimeRangeFilter.between(start, end))
        ).records
        val samples = records.map { HealthConnectPlan.HcBreathSample(it.time.epochSecond, it.rate) }
        return HealthConnectPlan.latestBreathRate(samples, nowSec)
    }

    /** Aggregati REALI dell'ultima finestra letta da [readWindow] (passo 380): vuoti prima di ogni giro. */
    var lastWindowAggregates: List<HcDayAggregate> = emptyList()
        private set

    /** Finestra di giorni (default 7) già mappata sui record backend, via [HealthConnectMapping]. */
    suspend fun readWindow(endIso: String, days: Int = HealthConnectPlan.DEFAULT_READ_DAYS): HcMappingResult {
        val zone = ZoneId.systemDefault()
        val aggregates = HealthConnectPlan.windowDates(endIso, days).map { iso ->
            readDay(LocalDate.parse(iso), zone)
        }
        lastWindowAggregates = aggregates
        return HealthConnectMapping.mapDays(aggregates)
    }
}
