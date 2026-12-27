package it.evoluzione.app.dev

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.temporal.ChronoUnit

/** Foreground, locally authorized reading. Only timestamped weight records from Zepp, never daily averages. */
internal object ZeppScaleWeightReader {
    private const val ZEPP = "com.huami.watch.hmwatchmanager"

    internal fun verifiedOrigin(origin: String, device: Int?, method: Int): Boolean =
        origin == ZEPP && (device == null || device == Device.TYPE_UNKNOWN || device == Device.TYPE_SCALE) &&
            (method == Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED ||
                method == Metadata.RECORDING_METHOD_ACTIVELY_RECORDED ||
                method == Metadata.RECORDING_METHOD_UNKNOWN)

    // Health Connect confirms the writing app even when Zepp omits hardware metadata.
    // Never equate UNKNOWN with a verified scale measurement. Explicit manual entries are excluded.
    suspend fun weighIns(client: HealthConnectClient, before: Instant): List<WorkoutEnergyEstimate.WeighIn> {
        val window = TimeRangeFilter.between(before.minus(30, ChronoUnit.DAYS), before.plusMillis(1))
        val values = mutableListOf<WorkoutEnergyEstimate.WeighIn>()
        var page: String? = null
        val seen = hashSetOf<String>()
        repeat(20) {
            val result = client.readRecords(ReadRecordsRequest(
                recordType = WeightRecord::class,
                timeRangeFilter = window,
                dataOriginFilter = setOf(DataOrigin(ZEPP)),
                pageSize = 100,
                pageToken = page
            ))
            for (record in result.records) {
                val m = record.metadata
                if (record.time <= before && verifiedOrigin(m.dataOrigin.packageName, m.device?.type, m.recordingMethod)) {
                    values.add(WorkoutEnergyEstimate.WeighIn(record.time, record.weight.inKilograms, true))
                }
            }
            page = result.pageToken?.takeIf { it.isNotBlank() } ?: return values
            check(seen.add(requireNotNull(page))) { "Repeated Health Connect page" }
        }
        error("Incomplete scale weight read")
    }
}
