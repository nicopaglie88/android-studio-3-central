package it.roadpilot.car

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import it.roadpilot.preview.OfflineMapFrame
import it.roadpilot.preview.PreviewCoordinator
import it.roadpilot.preview.PreviewGate
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Parked preview only, not active guidance. The screen owner supplies a verified
 * app-private pack and keeps the attribution and unavailable state readable.
 * Call on the car main thread. The UI never opens SQLite or decodes tile images.
 */
internal class OfflinePreviewSurface(
    private val appManager: AppManager,
    private val verifiedPack: File,
    private val minZoom: Int,
    private val maxZoom: Int
) : SurfaceCallback {
    private val main = Handler(Looper.getMainLooper())
    private var worker: ThreadPoolExecutor? = null
    private var surface: Surface? = null
    private var surfaceBounds: Rect? = null
    private var area: Rect? = null
    private var route = emptyList<PreviewGate.Point>()
    private var frame: OfflineMapFrame? = null
    private var renderVersion = 0L
    private var registered = false
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(125, 232, 247)
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 21f
        setShadowLayer(3f, 0f, 0f, Color.BLACK)
    }

    fun attach() {
        if (registered) return
        val executor = ThreadPoolExecutor(1, 1, 15, TimeUnit.SECONDS, LinkedBlockingQueue<Runnable>(1))
        executor.allowCoreThreadTimeOut(true)
        worker = executor
        registered = true
        try {
            appManager.setSurfaceCallback(this)
        } catch (e: RuntimeException) {
            clear()
            throw e
        }
    }

    fun detach() {
        if (!registered) return
        try { appManager.setSurfaceCallback(null) }
        finally { clear() }
    }

    private fun clear() {
        registered = false
        worker?.shutdownNow()
        worker = null
        invalidateFrame()
        route = emptyList()
        area = null
        surfaceBounds = null
        replace(null)
    }

    fun accept(update: PreviewCoordinator.Update) {
        route = if (registered && update.status() == PreviewGate.Status.PREVIEW) update.preview().toList() else emptyList()
        repaint()
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val next = surfaceContainer.surface
        if (!registered) { next?.release(); return }
        if (surface !== next) {
            area = null
            replace(next)
        }
        surfaceBounds = Rect(0, 0, surfaceContainer.width, surfaceContainer.height).takeUnless { it.isEmpty }
        repaint()
    }

    override fun onVisibleAreaChanged(visibleArea: Rect) {
        if (!registered) return
        val bounds = Rect(visibleArea).takeUnless { it.isEmpty }
        if (area == bounds) return
        area = bounds
        repaint()
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        if (surface === surfaceContainer.surface) {
            replace(null)
            area = null
            surfaceBounds = null
            invalidateFrame()
        }
    }

    private fun replace(next: Surface?) {
        if (surface === next) return
        val old = surface
        surface = next
        old?.release()
    }

    private fun invalidateFrame() {
        ++renderVersion
        worker?.queue?.clear()
        frame?.close()
        frame = null
    }

    private fun repaint() {
        invalidateFrame()
        draw()
        val target = surface ?: return
        val bounds = surfaceBounds?.let(::Rect) ?: return
        val safe = area?.let(::Rect) ?: return
        if (!registered || !safe.intersect(bounds) || route.isEmpty()) return
        val revision = renderVersion
        val points = route
        worker?.execute {
            val prepared = try {
                OfflineMapFrame.prepare(verifiedPack, points, RectF(safe), minZoom, maxZoom)
            } catch (_: RuntimeException) { null } ?: return@execute
            val posted = main.post {
                if (!registered || target !== surface || renderVersion != revision) prepared.close()
                else {
                    frame?.close()
                    frame = prepared
                    draw()
                }
            }
            if (!posted) prepared.close()
        }
    }

    private fun draw() {
        val target = surface ?: return
        if (!registered || !target.isValid) return
        val canvas = try { target.lockCanvas(null) } catch (_: RuntimeException) { return }
        try {
            canvas.drawColor(Color.rgb(20, 24, 27))
            val safe = area?.let(::Rect) ?: return
            if (!safe.intersect(0, 0, canvas.width, canvas.height)) return
            val current = frame
            val caption = current?.attribution ?: if (route.isEmpty()) "Anteprima offline" else "Mappa offline non disponibile"
            // Do not display a map when its required attribution would be clipped.
            if (safe.height() >= 38 && label.measureText(caption) <= safe.width() - 24) {
                current?.draw(canvas, stroke)
                canvas.drawText(caption, safe.left + 12f, safe.bottom - 10f, label)
            }
        } finally {
            try { target.unlockCanvasAndPost(canvas) } catch (_: RuntimeException) { /* Host surface ended. */ }
        }
    }
}
