package it.evoluzione.app.dev

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant

@RunWith(AndroidJUnit4::class)
class WorkoutEnergyEstimateTest {
    private val start = Instant.parse("2026-01-01T10:00:00Z")
    private val end = start.plusSeconds(1800)
    private val weights = WorkoutEnergyEstimate.Activity.WEIGHTS_GENERAL_TO_VIGOROUS
    @Test
    fun usesAttributedRecentWeightAndCountsOnlyEnergyAboveRest() {
        val today = start.minusSeconds(2400)
        val range = checkNotNull(WorkoutEnergyEstimate.estimate(weights, start, end, listOf(
            WorkoutEnergyEstimate.WeighIn(today, 80.0, true),
            WorkoutEnergyEstimate.WeighIn(start.minusSeconds(900), 99.0, false),
            WorkoutEnergyEstimate.WeighIn(start.plusSeconds(1), 93.0, true))))
        assertEquals(105, range.lowerKcal())
        assertEquals(210, range.upperKcal())
        assertEquals(today, range.weightMeasuredAt())
    }
    @Test
    fun cannotGuessCaloriesWithoutActivityOrRecentReliableWeight() {
        val old = WorkoutEnergyEstimate.WeighIn(start.minusSeconds(32L * 24 * 60 * 60), 80.0, true)
        val recent = WorkoutEnergyEstimate.WeighIn(start.minusSeconds(20), 80.0, true)
        assertNull(WorkoutEnergyEstimate.estimate(weights, start, end, listOf(old)))
        assertNull(WorkoutEnergyEstimate.estimate(WorkoutEnergyEstimate.Activity.UNKNOWN, start, end, listOf(recent)))
        assertNull(WorkoutEnergyEstimate.estimate(weights, start, start.plusSeconds(1), listOf(recent)))
        assertNull(WorkoutEnergyEstimate.estimate(weights, start, end, listOf(recent,
            WorkoutEnergyEstimate.WeighIn(recent.time(), 91.0, true))))
    }
}
