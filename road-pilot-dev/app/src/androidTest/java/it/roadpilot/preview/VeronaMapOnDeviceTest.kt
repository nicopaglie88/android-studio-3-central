package it.roadpilot.preview

import android.graphics.RectF
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class VeronaMapOnDeviceTest {
    @Test
    fun importsPinnedVeronaPackAndRendersOfflineRoute() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        assertTrue(OfflinePreviewPack.hasBundledManifest(ctx))
        assertTrue(ctx.assets.list("road-preview-data").orEmpty().isEmpty())
        assertNull(OfflinePreviewPack.open(ctx))
        val fixture = File(ctx.cacheDir, "public-verona-qa.zip")
        try {
            assertTrue(fixture.length() in 199_000_000L..201_000_000L)
            val imported = checkNotNull(OfflinePreviewPack.importArchive(ctx, fixture))
            assertEquals("public-verona-stadium-test", imported.destination.id())
            assertEquals(imported.root, checkNotNull(OfflinePreviewPack.open(ctx)).root)
            val route = checkNotNull(BRouterPreviewEngine(imported.root).compute(
                PreviewGate.Point(45.4296, 10.9819), imported.destination.point()
            ))
            assertTrue(route.size in 60..140)
            checkNotNull(OfflineMapFrame.prepare(imported.raster, route,
                RectF(12f, 16f, 492f, 336f), imported.minZoom, imported.maxZoom)).use {
                assertTrue(it.attribution.contains("OpenStreetMap contributors"))
                assertTrue(it.attribution.contains("Protomaps"))
            }
        } finally {
            fixture.delete()
        }
    }
}
