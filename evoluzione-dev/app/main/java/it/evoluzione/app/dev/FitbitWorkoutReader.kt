package it.evoluzione.app.dev

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant

/**
 * Explicit foreground workout read; caller checks permission first.
 * Only HR samples exported by Fitbit. Retrospective respiration and non-localized estimates
 * must not be presented as workout measurements. No data leaves this function for logging.
 */
internal object FitbitWorkoutReader {
    private val source = DataOrigin(FitbitWorkoutSamples.ORIGIN)
    private const val maxPages = 100

    suspend fun heartRate(client: HealthConnectClient, start: Instant, end: Instant): FitbitWorkoutSamples.Summary {
        val accumulator = FitbitWorkoutSamples(start, end)
        var page: String? = null
        val seen = hashSetOf<String>()
        repeat(maxPages) {
            val reply = client.readRecords(ReadRecordsRequest(
                recordType = HeartRateRecord::class,
                timeRangeFilter = TimeRangeFilter.between(start, end),
                dataOriginFilter = setOf(source),
                pageSize = 100,
                pageToken = page
            ))
            for (record in reply.records) {
                val origin = record.metadata.dataOrigin.packageName
                for (p in record.samples) accumulator.add(origin, p.time, p.beatsPerMinute)
            }
            page = reply.pageToken?.takeIf { it.isNotBlank() } ?: return accumulator.finish()
            check(seen.add(requireNotNull(page))) { "Repeated Health Connect page" }
        }
        error("Incomplete Health Connect scan")
    }
}
