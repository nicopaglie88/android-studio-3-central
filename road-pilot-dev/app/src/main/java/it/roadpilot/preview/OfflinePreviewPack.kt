package it.roadpilot.preview

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Load an app-build-pinned public map bundle, never a manifest supplied by a file picker. */
internal data class OfflinePreviewPack private constructor(
    val root: File,
    val raster: File,
    val minZoom: Int,
    val maxZoom: Int,
    val revision: Long,
    val destination: LocalDestinations.Place,
    val alternatives: List<LocalDestinations.Place>
) {
    companion object {
        private const val SINGLE_ROUTE_SEGMENT_CAP = 205_000_000L
        private const val SEGMENTS_TOTAL_CAP = 240_000_000L
        internal const val PACK_TOTAL_CAP = 313_000_000L
        private val hex = Regex("[a-f0-9]{64}")
        private val tileName = Regex("[EW][0-9]{1,3}_[NS][0-9]{1,2}\\.rd5")

        internal fun hasBundledManifest(context: Context): Boolean = runCatching {
            readManifest { context.assets.open("road-preview-manifest.json") }
        }.isSuccess

        /** Performs disk I/O. Call off the main thread. A missing pack is normal for unprovisioned DEV. */
        fun open(context: Context): OfflinePreviewPack? = runCatching {
            val manifest = readManifest { context.assets.open("road-preview-manifest.json") }
            verify(File(context.noBackupFilesDir, "verified-road-preview")) { manifest.inputStream() }
                ?: provision(File(context.noBackupFilesDir, "road-preview-packs"), manifest) {
                    context.assets.open("road-preview-data/" + it)
                }
        }.getOrNull()

        /**
         * Verify a separately supplied public offline map against the trust manifest
         * bundled in this signed APK. The archive cannot supply or override trust.
         * Call off the main thread, with a staged local file. No network here.
         */
        internal fun importArchive(context: Context, archive: File): OfflinePreviewPack? = runCatching {
            val trusted = readManifest { context.assets.open("road-preview-manifest.json") }
            provisionArchive(File(context.noBackupFilesDir, "road-preview-packs"), trusted, archive)
        }.getOrNull()

        internal fun provisionArchive(base: File, trusted: ByteArray, archive: File): OfflinePreviewPack? = runCatching {
            val sealed = readManifest { trusted.inputStream() }
            val spec = JSONObject(String(sealed, Charsets.UTF_8))
            require(spec.getInt("schema") == 1)
            val segments = spec.getJSONObject("segments").keys().asSequence().toSet()
            require(segments.size in 1..4 && segments.all { tileName.matches(it) })
            val required = setOf("preview.mbtiles", "profiles/car-fast.brf", "profiles/lookups.dat") +
                segments.map { "segments/$it" }
            require(archive.isFile && archive.length() in 1..PACK_TOTAL_CAP)
            ZipFile(archive).use { zip ->
                require(zip.size() == required.size)
                val entries = zip.entries().asSequence().toList()
                require(entries.all { !it.isDirectory && it.size in 1..PACK_TOTAL_CAP })
                require(entries.map { it.name }.toSet() == required)
                // Never extract names directly. provision() writes only signed,
                // bounded, expected names to a fresh app-private staging directory.
                provision(base, sealed, verifyIncoming = true) { name -> zip.getInputStream(requireNotNull(zip.getEntry(name))) }
            }
        }.getOrNull()

        /**
         * Stage only allowlisted bytes pinned by the manifest from the signed app.
         * Publish an immutable version dir only after each checksum has matched.
         */
        @Synchronized
        internal fun provision(
            base: File,
            manifest: ByteArray,
            verifyIncoming: Boolean = false,
            source: (String) -> InputStream
        ): OfflinePreviewPack? =
            runCatching {
                val sealed = readManifest { manifest.inputStream() }
                val spec = JSONObject(String(sealed, Charsets.UTF_8))
                require(spec.getInt("schema") == 1)
                val names = spec.getJSONObject("segments").keys().asSequence().toSet()
                require(names.size in 1..4 && names.all { tileName.matches(it) })
                val limits = linkedMapOf(
                    "preview.mbtiles" to 64_000_000L,
                    "profiles/car-fast.brf" to 1_000_000L,
                    "profiles/lookups.dat" to 8_000_000L
                )
                for (name in names) limits["segments/$name"] = SINGLE_ROUTE_SEGMENT_CAP
                require(base.isDirectory || base.mkdirs())
                val parent = base.canonicalFile
                val version = hexDigest(MessageDigest.getInstance("SHA-256").digest(sealed))
                val published = File(parent, version)
                val trusted = { sealed.inputStream() }
                if (!verifyIncoming && published.exists()) return@runCatching verify(published, trusted)
                val stage = Files.createTempDirectory(parent.toPath(), "stage_").toFile()
                try {
                    var total = 0L
                    var segmentBytes = 0L
                    for ((relative, limit) in limits) {
                        val target = File(stage, relative)
                        require(target.parentFile?.let { it.isDirectory || it.mkdirs() } == true)
                        source(relative).use { input ->
                            target.outputStream().use { output ->
                                val buffer = ByteArray(32_768)
                                var count = 0L
                                while (true) {
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    require(n > 0)
                                    count += n
                                    total += n
                                    if (relative.startsWith("segments/")) segmentBytes += n
                                    require(count <= limit && total <= PACK_TOTAL_CAP && segmentBytes <= SEGMENTS_TOTAL_CAP)
                                    output.write(buffer, 0, n)
                                }
                            }
                        }
                    }
                    val checked = verifyOrThrow(stage, trusted)
                    // An explicit import validates the selected bytes even when
                    // the very same map version was already provisioned earlier.
                    if (published.exists()) return@runCatching verify(published, trusted)
                    Files.move(stage.toPath(), published.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    OfflinePreviewPack(published, File(published, checked.raster.name), checked.minZoom,
                        checked.maxZoom, checked.revision, checked.destination, checked.alternatives)
                } finally {
                    if (stage.exists()) stage.deleteRecursively()
                }
            }.getOrNull()

        // Test the production verifier with a separate root/manifest; the runtime
        // entry point above never accepts an external manifest or directory.
        internal fun verify(packRoot: File, manifest: () -> java.io.InputStream): OfflinePreviewPack? =
            runCatching { verifyOrThrow(packRoot, manifest) }.getOrNull()

        internal fun verifyOrThrow(packRoot: File, manifest: () -> java.io.InputStream): OfflinePreviewPack {
            val root = packRoot.canonicalFile
            val spec = JSONObject(String(readManifest(manifest), Charsets.UTF_8))
            require(spec.getInt("schema") == 1) { "invalid manifest schema" }
            val lo = spec.getInt("minZoom")
            val hi = spec.getInt("maxZoom")
            require(lo in 0..20 && hi in lo..20) { "invalid zoom range" }
            val raster = verified(root, "preview.mbtiles", spec.getString("rasterSha256"), 64_000_000L)
            verified(root, "profiles/car-fast.brf", spec.getString("profileSha256"), 1_000_000L)
            verified(root, "profiles/lookups.dat", spec.getString("lookupsSha256"), 8_000_000L)
            val segments = spec.getJSONObject("segments")
            val names = segments.keys().asSequence().toSet()
            require(names.size in 1..4 && names.all { tileName.matches(it) }) { "invalid segment manifest entries" }
            val found = File(root, "segments").list()?.toSet().orEmpty()
            require(found == names) { "segment directory and manifest do not match" }
            var remaining = SEGMENTS_TOTAL_CAP
            for (name in names) {
                val segment = verified(root, "segments/$name", segments.getString(name), minOf(remaining, SINGLE_ROUTE_SEGMENT_CAP))
                remaining -= segment.length()
            }
            val revision = spec.getLong("catalogRevision")
            fun place(d: JSONObject): LocalDestinations.Place {
                val point = PreviewGate.Point(d.getDouble("latitude"), d.getDouble("longitude"))
                require(PreviewGate.segment(point) in names) { "destination has no declared segment" }
                return LocalDestinations.Place(d.getString("id"), d.getString("label"), point)
            }
            val destination = place(spec.getJSONObject("destination"))
            val alternatives = if (spec.has("alternatives")) {
                val extra = spec.getJSONArray("alternatives")
                require(extra.length() in 1..2)
                val bounds = spec.getJSONArray("previewBounds")
                require(bounds.length() == 4)
                val west = bounds.getDouble(0)
                val south = bounds.getDouble(1)
                val east = bounds.getDouble(2)
                val north = bounds.getDouble(3)
                require(west in -180.0..180.0 && east in -180.0..180.0 &&
                    south in -85.0..85.0 && north in -85.0..85.0 &&
                    east > west && north > south && east - west <= 1.0 && north - south <= 1.0)
                List(extra.length()) { place(extra.getJSONObject(it)) }.also { options ->
                    require((listOf(destination) + options).all {
                        it.point().lon() in west..east && it.point().lat() in south..north
                    })
                }
            } else emptyList()
            LocalDestinations(revision, listOf(destination) + alternatives)
            return OfflinePreviewPack(root, raster, lo, hi, revision, destination, alternatives)
        }

        private fun readManifest(open: () -> InputStream): ByteArray = open().use { input ->
            val window = ByteArray(32_769)
            var n = 0
            while (n < window.size) {
                val read = input.read(window, n, window.size - n)
                if (read < 0) break
                require(read > 0)
                n += read
            }
            require(n in 1 until window.size) { "invalid manifest length" }
            window.copyOf(n)
        }

        private fun hexDigest(bytes: ByteArray): String =
            bytes.joinToString("") { "%02x".format(java.util.Locale.ROOT, it.toInt() and 255) }

        private fun verified(root: File, path: String, hash: String, max: Long): File {
            require(hex.matches(hash))
            val file = File(root, path).canonicalFile
            require(file.path == File(root, path).absolutePath) { "noncanonical bundle component" }
            require(file.isFile && file.length() in 1..max) { "missing or oversized bundle component: ${file.name}" }
            val md = MessageDigest.getInstance("SHA-256")
            file.inputStream().buffered().use { input ->
                val buffer = ByteArray(32_768)
                var total = 0L
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    total += n
                    require(total <= max)
                    md.update(buffer, 0, n)
                }
            }
            val got = hexDigest(md.digest())
            require(got == hash) { "bundle component hash mismatch: ${file.name}" }
            return file
        }
    }
}
