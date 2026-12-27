package it.roadpilot.preview

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File

/**
 * Read-only raster MBTiles 1.3 store. Only call with a verified, licensed
 * app-private pack. Not wired to the car surface before real map data is verified.
 * All I/O and bitmap decoding must stay off the UI thread.
 */
internal class OfflineBasemapStore private constructor(
    private val database: SQLiteDatabase,
    val attribution: String
) : AutoCloseable {
    fun tile(z: Int, x: Int, y: Int): Bitmap? {
        val key = OfflineTileAddress.xyz(z, x, y) ?: return null
        val bytes = database.rawQuery(OfflineTileAddress.QUERY, key.arguments()).use { row ->
            if (!row.moveToFirst() || row.isNull(0)) return null
            val blob = row.getBlob(0)
            if (row.moveToNext()) return null
            blob
        }
        val head = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, head)
        if (head.outWidth !in setOf(256, 512) || head.outWidth != head.outHeight ||
            head.outMimeType !in setOf("image/png", "image/jpeg")) return null
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    override fun close() { database.close() }

    companion object {
        fun open(pack: File): OfflineBasemapStore? {
            if (!pack.isFile || pack.extension != "mbtiles" || !pack.canRead()) return null
            val db = try { SQLiteDatabase.openDatabase(pack.path, null, SQLiteDatabase.OPEN_READONLY) }
                catch (_: android.database.sqlite.SQLiteException) { return null }
            val result = try {
                val format = metadata(db, "format")
                // Attribution remains on the view that consumes this object. Never claim blank tiles are a map.
                val attribution = metadata(db, "attribution")?.trim()
                if (format !in setOf("png", "jpg", "jpeg") || attribution.isNullOrBlank() ||
                    attribution.length > 2000) null
                else OfflineBasemapStore(db, attribution)
            } catch (_: android.database.sqlite.SQLiteException) { null }
            if (result == null) db.close()
            return result
        }
        private fun metadata(db: SQLiteDatabase, field: String): String? =
            db.rawQuery("SELECT value FROM metadata WHERE name=? AND length(value)<=2000 LIMIT 2", arrayOf(field)).use {
                if (!it.moveToFirst() || it.isNull(0)) return null
                val value = it.getString(0)
                if (it.moveToNext()) null else value
            }
    }
}
