package it.evoluzione.app.dev

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutEnergyAutofillPolicyTest {
    private fun tryIt(kind: String = "PESI", demo: Boolean = false, done: Boolean = false,
                      end: Long = 1_000_000L, now: Long = 1_100_000L, last: Long? = null) =
        WorkoutEnergyAutofillPolicy.eligible(kind, demo, done, 900_000L, end, now, 400_000L, last)

    @Test fun onlyRecentRealWeightsAreEligible() {
        assertTrue(tryIt())
        assertFalse(tryIt(kind = "CARDIO"))
        assertFalse(tryIt(demo = true))
        assertFalse(tryIt(done = true))
        assertFalse(tryIt(end = 950_000L))
        assertFalse(tryIt(now = 99_000_000L))
        assertFalse(tryIt(now = 999_999L))
    }

    @Test fun retryIsDebouncedAndRejectsFutureMonotonicTimes() {
        assertTrue(tryIt(last = 100_000L))
        assertFalse(tryIt(last = 100_001L))
        assertFalse(tryIt(last = 450_000L))
    }
}
