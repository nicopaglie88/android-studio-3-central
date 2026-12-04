package it.roadpilot.preview

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Runs the actual private BRouter engine on Android using the public Reykjavík
 * segment built into the test APK only. No account, GPS or network in the app.
 * Map data: © OpenStreetMap contributors (ODbL), from the official BRouter endpoint.
 */
@RunWith(AndroidJUnit4::class)
class BRouterOnDeviceTest {
    private val from = PreviewGate.Point(64.141865, -21.927856)
    private val to = PreviewGate.Point(64.150562, -21.948338)

    @Test
    fun computesAndValidatesOfflineRouteOnAndroid() {
        val registry = InstrumentationRegistry.getInstrumentation()
        val tmp = kotlin.io.path.createTempDirectory(registry.targetContext.cacheDir.toPath(), "road_ci_").toFile()
        try {
            val files = listOf("profiles/car-fast.brf", "profiles/lookups.dat", "segments/W25_N60.rd5")
            for (relative in files) {
                val file = File(tmp, relative)
                file.parentFile?.mkdirs()
                registry.context.assets.open("routing_fixture/" + relative).use { input ->
                    file.outputStream().use { output -> input.copyTo(output) }
                }
            }
            val engine = BRouterPreviewEngine(tmp)
            val coverage = engine.coverage()
            assertEquals(setOf("W25_N60.rd5"), coverage)
            val route = engine.compute(from, to)
            assertNotNull("No offline route returned", route)
            checkNotNull(route)
            assertTrue(route.size in 20..2000)
            val gate = PreviewGate()
            gate.updateHost(PreviewGate.Host.PARKED)
            val request = gate.begin(from, to, coverage)
            assertEquals(PreviewGate.Status.READY, request.status())
            assertEquals(PreviewGate.Status.PREVIEW, gate.finish(request.request(), route, coverage).status())
            assertEquals(route.size, gate.current().size)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun failsClosedWhenRegionIsMissing() {
        val registry = InstrumentationRegistry.getInstrumentation()
        val empty = kotlin.io.path.createTempDirectory(registry.targetContext.cacheDir.toPath(), "road_empty_").toFile()
        try {
            assertNull(BRouterPreviewEngine(empty).compute(from, to))
        } finally {
            empty.deleteRecursively()
        }
    }
}
