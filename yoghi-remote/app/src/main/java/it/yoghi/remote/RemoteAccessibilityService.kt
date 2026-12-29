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

        // STIMA layout tastierino PIN Samsung: frazioni di larghezza/altezza
        // schermo dei centri tasto. Da tarare sul campo (prova P1).
        private val DEFAULT_PAD_COLS = floatArrayOf(0.185f, 0.5f, 0.815f)
        private val DEFAULT_PAD_ROWS = floatArrayOf(0.56f, 0.655f, 0.75f, 0.845f)

        // STIMA layout griglia SEGNO 3x3 Samsung (Remote 3.1): i punti del
        // segno stanno piu' stretti e piu' in alto del tastierino PIN.
        // Da tarare sul campo (prova P1-segno) coi parametri cols/rows del
        // comando unlock_attempt, senza ricompilare.
        // Geometria MISURATA sul campo (S25 Ultra, 1080x2340, 2026-12-29):
        // angoli toccati da Nicola con Posizione puntatore attiva e letti
        // dalla barra coordinate via screenshot: alto-sx (302,1053),
        // basso-dx (789,1532); centri e passo derivati. Sblocco verificato.
        private val DEFAULT_PATTERN_COLS = floatArrayOf(0.280f, 0.505f, 0.730f)
        private val DEFAULT_PATTERN_ROWS = floatArrayOf(0.450f, 0.552f, 0.655f)

        // Velocita' di partenza del tratto del segno: millisecondi per
        // segmento tra due punti. Sovrascrivibile da comando (ms_per_point).
        const val DEFAULT_PATTERN_MS_PER_POINT = 400L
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
        "lock" -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
        else -> false
    }

    /** Blocca lo schermo (Remote 3.0, comando lock): azione globale API 28+. */
    fun lockScreen(): Boolean = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)

    /** Dimensioni reali del display in pixel (larghezza, altezza). */
    fun displaySize(): Pair<Int, Int> {
        val metrics = resources.displayMetrics
        return Pair(metrics.widthPixels, metrics.heightPixels)
    }

    /**
     * Sonda PIN (Remote 3.0): presenta il tastierino con uno swipe verso
     * l'alto e tocca le cifre del PIN in sequenza, a coordinate calcolate
     * dalla geometria dello schermo. Le frazioni di default sono una STIMA
     * del layout del tastierino Samsung (3 colonne x 4 righe nella meta'
     * bassa dello schermo), da tarare nella prova assistita P1; il comando
     * puo' sovrascriverle coi parametri cols/rows senza ricompilare.
     * Il PIN arriva come CharArray, viene usato solo per scegliere le
     * coordinate e NON viene mai registrato ne' restituito.
     * Ritorna true se tutti i gesti sono stati inoltrati (NON e' una prova
     * di sblocco: la verifica e' del chiamante, via keyguard/screenshot).
     */
    fun enterPin(pin: CharArray, colsOverride: FloatArray?, rowsOverride: FloatArray?): Boolean {
        val (w, h) = displaySize()
        if (w <= 0 || h <= 0) return false
        // presenta il tastierino: swipe dal basso verso il centro
        if (!swipe(w * 0.5f, h * 0.85f, w * 0.5f, h * 0.42f, 300)) return false
        Thread.sleep(900)
        val cols = colsOverride ?: DEFAULT_PAD_COLS
        val rows = rowsOverride ?: DEFAULT_PAD_ROWS
        var allSent = true
        for (c in pin) {
            val digit = c - '0'
            if (digit !in 0..9) return false
            // tastierino: 1-9 nelle righe 0-2, 0 al centro della riga 3
            val col: Int
            val row: Int
            if (digit == 0) {
                col = 1; row = 3
            } else {
                col = (digit - 1) % 3; row = (digit - 1) / 3
            }
            if (!tap(w * cols[col], h * rows[row])) allSent = false
            Thread.sleep(350)
        }
        return allSent
    }

    /**
     * Inoltra UN tratto continuo (stroke unico) lungo [path] per [durationMs]:
     * a differenza di [gesture], l'attesa copre la durata del tratto piu'
     * margine, perche' i tratti del segno possono superare i 5 s di tetto
     * dei gesti brevi con sequenze lunghe e velocita' ridotta in taratura.
     */
    private fun continuousGesture(path: Path, durationMs: Long): Boolean {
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
        latch.await(durationMs + 4000, TimeUnit.MILLISECONDS)
        return ok.get()
    }

    /**
     * Sonda SEGNO (Remote 3.1): presenta la schermata di blocco con uno
     * swipe verso l'alto (come enterPin) e disegna il segno con UN gesto
     * continuo — un solo tratto il cui percorso passa per i centri dei
     * punti della sequenza, in ordine. La durata totale e' proporzionata
     * al numero di segmenti (msPerPoint per segmento, default
     * [DEFAULT_PATTERN_MS_PER_POINT]).
     * Le frazioni di default sono una STIMA della griglia Samsung, da
     * tarare nella prova assistita P1-segno; il comando puo' sovrascriverle
     * coi parametri cols/rows senza ricompilare.
     * La sequenza arriva come IntArray di indici 0..8, viene usata solo
     * per calcolare le coordinate e NON viene mai registrata ne'
     * restituita. Ritorna true se il tratto e' stato inoltrato (NON e'
     * una prova di sblocco: la verifica e' del chiamante).
     */
    fun drawPattern(
        sequence: IntArray,
        colsOverride: FloatArray?,
        rowsOverride: FloatArray?,
        msPerPoint: Long = DEFAULT_PATTERN_MS_PER_POINT
    ): Boolean {
        if (sequence.size < 2) return false
        if (sequence.any { it !in 0..8 }) return false
        val (w, h) = displaySize()
        if (w <= 0 || h <= 0) return false
        // presenta la griglia del segno: swipe dal basso verso il centro
        if (!swipe(w * 0.5f, h * 0.85f, w * 0.5f, h * 0.42f, 300)) return false
        Thread.sleep(900)
        val cols = if (colsOverride != null && colsOverride.size == 3) colsOverride else DEFAULT_PATTERN_COLS
        val rows = if (rowsOverride != null && rowsOverride.size == 3) rowsOverride else DEFAULT_PATTERN_ROWS
        val path = Path()
        sequence.forEachIndexed { i, idx ->
            val x = w * cols[idx % 3]
            val y = h * rows[idx / 3]
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val segments = sequence.size - 1
        val durationMs = (msPerPoint.coerceIn(60, 1000) * segments).coerceAtLeast(200)
        return continuousGesture(path, durationMs)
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
