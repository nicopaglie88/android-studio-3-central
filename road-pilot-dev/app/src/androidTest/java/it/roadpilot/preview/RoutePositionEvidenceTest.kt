package it.roadpilot.preview

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutePositionEvidenceTest {
    private fun p(east: Double, north: Double = 0.0) = PreviewGate.Point(45.0 + north, 10.0 + east)
    private fun fix(east: Double, at: Long, north: Double = 0.0, accuracy: Double = 5.0, mock: Boolean = false) =
        RoutePositionEvidence.Fix(p(east, north), at * 1_000_000_000L, accuracy, mock)
    private fun observe(e: RoutePositionEvidence, f: RoutePositionEvidence.Fix, now: Long) =
        e.observe(f, now * 1_000_000_000L)

    @Test fun requiresConsistentRecentLocationAndDropsItWhenOffRoute() {
        val e = RoutePositionEvidence(listOf(p(0.0), p(0.002), p(0.004)))
        assertNull(observe(e, fix(0.0004, 10), 10))
        val verdict = observe(e, fix(0.0005, 11), 11)
        assertNotNull(verdict)
        assertTrue(verdict!!.alongM() in 37.0..42.0)
        assertNull(observe(e, fix(0.0006, 12, north = 0.001), 12))
        assertNull(observe(e, fix(0.0007, 13), 13))
        assertNotNull(observe(e, fix(0.0008, 14), 14))
    }

    @Test fun rejectsMockWeakStaleAndReplayedFixesAndImplausibleJumps() {
        val e = RoutePositionEvidence(listOf(p(0.0), p(0.004)))
        assertNull(observe(e, fix(0.0004, 10, mock = true), 10))
        assertNull(observe(e, fix(0.0004, 11, accuracy = 35.0), 11))
        assertNull(observe(e, fix(0.0004, 12), 18))
        assertNull(observe(e, fix(0.0004, 19), 19))
        assertNotNull(observe(e, fix(0.0005, 20), 20))
        assertNull(observe(e, fix(0.0005, 20), 20))
        assertNull(observe(e, fix(0.0006, 21), 21))
        assertNull(observe(e, fix(0.0039, 22), 22))
    }

    @Test fun refusesToChooseBetweenOverlappingBranches() {
        val e = RoutePositionEvidence(listOf(p(0.0), p(0.004), p(0.001)))
        assertNull(observe(e, fix(0.0020, 10), 10))
        assertNull(observe(e, fix(0.0021, 11), 11))
    }
}
