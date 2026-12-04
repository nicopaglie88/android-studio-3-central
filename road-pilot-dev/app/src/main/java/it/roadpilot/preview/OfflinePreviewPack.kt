package it.roadpilot.preview

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Load an app-build-pinned public map bundle, never a manifest supplied by a file picker. */
internal data class OfflinePreviewPack private constructor(
    val root: File,
    val raster: File,
    val minZoom: Int,
    val maxZoom: Int,
    val revision: Long,
    val destination: LocalDestinations.Place
) {
    companion object {
        private val hex = Regex("[a-f0-9]{64}")
        private val tileName = Regex("[EW][0-9]{1,3}_[NS][0-9]{1,2}\\.rd5")

        /** Performs disk I/O. Call off the main thread. A missing pack is normal for unprovisioned DEV. */
        fun open(context: Context): OfflinePreviewPack? = runCatching {
            val manifest = readManifest { context.assets.open("road-preview-manifest.json") }
            verify(File(context.noBackupFilesDir, "verified-road-preview")) { manifest.inputStream() }
                ?: provision(File(context.noBackupFilesDir, "road-preview-packs"), manifest) {
                    context.assets.open("road-preview-data/" + it)
                }
        }.getOrNull()

        /**
         * Stage only allowlisted bytes from the same signed APK as its manifest,
         * never downloads or file-picker data. Publish an immutable version dir
         * only after every checksum and the destination have been validated.
         */
        @Synchronized
        internal fun provision(base: File, manifest: ByteArray, source: (String) -> InputStream): OfflinePreviewPack? =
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
                for (name in names) limits["segments/$name"] = 120_000_000L
                require(base.isDirectory || base.mkdirs())
                val parent = base.canonicalFile
                val version = hexDigest(MessageDigest.getInstance("SHA-256").digest(sealed))
                val published = File(parent, version)
                val trusted = { sealed.inputStream() }
                if (published.exists()) return@runCatching verify(published, trusted)
                val stage = Files.createTempDirectory(parent.toPath(), "stage_").toFile()
                try {
                    var total = 0L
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
                                    require(count <= limit && total <= 313_000_000L)
                                    output.write(buffer, 0, n)
                                }
                            }
                        }
                    }
                    val checked = verifyOrThrow(stage, trusted)
                    Files.move(stage.toPath(), published.toPath(), StandardCopyOption.ATOMIC_MOVE)
                    OfflinePreviewPack(published, File(published, checked.raster.name), checked.minZoom,
                        checked.maxZoom, checked.revision, checked.destination)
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
            var remaining = 240_000_000L
            for (name in names) {
                val segment = verified(root, "segments/$name", segments.getString(name), minOf(remaining, 120_000_000L))
                remaining -= segment.length()
            }
            val revision = spec.getLong("catalogRevision")
            val d = spec.getJSONObject("destination")
            val point = PreviewGate.Point(d.getDouble("latitude"), d.getDouble("longitude"))
            require(PreviewGate.segment(point) in names) { "destination has no declared segment" }
            val destination = LocalDestinations.Place(d.getString("id"), d.getString("label"), point)
            LocalDestinations(revision, listOf(destination)) // Validates the catalog contract.
            return OfflinePreviewPack(root, raster, lo, hi, revision, destination)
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
