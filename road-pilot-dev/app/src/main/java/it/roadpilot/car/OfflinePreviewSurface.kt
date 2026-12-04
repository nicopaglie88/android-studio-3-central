package it.roadpilot.car

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.view.Surface
import androidx.car.app.AppManager
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import it.roadpilot.preview.PreviewCoordinator
import it.roadpilot.preview.PreviewGate
import it.roadpilot.preview.PreviewViewport

/** Not mounted in the diagnostic host. Local preview shape only; the mounting screen must label the missing basemap. */
internal class OfflinePreviewSurface(private val appManager: AppManager) : SurfaceCallback {
    private var surface: Surface? = null
    private var area: Rect? = null
    private var route = emptyList<PreviewGate.Point>()
    private var registered = false
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(125, 232, 247)
        strokeWidth = 6f
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    fun attach() {
        if (registered) return
        registered = true
        try { appManager.setSurfaceCallback(this) }
        catch (e: RuntimeException) { registered = false; replace(null); throw e }
    }

    fun detach() {
        route = emptyList()
        if (!registered) return
        registered = false
        try { appManager.setSurfaceCallback(null) }
        finally { replace(null); area = null }
    }

    fun accept(update: PreviewCoordinator.Update) {
        route = if (registered && update.status() == PreviewGate.Status.PREVIEW) update.preview().toList() else emptyList()
        draw()
    }

    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        val next = surfaceContainer.surface
        if (!registered) { next?.release(); return }
        if (surface !== next) {
            area = null
            replace(next)
        }
        draw()
    }
    override fun onVisibleAreaChanged(visibleArea: Rect) {
        if (!registered) return
        area = Rect(visibleArea).takeUnless { it.isEmpty }
        draw()
    }
    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        if (surface === surfaceContainer.surface) {
            replace(null)
            area = null
        }
    }

    private fun replace(next: Surface?) {
        if (surface === next) return
        val old = surface
        surface = next
        old?.release()
    }

    private fun draw() {
        val target = surface ?: return
        if (!registered || !target.isValid) return
        val canvas = try { target.lockCanvas(null) } catch (_: RuntimeException) { return }
        try {
            canvas.drawColor(Color.rgb(20, 24, 27))
            val safe = area?.let(::Rect) ?: return
            if (!safe.intersect(0, 0, canvas.width, canvas.height)) return
            val pixels = PreviewViewport.fit(route, safe.left.toDouble(), safe.top.toDouble(),
                safe.right.toDouble(), safe.bottom.toDouble(), 24.0)
            if (pixels.isEmpty()) return
            val line = Path().apply {
                moveTo(pixels.first().x().toFloat(), pixels.first().y().toFloat())
                pixels.drop(1).forEach { lineTo(it.x().toFloat(), it.y().toFloat()) }
            }
            canvas.save()
            try { canvas.clipRect(safe); canvas.drawPath(line, stroke) }
            finally { canvas.restore() }
        } finally {
            try { target.unlockCanvasAndPost(canvas) } catch (_: RuntimeException) { /* Host surface ended. */ }
        }
    }
}
