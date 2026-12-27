package it.roadpilot.preview

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import java.io.ByteArrayOutputStream
import androidx.car.app.OnDoneCallback
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.OnClickDelegate
import androidx.car.app.model.PaneTemplate
import androidx.car.app.model.Row
import androidx.car.app.serialization.Bundleable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import androidx.car.app.navigation.model.MapWithContentTemplate
import androidx.car.app.testing.TestAppManager
import androidx.car.app.testing.TestCarContext
import androidx.car.app.testing.TestScreenManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.test.ext.junit.runners.AndroidJUnit4
import it.roadpilot.car.OfflineMapPreviewScreen
import it.roadpilot.car.previewStatus
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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
            val annotated = checkNotNull(engine.detailed(from, to)) { "No offline route returned" }
            val route = annotated.geometry
            assertTrue(route.size in 20..2000)
            assertTrue("Real fixture route did not contain usable BRouter hints", annotated.hints.isNotEmpty())
            assertTrue(annotated.hints.any { it.turn in setOf(RoadRoutePreview.Turn.LEFT, RoadRoutePreview.Turn.RIGHT,
                RoadRoutePreview.Turn.SLIGHT_LEFT, RoadRoutePreview.Turn.SLIGHT_RIGHT,
                RoadRoutePreview.Turn.SHARP_LEFT, RoadRoutePreview.Turn.SHARP_RIGHT,
                RoadRoutePreview.Turn.ROUNDABOUT, RoadRoutePreview.Turn.EXIT_LEFT, RoadRoutePreview.Turn.EXIT_RIGHT) })
            assertTrue(annotated.hints.zipWithNext().all { (a,b) -> a.routeIndex < b.routeIndex })
            val gate = PreviewGate()
            gate.updateHost(PreviewGate.Host.PARKED)
            val request = gate.begin(from, to, coverage)
            assertEquals(PreviewGate.Status.READY, request.status())
            assertEquals(PreviewGate.Status.PREVIEW, gate.finish(request.request(), route, coverage).status())
            assertEquals(route.size, gate.current().size)
            val updates = mutableListOf<PreviewCoordinator.Update>()
            val direct = java.util.concurrent.Executor { it.run() }
            val coordinator = PreviewCoordinator.withAnnotations(
                { _, _ -> annotated }, direct, direct, { coverage }, { updates.add(it) }
            )
            coordinator.hostChanged(PreviewGate.Host.PARKED)
            coordinator.select(from, to)
            val published = updates.last()
            assertEquals(PreviewGate.Status.PREVIEW, published.status())
            assertEquals(annotated.hints, published.turns())
            assertTrue(previewStatus(published.turns().size).contains("Solo anteprima"))
            coordinator.hostChanged(PreviewGate.Host.UNKNOWN)
            assertEquals(PreviewGate.Status.PARK_REQUIRED, updates.last().status())
            assertTrue(updates.last().turns().isEmpty())
            assertTrue(updates.last().preview().isEmpty())
            renderAgainstSyntheticRaster(route, tmp)
            val actual = File(tmp, "reykjavik.mbtiles")
            registry.context.assets.open("routing_fixture/reykjavik.mbtiles").use { input ->
                actual.outputStream().use { output -> input.copyTo(output) }
            }
            renderAgainstRealStreets(route, actual)
        } finally {
            tmp.deleteRecursively()
        }
    }

    /**
     * Exercise the production SQLite and Canvas path with real route geometry.
     * Solid raster tiles are deliberate test fixtures, not a real street map.
     */
    private fun renderAgainstSyntheticRaster(route: List<PreviewGate.Point>, root: File) {
        val bounds = RectF(12f, 16f, 492f, 336f)
        val camera = checkNotNull(OfflineMapCamera.fit(route, 12.0, 16.0, 492.0, 336.0, 24.0, 10, 16))
        val tiles = camera.tiles()
        assertTrue(tiles.size in 2..32)
        val file = File(root, "preview-fixture.mbtiles")
        val background = Color.rgb(32, 90, 41)
        val line = Color.rgb(125, 232, 247)
        val image = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
        val blob = try {
            image.eraseColor(background)
            ByteArrayOutputStream().use {
                assertTrue(image.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
        } finally { image.recycle() }
        val drop = tiles.first()
        fun populate(includeFirst: Boolean) {
            SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
                if (!includeFirst) {
                    db.execSQL("CREATE TABLE metadata(name TEXT, value TEXT)")
                    db.execSQL("CREATE TABLE tiles(zoom_level INTEGER, tile_column INTEGER, tile_row INTEGER, tile_data BLOB)")
                    db.execSQL("INSERT INTO metadata VALUES('format','png'),('attribution','Synthetic CI fixture, no street imagery')")
                }
                val entries = if (includeFirst) listOf(drop) else tiles.drop(1)
                for (tile in entries) {
                    // Independent MBTiles TMS row, deliberately not the app address helper.
                    val tms = (1 shl tile.zoom()) - 1 - tile.y()
                    db.execSQL("INSERT INTO tiles VALUES(?,?,?,?)", arrayOf<Any>(tile.zoom(), tile.x(), tms, blob))
                }
            }
        }
        populate(false)
        assertNull("Partial coverage must not be presented as a map", OfflineMapFrame.prepare(file, route, bounds, 10, 16))
        populate(true)
        val raster = Bitmap.createBitmap(512, 352, Bitmap.Config.ARGB_8888)
        try {
            raster.eraseColor(Color.BLACK)
            checkNotNull(OfflineMapFrame.prepare(file, route, bounds, 10, 16)).use { frame ->
                assertEquals("Synthetic CI fixture, no street imagery", frame.attribution)
                frame.draw(Canvas(raster), Paint().apply {
                    color = line
                    style = Paint.Style.STROKE
                    strokeWidth = 8f
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                })
            }
            assertEquals(Color.BLACK, raster.getPixel(7, 10))
            // Padding keeps route pixels clear of the inner corner.
            assertEquals(background, raster.getPixel(18, 22))
            val projected = checkNotNull(camera.point(route[route.size / 2]))
            assertEquals(line, raster.getPixel(projected.x().toInt(), projected.y().toInt()))
        } finally { raster.recycle() }
    }

    private fun renderAgainstRealStreets(route: List<PreviewGate.Point>, pack: File) {
        val bounds = RectF(12f, 16f, 492f, 336f)
        val frame = checkNotNull(OfflineMapFrame.prepare(pack, route, bounds, 13, 15))
        val image = Bitmap.createBitmap(512, 352, Bitmap.Config.ARGB_8888)
        val trail = Color.rgb(125, 232, 247)
        try {
            frame.use {
                assertEquals("© OpenStreetMap contributors", it.attribution)
                it.draw(Canvas(image), Paint().apply {
                    color = trail
                    style = Paint.Style.STROKE
                    strokeWidth = 6f
                })
            }
            val pixelColors = IntArray(512 * 352)
            image.getPixels(pixelColors, 0, 512, 0, 0, 512, 352)
            assertTrue("No calculated route pixels on the real map", pixelColors.count { it == trail } > 100)
            val primary = Color.rgb(226, 198, 134)
            val secondary = Color.rgb(133, 151, 158)
            assertTrue("No rendered public street pixels", pixelColors.count { it == primary || it == secondary } > 80)
        } finally { image.recycle() }
    }

    @Test
    fun verifiesPackAndRefusesChangedFilesOrUnlistedSegments() {
        val registry = InstrumentationRegistry.getInstrumentation()
        assertNull("Ordinary DEV APK cannot open an unprovisioned route", OfflinePreviewPack.open(registry.targetContext))
        val root = kotlin.io.path.createTempDirectory(registry.targetContext.cacheDir.toPath(), "road_verify_").toFile()
        try {
            val names = listOf("profiles/car-fast.brf", "profiles/lookups.dat", "segments/W25_N60.rd5", "reykjavik.mbtiles")
            for (relative in names) {
                val target = File(root, if (relative.endsWith(".mbtiles")) "preview.mbtiles" else relative)
                target.parentFile?.mkdirs()
                registry.context.assets.open("routing_fixture/" + relative).use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
            }
            fun sha(relative: String): String =
                MessageDigest.getInstance("SHA-256").digest(File(root, relative).readBytes())
                    .joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) }
            val spec = JSONObject().put("schema", 1).put("minZoom", 13).put("maxZoom", 15)
                .put("rasterSha256", sha("preview.mbtiles")).put("profileSha256", sha("profiles/car-fast.brf"))
                .put("lookupsSha256", sha("profiles/lookups.dat")).put("catalogRevision", 1L)
                .put("segments", JSONObject().put("W25_N60.rd5", sha("segments/W25_N60.rd5")))
                .put("destination", JSONObject().put("id", "public-ci-destination").put("label", "Destinazione di prova")
                    .put("latitude", to.lat()).put("longitude", to.lon()))
            val pinned = spec.toString().toByteArray(Charsets.UTF_8)
            val snapshot = OfflinePreviewPack.verifyOrThrow(root) { pinned.inputStream() }
            assertTrue(snapshot.alternatives.isEmpty())
            val alternatePlace = JSONObject().put("id", "public-ci-second").put("label", "Altra destinazione di prova")
                .put("latitude", from.lat()).put("longitude", from.lon())
            val expanded = JSONObject(spec.toString())
                .put("previewBounds", JSONArray(listOf(-22.1, 64.0, -21.7, 64.3)))
                .put("alternatives", JSONArray().put(alternatePlace))
            fun verifyCatalog() = OfflinePreviewPack.verify(root) { expanded.toString().byteInputStream() }
            val expandedSnapshot = checkNotNull(verifyCatalog())
            assertEquals("public-ci-second", expandedSnapshot.alternatives.single().id())
            alternatePlace.put("id", snapshot.destination.id())
            assertNull("Duplicate destination id", verifyCatalog())
            alternatePlace.put("id", "public-ci-second").put("longitude", -20.5)
            assertNull("Destination outside the mapped area", verifyCatalog())
            val installed = File(root, "installed-packs")
            val missing = OfflinePreviewPack.provision(installed, pinned) { relative ->
                if (relative == "preview.mbtiles") throw java.io.FileNotFoundException()
                File(root, relative).inputStream()
            }
            assertNull(missing)
            assertTrue(installed.list().orEmpty().isEmpty())
            val staged = checkNotNull(OfflinePreviewPack.provision(installed, pinned) { File(root, it).inputStream() })
            assertEquals(snapshot.destination, staged.destination)
            assertTrue(staged.raster.isFile)
            val reused = checkNotNull(OfflinePreviewPack.provision(installed, pinned) {
                error("Immutable verified pack must not be recopied")
            })
            assertEquals(staged.root, reused.root)
            val archiveNames = listOf("preview.mbtiles", "profiles/car-fast.brf", "profiles/lookups.dat", "segments/W25_N60.rd5")
            fun archive(name: String, badName: String? = null, badDigest: Boolean = false): File =
                File(root, name).also { out ->
                    ZipOutputStream(out.outputStream()).use { zip ->
                        for (path in archiveNames) {
                            zip.putNextEntry(ZipEntry(if (badName != null && path == "preview.mbtiles") badName else path))
                            if (badDigest && path == "preview.mbtiles") zip.write(byteArrayOf(1, 2, 3))
                            else File(root, path).inputStream().use { it.copyTo(zip) }
                            zip.closeEntry()
                        }
                    }
                }
            val externalRoot = File(root, "independent-import")
            assertNull(OfflinePreviewPack.provisionArchive(externalRoot, pinned,
                archive("invalid-name.zip", "../preview.mbtiles")))
            assertNull(OfflinePreviewPack.provisionArchive(externalRoot, pinned,
                archive("manifest-instead-of-raster.zip", "road-preview-manifest.json")))
            assertNull(OfflinePreviewPack.provisionArchive(externalRoot, pinned,
                archive("invalid-digest.zip", badDigest = true)))
            assertTrue(externalRoot.list().orEmpty().isEmpty())
            val splitPack = checkNotNull(OfflinePreviewPack.provisionArchive(externalRoot, pinned, archive("valid-split.zip")))
            assertNull("A cached pack must not make a modified archive pass",
                OfflinePreviewPack.provisionArchive(externalRoot, pinned,
                    archive("invalid-after-install.zip", badDigest = true)))
            val repeat = checkNotNull(OfflinePreviewPack.provisionArchive(externalRoot, pinned,
                File(root, "valid-split.zip")))
            assertEquals(splitPack.root, repeat.root)
            assertEquals(listOf(splitPack.root.name), externalRoot.list()?.toList())
            assertEquals(snapshot.destination, splitPack.destination)
            assertEquals(sha("preview.mbtiles"), MessageDigest.getInstance("SHA-256")
                .digest(splitPack.raster.readBytes()).joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) })
            assertEquals(root.canonicalFile, snapshot.root)
            assertEquals(to, snapshot.destination.point())
            val catalog = LocalDestinations(snapshot.revision, listOf(snapshot.destination))
            assertEquals(listOf(snapshot.destination), catalog.find("DESTINAZIÓNE\u00A0DI", 1).places())
            assertEquals("preview.mbtiles", snapshot.raster.name)
            // The official library's test host is not Android Auto projection or DHU.
            var hostFailure: Throwable? = null
            registry.runOnMainSync {
                hostFailure = runCatching {
                    val car = TestCarContext.createCarContext(registry.targetContext)
                    val manager = car.getCarService(TestAppManager::class.java)
                    val screen = OfflineMapPreviewScreen(car, snapshot)
                    val lifecycle = screen.lifecycle as LifecycleRegistry
                    lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
                    try {
                        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
                        assertNotNull("Preview must register a surface callback", manager.surfaceCallback)
                        val template = screen.onGetTemplate() as MapWithContentTemplate
                        val pane = template.contentTemplate as PaneTemplate
                        assertEquals("Destinazione di prova", pane.pane.rows.single().title.toString())
                        assertEquals(listOf("Posizione", "Percorso"), pane.pane.actions.map { it.title.toString() })
                        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                        assertNull("The surface callback must be detached on stop", manager.surfaceCallback)
                    } finally {
                        lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
                    }
                }.exceptionOrNull()
            }
            hostFailure?.let { throw AssertionError("AndroidX test host preview contract failed", it) }
            verifyDestinationSelector(expandedSnapshot)
            val extra = File(root, "segments/X")
            extra.writeText("not listed")
            assertNull(OfflinePreviewPack.verify(root) { pinned.inputStream() })
            assertTrue(extra.delete())
            // Read the same pinned manifest after a file changes. Do not recalculate its hash.
            File(root, "profiles/car-fast.brf").appendText("\n")
            assertNull(OfflinePreviewPack.verify(root) { pinned.inputStream() })
        } finally { root.deleteRecursively() }
    }

    @Test
    fun rejectsInvalidOrAmbiguousHintsWithoutCreatingTurns() {
        val safe = RoadRoutePreview.readHints(JSONArray("[[1,5,0],[2,999,0],[4,14,-3],[7,100,0]]"), 8)
        assertEquals(listOf(RoadRoutePreview.Hint(1, RoadRoutePreview.Turn.RIGHT),
            RoadRoutePreview.Hint(4, RoadRoutePreview.Turn.ROUNDABOUT, 3)), safe)
        assertTrue(RoadRoutePreview.readHints(JSONArray("[[9,5,0]]"), 8).isEmpty())
        assertTrue(RoadRoutePreview.readHints(JSONArray("[[1,2,0],[1,5,0]]"), 8).isEmpty())
        assertTrue(RoadRoutePreview.readHints(JSONArray("[[4,5,0],[2,2,0]]"), 8).isEmpty())
        assertTrue(RoadRoutePreview.readHints(JSONArray("[[1,13,0]]"), 8).isEmpty())
        assertTrue(RoadRoutePreview.readHints(JSONArray("[[1.2,2,0]]"), 8).isEmpty())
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
    private fun verifyDestinationSelector(pack: OfflinePreviewPack) {
        val registry = InstrumentationRegistry.getInstrumentation()
        lateinit var screen: OfflineMapPreviewScreen
        lateinit var lifecycle: LifecycleRegistry
        registry.runOnMainSync {
            val car = TestCarContext.createCarContext(registry.targetContext)
            screen = OfflineMapPreviewScreen(car, pack)
            val manager = car.getCarService(TestScreenManager::class.java)
            manager.push(screen)
            assertTrue(manager.top === screen)
            lifecycle = screen.lifecycle as LifecycleRegistry
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED))
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START)
        }
        try {
            fun content() = (screen.onGetTemplate() as MapWithContentTemplate).contentTemplate
            fun dispatchViewClick(delegate: () -> OnClickDelegate?) {
                val delivered = CountDownLatch(1)
                val success = AtomicBoolean(false)
                registry.runOnMainSync {
                    checkNotNull(delegate()).sendClick(object : OnDoneCallback {
                        override fun onSuccess(response: Bundleable?) {
                            success.set(true)
                            delivered.countDown()
                        }
                        override fun onFailure(response: Bundleable) {
                            delivered.countDown()
                        }
                    })
                }
                assertTrue("Fake AndroidX host callback failed", delivered.await(5, TimeUnit.SECONDS) && success.get())
            }
            dispatchViewClick {
                (content() as PaneTemplate).pane.actions.single { it.title.toString() == "Percorso" }.onClickDelegate
            }
            dispatchViewClick {
                val rows = checkNotNull((content() as ListTemplate).singleList).items.map { it as Row }
                assertEquals(listOf("Destinazione di prova", "Altra destinazione di prova", "Torna all’anteprima"),
                    rows.map { it.title.toString() })
                rows[1].onClickDelegate
            }
            registry.runOnMainSync {
                val panel = (content() as PaneTemplate).pane
                assertEquals("Altra destinazione di prova", panel.rows.single().title.toString())
                assertTrue(panel.rows.single().texts.first().toString().contains("posizione da fermo"))
                assertEquals(listOf("Posizione", "Percorso"), panel.actions.map { it.title.toString() })
            }
        } finally {
            registry.runOnMainSync {
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
                lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
            }
        }
    }

}
