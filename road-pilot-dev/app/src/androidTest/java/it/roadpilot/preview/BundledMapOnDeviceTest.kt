package it.roadpilot.preview

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Runs only after replacing the disposable emulator app with the map fixture APK. */
@RunWith(AndroidJUnit4::class)
class BundledMapOnDeviceTest {
    @Test
    fun opensSignedApkMapWithoutAnyExternalFileOrLocationPermission() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val bundle = checkNotNull(OfflinePreviewPack.open(ctx)) { "No validated data from the fixture APK" }
        assertTrue(bundle.raster.isFile)
        assertTrue(bundle.root.path.startsWith(ctx.noBackupFilesDir.canonicalPath + "/road-preview-packs/"))
        assertEquals(bundle.root, checkNotNull(OfflinePreviewPack.open(ctx)).root)
        val route = BRouterPreviewEngine(bundle.root).compute(
            PreviewGate.Point(64.141865, -21.927856), bundle.destination.point()
        )
        assertTrue(checkNotNull(route).size in 20..2000)
        checkNotNull(OfflineMapFrame.prepare(bundle.raster, route,
            android.graphics.RectF(12f, 16f, 492f, 336f), bundle.minZoom, bundle.maxZoom)).use {
            assertEquals("© OpenStreetMap contributors", it.attribution)
        }
    }
}
