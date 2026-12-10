package it.roadpilot.preview

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import java.io.File

/**
 * Raster and route commands for a single verified preview frame. Preparation is
 * done off the host UI thread. The drawing owner closes frames on the same thread
 * that draws them, after replacing/invalidating the supplied geometry.
 * No frame is returned if even one needed tile is missing; do not present partial coverage as complete.
 */
internal class OfflineMapFrame private constructor(
    private val bounds: RectF,
    private val map: List<Pair<RectF,Bitmap>>,
    private val overlay: Path,
    val attribution: String
) : AutoCloseable {
    private var closed = false

    fun draw(canvas: Canvas, roadPaint: Paint) {
        check(!closed)
        canvas.save()
        try {
            canvas.clipRect(bounds)
            val filter = Paint(Paint.FILTER_BITMAP_FLAG)
            map.forEach { (rect, pixels) -> canvas.drawBitmap(pixels, null, rect, filter) }
            canvas.drawPath(overlay, roadPaint)
        } finally { canvas.restore() }
    }

    override fun close() {
        if (closed) return
        closed = true
        map.forEach { (_, pixels) -> pixels.recycle() }
    }

    companion object {
        /**
         * verifiedPack is an app-private, licensed MBTiles package already verified
         * by its provider manifest during import. It is never downloaded here.
         */
        fun prepare(
            verifiedPack: File, route: List<PreviewGate.Point>, bounds: RectF, minZoom: Int, maxZoom: Int
        ): OfflineMapFrame? {
            val pos = OfflineMapCamera.fit(route, bounds.left.toDouble(), bounds.top.toDouble(),
                bounds.right.toDouble(), bounds.bottom.toDouble(), 24.0, minZoom, maxZoom) ?: return null
            val store = OfflineBasemapStore.open(verifiedPack) ?: return null
            val tiles = mutableListOf<Pair<RectF, Bitmap>>()
            var retained = false
            try {
                for (tile in pos.tiles()) {
                    val image = store.tile(tile.zoom(), tile.x(), tile.y()) ?: return null
                    tiles += RectF(tile.left().toFloat(), tile.top().toFloat(),
                        tile.right().toFloat(), tile.bottom().toFloat()) to image
                }
                if (tiles.isEmpty()) return null
                val overlay = Path()
                route.forEachIndexed { index, coordinate ->
                    val p = pos.point(coordinate) ?: return null
                    if (index == 0) overlay.moveTo(p.x().toFloat(), p.y().toFloat())
                    else overlay.lineTo(p.x().toFloat(), p.y().toFloat())
                }
                val result = OfflineMapFrame(RectF(bounds), tiles.toList(), overlay, store.attribution)
                retained = true
                return result
            } catch (_: android.database.sqlite.SQLiteException) {
                return null
            } finally {
                store.close()
                if (!retained) tiles.forEach { (_, pixels) -> pixels.recycle() }
            }
        }
    }
}
