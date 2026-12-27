package it.roadpilot.preview

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(AndroidJUnit4::class)
class StandaloneMapImportOnDeviceTest {
    @Test
    fun onlyManifestInAppOpensMapAfterImport() {
        val registry = InstrumentationRegistry.getInstrumentation()
        val target = registry.targetContext
        assertTrue(OfflinePreviewPack.hasBundledManifest(target))
        assertTrue(target.assets.list("road-preview-data").orEmpty().isEmpty())
        assertNull("No offline map before import", OfflinePreviewPack.open(target))
        val fixture = File.createTempFile("public_qa_map_", ".zip", target.cacheDir)
        try {
            ZipOutputStream(fixture.outputStream()).use { zip ->
                for ((asset, name) in listOf(
                    "reykjavik.mbtiles" to "preview.mbtiles",
                    "profiles/car-fast.brf" to "profiles/car-fast.brf",
                    "profiles/lookups.dat" to "profiles/lookups.dat",
                    "segments/W25_N60.rd5" to "segments/W25_N60.rd5"
                )) {
                    zip.putNextEntry(ZipEntry(name))
                    registry.context.assets.open("routing_fixture/" + asset).use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
            val pack = checkNotNull(OfflinePreviewPack.importArchive(target, fixture))
            assertTrue(pack.raster.isFile)
            assertEquals(pack.root, checkNotNull(OfflinePreviewPack.open(target)).root)
            val route = BRouterPreviewEngine(pack.root).compute(
                PreviewGate.Point(64.141865, -21.927856), pack.destination.point()
            )
            assertTrue(checkNotNull(route).size in 20..2000)
        } finally {
            fixture.delete()
        }
    }
}
