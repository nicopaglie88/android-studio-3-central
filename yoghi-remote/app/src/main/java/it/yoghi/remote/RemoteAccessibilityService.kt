package it.yoghi.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Rect
import android.os.Bundle
import android.util.Base64
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Servizio di accessibilita' che esegue i comandi remoti: screenshot, gesti,
 * testo, tasti globali e lettura dell'albero UI della finestra attiva.
 */
class RemoteAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var instance: RemoteAccessibilityService? = null
    }

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* non usato */ }
    override fun onInterrupt() { /* non usato */ }

    /** Screenshot a piena risoluzione (comando screenshot_hd), JPEG qualita' 65. */
    fun screenshotBase64(): String? = captureJpeg(maxWidth = 0, quality = 65)

    /**
     * Screenshot ridotto per i comandi ordinari (Remote 2.0): larghezza max
     * 720 px, JPEG qualita' 60 — pochi secondi in meno a giro su rete mobile,
     * testo dello schermo ancora leggibile.
     */
    fun screenshotBase64Reduced(): String? = captureJpeg(maxWidth = 720, quality = 60)

    /** Screenshot della finestra corrente come JPEG in base64, o null se fallisce. */
    private fun captureJpeg(maxWidth: Int, quality: Int): String? {
        val latch = CountDownLatch(1)
        val out = AtomicReference<String?>(null)
        takeScreenshot(Display.DEFAULT_DISPLAY, screenshotExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(result: ScreenshotResult) {
                try {
                    val buffer = result.hardwareBuffer
                    val hw = Bitmap.wrapHardwareBuffer(buffer, result.colorSpace)
                    if (hw != null) {
                        var copy = hw.copy(Bitmap.Config.ARGB_8888, false)
                        hw.recycle()
                        if (maxWidth > 0 && copy.width > maxWidth) {
                            val scaledHeight = copy.height * maxWidth / copy.width
                            val scaled = Bitmap.createScaledBitmap(copy, maxWidth, scaledHeight, true)
                            copy.recycle()
                            copy = scaled
                        }
                        val baos = ByteArrayOutputStream()
                        copy.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                        copy.recycle()
                        out.set(Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP))
                    }
                    buffer.close()
                } catch (t: Throwable) {
                    // out resta null: il chiamante dichiara il fallimento
                } finally {
                    latch.countDown()
                }
            }

            override fun onFailure(errorCode: Int) {
                latch.countDown()
            }
        })
        latch.await(8, TimeUnit.SECONDS)
        return out.get()
    }

    private fun gesture(path: Path, durationMs: Long): Boolean {
        val latch = CountDownLatch(1)
        val ok = AtomicReference(false)
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1))
        val dispatched = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    ok.set(true); latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    latch.countDown()
                }
            }, null
        )
        if (!dispatched) return false
        latch.await(5, TimeUnit.SECONDS)
        return ok.get()
    }

    fun tap(x: Float, y: Float): Boolean {
        val p = Path(); p.moveTo(x, y)
        return gesture(p, 90)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean {
        val p = Path(); p.moveTo(x1, y1); p.lineTo(x2, y2)
        return gesture(p, durationMs)
    }

    fun globalKey(name: String): Boolean = when (name.lowercase()) {
        "back" -> performGlobalAction(GLOBAL_ACTION_BACK)
        "home" -> performGlobalAction(GLOBAL_ACTION_HOME)
        "recents" -> performGlobalAction(GLOBAL_ACTION_RECENTS)
        else -> false
    }

    /** Invio: azione IME ENTER sul campo focalizzato. */
    fun imeEnter(): Boolean {
        val node = findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: return false
        val action = AccessibilityNodeInfo.AccessibilityAction(android.R.id.accessibilityActionImeEnter, null)
        val result = node.performAction(action.id)
        node.recycle()
        return result
    }

    /** Scrive il testo nel campo di input focalizzato (ACTION_SET_TEXT). */
    fun setFocusedText(text: String): Boolean {
        var node = findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (node == null) node = findEditableFocused(rootInActiveWindow)
        if (node == null) return false
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        val result = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        node.recycle()
        return result
    }

    private fun findEditableFocused(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        if (node.isFocused && node.isEditable) return AccessibilityNodeInfo.obtain(node)
        for (i in 0 until node.childCount) {
            val found = findEditableFocused(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    /** Albero UI della finestra attiva: nodi visibili con testo e coordinate. */
    fun uiTree(): JSONObject {
        val root = rootInActiveWindow
        val result = JSONObject()
        if (root == null) {
            result.put("error", "nessuna finestra attiva")
            return result
        }
        val counter = intArrayOf(0)
        result.put("root", nodeJson(root, 0, counter))
        result.put("nodes", counter[0])
        return result
    }

    private fun nodeJson(node: AccessibilityNodeInfo, depth: Int, counter: IntArray): JSONObject {
        counter[0]++
        val o = JSONObject()
        o.put("class", node.className?.toString() ?: "")
        node.text?.let { o.put("text", it.toString()) }
        node.contentDescription?.let { o.put("desc", it.toString()) }
        node.viewIdResourceName?.let { o.put("id", it) }
        val r = Rect(); node.getBoundsInScreen(r)
        o.put("bounds", JSONArray().put(r.left).put(r.top).put(r.right).put(r.bottom))
        if (node.isClickable) o.put("clickable", true)
        if (node.isEditable) o.put("editable", true)
        if (node.isFocused) o.put("focused", true)
        if (depth < 25 && counter[0] < 600) {
            val children = JSONArray()
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                children.put(nodeJson(child, depth + 1, counter))
                child.recycle()
            }
            if (children.length() > 0) o.put("children", children)
        }
        return o
    }
}
