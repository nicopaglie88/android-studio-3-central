package it.evoluzione.app.dev

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

/**
 * Exercises the exact aggregation used by the production-style Android reader.
 * Deliberately does not initialize Health Connect or mint records for any real account.
 */
@RunWith(AndroidJUnit4::class)
class FitbitWindowOnDeviceTest {
    private val start = Instant.parse("2026-01-01T10:00:00Z")
    private val end = start.plusSeconds(60)
    @Test
    fun ignoresOtherSourcesAndSamplesOutsideTheWindow() {
        val readings = FitbitWorkoutSamples(start, end)
        readings.add("synthetic.other.source", start.plusSeconds(10), 195)
        readings.add(FitbitWorkoutSamples.ORIGIN, start.minusMillis(1), 180)
        readings.add(FitbitWorkoutSamples.ORIGIN, end, 185)
        readings.add(FitbitWorkoutSamples.ORIGIN, start, 91)
        readings.add(FitbitWorkoutSamples.ORIGIN, end.minusMillis(1), 129)
        readings.add(FitbitWorkoutSamples.ORIGIN, start, 91)
        val summary = readings.finish()
        assertEquals(2, summary.sampleCount())
        assertTrue(summary.meanBpm() == 110L)
        assertTrue(summary.maxBpm() == 129L)
    }
    @Test
    fun doesNotInventValuesOnMissingOrConflictingData() {
        val readings = FitbitWorkoutSamples(start, end)
        assertNull(readings.finish().meanBpm())
        readings.add(FitbitWorkoutSamples.ORIGIN, start, 100)
        readings.add(FitbitWorkoutSamples.ORIGIN, start, 150)
        assertTrue(readings.finish().conflictingSamples())
        assertNull(readings.finish().meanBpm())
        assertNull(readings.finish().maxBpm())
    }
    @Test
    fun retriesRecentUnresolvedSessionsWhenReturningFromSync() {
        val now = 100_000_000L
        val monotonic = 480_000L
        val recent = FitbitRefreshPolicy.Session("pending", now - 60_000L, false, false)
        val rows = listOf(recent, recent.copy(id = "newer", end = now - 2_000L),
            recent.copy(id = "resolved", resolved = true), recent.copy(id = "demo", demo = true),
            recent.copy(id = "old", end = now - 86_400_001L), recent.copy(id = "future", end = now + 1))
        assertEquals(listOf("pending", "newer"), FitbitRefreshPolicy.pending(rows, "pending", now, monotonic, emptyMap()))
        assertEquals(listOf("newer"), FitbitRefreshPolicy.pending(rows, "pending", now, monotonic,
            mapOf("pending" to monotonic - 29_999L)))
        assertEquals(listOf("pending", "newer"), FitbitRefreshPolicy.pending(rows, "pending", now, monotonic,
            mapOf("pending" to monotonic - 30_000L)))
        assertEquals(300_000L, FitbitRefreshPolicy.INTERVAL_MILLIS)
    }

    @Test
    fun onlyObservedIntervalsCanCountTowardALocalTarget() {
        val series = java.util.TreeMap<Instant, Long>()
        val target = WorkoutHeartEvidence.Target(100, 130, 40_000L)
        series[start] = 110
        series[start.plusSeconds(10)] = 110
        series[start.plusSeconds(20)] = 112
        series[start.plusSeconds(55)] = 119
        val sparse = WorkoutHeartEvidence.estimate(start, end, series, target)
        assertEquals(20_000L, sparse.observedMs())
        assertEquals(33, sparse.coveragePercent())
        assertEquals(WorkoutHeartEvidence.Match.INSUFFICIENT, sparse.classify(target))
        series[start.plusSeconds(30)] = 120
        series[start.plusSeconds(40)] = 140
        series[start.plusSeconds(50)] = 126
        val dense = WorkoutHeartEvidence.estimate(start, end, series, target)
        assertEquals(55_000L, dense.observedMs())
        assertEquals(35_000L, dense.inZoneMs())
        assertEquals(WorkoutHeartEvidence.Match.IN_LINE, dense.classify(target))
        assertEquals(WorkoutHeartEvidence.Match.INSUFFICIENT, dense.classify(null))
    }

}
