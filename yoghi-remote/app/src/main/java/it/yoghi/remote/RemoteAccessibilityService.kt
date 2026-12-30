package it.yoghi.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Display
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.LinearLayout
import android.widget.TextView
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
        const val DEFAULT_PATTERN_MS_PER_POINT = 300L
    }

    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    // --- Blocco tap «Yoghi sta lavorando» (Remote 3.5) ---
    // Finestra a tutto schermo sopra ogni app: cattura tutti i tocchi di
    // Nicola (non arrivano alle app sotto) mentre Yoghi collauda. I gesti
    // iniettati dal servizio la attraversano: prima di ogni gesto la
    // finestra diventa non-toccabile per la durata del gesto stesso.
    // Volume Su (intercettato con flagRequestFilterKeyEvents) la toglie
    // all'istante: il controllo torna a Nicola. Timeout automatico: il
    // telefono non resta mai murato.
    private val mainHandler = Handler(Looper.getMainLooper())

    /**
     * Remote 3.12: istante dell'ultima uscita di Nicola dal blocco tap
     * con la pressione lunga 3 s (0 = mai). PollService lo legge per NON
     * riarmare il blocco automatico nella stessa sessione: l'uscita di
     * Nicola vince sempre.
     */
    @Volatile
    var tapBlockUserDismissedAt: Long = 0L
        private set

    private var blockView: View? = null
    private var blockParams: WindowManager.LayoutParams? = null

    // --- Finestra antitocco a due stati (Remote 3.13) ---
    // OFF: nessuna finestra. FULL: blocca i tocchi (durata sessione,
    // pulsante 3 s, fascia swipe di uscita). LIGHT: solo la scritta
    // «Yoghi e' attivo» con la durata, trasparente ai tocchi (dopo
    // 15 minuti di sessione, per sicurezza, fino a fine sessione).
    @Volatile
    var tapBlockState: String = "OFF"

    // Ultimo errore di mostra/rimozione: NON inghiottito (rilievo R1),
    // leggibile in status2.
    @Volatile
    var lastTapBlockError: String = ""

    // Inizio sessione (epoch ms) per il contatore di durata sulla
    // finestra: lo imposta PollService, proprietario della sessione.
    @Volatile
    var sessionStartedAtMs: Long = 0L

    private var blockDurationView: TextView? = null
    private var blockTicker: Runnable? = null

    fun isTapBlockActive(): Boolean = tapBlockState != "OFF"

    private fun sessionElapsedText(): String {
        val start = sessionStartedAtMs
        if (start <= 0) return "00:00"
        val s = ((System.currentTimeMillis() - start) / 1000).coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, sec)
        else String.format(java.util.Locale.US, "%02d:%02d", m, sec)
    }

    private fun startBlockTicker() {
        stopBlockTicker()
        val ticker = object : Runnable {
            override fun run() {
                blockDurationView?.text = sessionElapsedText()
                mainHandler.postDelayed(this, 1000)
            }
        }
        blockTicker = ticker
        mainHandler.post(ticker)
    }

    private fun stopBlockTicker() {
        blockTicker?.let { mainHandler.removeCallbacks(it) }
        blockTicker = null
    }

    // Da chiamare SOLO sul filo principale.
    private fun removeBlockWindowOnMain() {
        stopBlockTicker()
        try {
            blockView?.let { getSystemService(WindowManager::class.java).removeView(it) }
        } catch (t: Throwable) {
            // gia' rimossa dal sistema
        }
        blockView = null
        blockParams = null
        blockDurationView = null
    }

    // Uscita di Nicola (pulsante 3 s o swipe): registra e toglie subito.
    private fun userExitOnMain() {
        tapBlockUserDismissedAt = System.currentTimeMillis()
        removeBlockWindowOnMain()
        tapBlockState = "OFF"
    }

    // Da chiamare SOLO sul filo principale.
    private fun buildBlockWindowOnMain(state: String) {
        val wm = getSystemService(WindowManager::class.java)
        if (state == "LIGHT") {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setBackgroundColor(Color.argb(200, 8, 10, 24))
            }
            row.addView(TextView(this).apply {
                text = "Yoghi \u00e8 attivo"
                textSize = 15f
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(24, 18, 12, 18)
            })
            val dur = TextView(this).apply {
                textSize = 13f
                setTextColor(Color.LTGRAY)
                gravity = Gravity.CENTER
                setPadding(0, 18, 24, 18)
            }
            row.addView(dur)
            blockDurationView = dur
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP
            wm.addView(row, params)
            blockView = row
            blockParams = params
            startBlockTicker()
            return
        }
        // FULL — Remote 3.16: radice TRASPARENTE e NON focalizzabile.
        // Prima (3.13-3.15) la radice era un pannello quasi opaco a
        // schermo intero e focalizzabile: screenshot e albero di
        // accessibilita' leggevano solo la maschera (operatore cieco
        // in sessione, rilievo del ricollaudo 2026-12-30). Ora gli
        // elementi visivi stanno su una scheda centrale con fondo
        // proprio; intorno lo schermo sotto resta visibile e la
        // finestra non cattura il fuoco di accessibilita', cosi'
        // l'albero resta quello dell'app sotto. I tocchi restano
        // bloccati: finestra a schermo intero e toccabile, la radice
        // consuma ogni tocco non gestito dai figli.
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(225, 8, 10, 24))
            setPadding(56, 48, 56, 48)
        }
        card.addView(TextView(this).apply {
            text = "Yoghi sta lavorando"
            textSize = 26f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        })
        val dur = TextView(this).apply {
            textSize = 17f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        }
        card.addView(dur)
        blockDurationView = dur
        card.addView(TextView(this).apply {
            text = "\nSessione in corso: i tocchi sono bloccati.\n" +
                "Per riprendere il controllo: tieni premuto il pulsante\n" +
                "qui sotto per 3 secondi, oppure scorri da sinistra\n" +
                "a destra sulla fascia sotto il pulsante."
            textSize = 16f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
        })
        val holdButton = android.widget.Button(this).apply {
            text = "TIENI PREMUTO 3 SECONDI\nPER RIPRENDERE IL CONTROLLO"
            textSize = 15f
        }
        val release = Runnable {
            holdButton.text = "CONTROLLO A NICOLA"
            userExitOnMain()
        }
        holdButton.setOnTouchListener { v, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    holdButton.text = "TIENI PREMUTO\u2026"
                    mainHandler.postDelayed(release, 3000)
                    true
                }
                android.view.MotionEvent.ACTION_UP,
                android.view.MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(release)
                    if (blockView != null) {
                        holdButton.text = "TIENI PREMUTO 3 SECONDI\nPER RIPRENDERE IL CONTROLLO"
                    }
                    v.performClick()
                    true
                }
                else -> true
            }
        }
        val holdParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(0, 64, 0, 0) }
        card.addView(holdButton, holdParams)
        // Fascia swipe di uscita (Remote 3.13, richiesta di Nicola
        // 2026-12-29 15:18): scorrimento sinistra -> destra ampio e
        // rapido sulla fascia dedicata sotto il pulsante = uscita,
        // stessa azione del pulsante. Soglia larga: i tocchi
        // involontari non la imitano.
        val swipeZone = TextView(this).apply {
            text = "\u27f6  scorri qui da sinistra a destra per riprendere il controllo  \u27f6"
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setBackgroundColor(Color.argb(60, 255, 255, 255))
            setPadding(32, 40, 32, 40)
        }
        var downX = 0f
        var downAt = 0L
        swipeZone.setOnTouchListener { _, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = ev.x
                    downAt = System.currentTimeMillis()
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val dx = ev.x - downX
                    val dt = System.currentTimeMillis() - downAt
                    val minDx = resources.displayMetrics.widthPixels * 0.35f
                    if (dx >= minDx && dt <= 700) userExitOnMain()
                    true
                }
                else -> true
            }
        }
        val swipeParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { setMargins(48, 56, 48, 0) }
        card.addView(swipeZone, swipeParams)
        layout.addView(card)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(layout, params)
        blockView = layout
        blockParams = params
        startBlockTicker()
    }

    private fun applyTapBlockStateOnMain(want: String): Boolean {
        return try {
            removeBlockWindowOnMain()
            if (want != "OFF") buildBlockWindowOnMain(want)
            tapBlockState = want
            true
        } catch (t: Throwable) {
            lastTapBlockError =
                (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160)
            try { removeBlockWindowOnMain() } catch (_: Throwable) {}
            tapBlockState = "OFF"
            false
        }
    }

    /**
     * Applica lo stato voluto (OFF/FULL/LIGHT) in modo sincrono e
     * idempotente. Gli errori restano in lastTapBlockError (R1).
     * Con force=true ricostruisce la finestra anche se lo stato
     * risulta gia' quello (finestra rimossa dal sistema).
     */
    fun applyTapBlockState(want: String, force: Boolean = false): Boolean {
        if (want == tapBlockState && !force) return true
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return applyTapBlockStateOnMain(want)
        }
        val latch = CountDownLatch(1)
        val ok = AtomicReference(false)
        mainHandler.post {
            ok.set(applyTapBlockStateOnMain(want))
            latch.countDown()
        }
        latch.await(5, TimeUnit.SECONDS)
        return ok.get()
    }

    // Compatibilita' coi comandi manuali: durata e fasi le governa
    // la macchina a stati di PollService; qui solo mostra/nascondi.
    fun showTapBlock(minutes: Int): Boolean = applyTapBlockState("FULL")

    fun hideTapBlock() {
        applyTapBlockState("OFF")
    }

    /** Rende la finestra del blocco trasparente ai tocchi (o di nuovo catturante). */
    private fun setBlockPassthrough(passthrough: Boolean) {
        if (tapBlockState == "LIGHT") return
        val view = blockView ?: return
        val params = blockParams ?: return
        val apply = {
            try {
                val flag = WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                val newFlags = if (passthrough) params.flags or flag else params.flags and flag.inv()
                if (newFlags != params.flags) {
                    params.flags = newFlags
                    getSystemService(WindowManager::class.java).updateViewLayout(view, params)
                }
            } catch (t: Throwable) {
                // best-effort
            }
        }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            apply()
        } else {
            val latch = CountDownLatch(1)
            mainHandler.post { apply(); latch.countDown() }
            latch.await(2, TimeUnit.SECONDS)
        }
    }

    /**
     * Registra OGNI evento tasto che arriva al servizio (Remote 3.6,
     * diagnostica): leggibile in status2 come last_key_event. Sul campo
     * (2026-12-29, due prove) il Volume Su NON e' mai arrivato qui su
     * questo S25: la via di uscita dal blocco e' il pulsante a pressione
     * lunga sulla schermata. Il controllo Volume Su resta: se un giorno
     * l'evento arrivasse, il blocco cadrebbe comunque da qui.
     */
    override fun onKeyEvent(event: KeyEvent?): Boolean {
        if (event != null) {
            try {
                Prefs.setLastKeyEvent(
                    this,
                    "${event.keyCode}/${event.action}/${System.currentTimeMillis()}"
                )
            } catch (t: Throwable) {
                // diagnostica best-effort
            }
            if (blockView != null &&
                event.keyCode == KeyEvent.KEYCODE_VOLUME_UP &&
                event.action == KeyEvent.ACTION_DOWN
            ) {
                hideTapBlock()
                return true
            }
        }
        return super.onKeyEvent(event)
    }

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
    fun screenshotBase64(crop: IntArray? = null): String? =
        captureJpeg(maxWidth = 0, quality = 65, crop = crop)

    /**
     * Screenshot ridotto per i comandi ordinari (Remote 2.0): larghezza max
     * 720 px, JPEG qualita' 60 — pochi secondi in meno a giro su rete mobile,
     * testo dello schermo ancora leggibile.
     * Remote 3.11: ritaglio opzionale (crop = [x, y, w, h] in pixel pieni,
     * applicato PRIMA della riduzione: si invia solo la zona che serve).
     */
    fun screenshotBase64Reduced(crop: IntArray? = null): String? =
        captureJpeg(maxWidth = 720, quality = 60, crop = crop)

    /** Screenshot della finestra corrente come JPEG in base64, o null se fallisce. */
    private fun captureJpeg(maxWidth: Int, quality: Int, crop: IntArray? = null): String? {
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
                        if (crop != null && crop.size == 4) {
                            val cx = crop[0].coerceIn(0, copy.width - 1)
                            val cy = crop[1].coerceIn(0, copy.height - 1)
                            val cw = crop[2].coerceIn(1, copy.width - cx)
                            val ch = crop[3].coerceIn(1, copy.height - cy)
                            val cropped = Bitmap.createBitmap(copy, cx, cy, cw, ch)
                            copy.recycle()
                            copy = cropped
                        }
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
        // Col blocco tap attivo, il gesto di Yoghi deve attraversare la
        // finestra del blocco: trasparente ai tocchi solo per questo gesto.
        val passthrough = isTapBlockActive()
        if (passthrough) setBlockPassthrough(true)
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1))
        val dispatched = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(false)
                    ok.set(true); latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(false)
                    latch.countDown()
                }
            }, null
        )
        if (!dispatched) {
            if (passthrough) setBlockPassthrough(false)
            return false
        }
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
    /**
     * Remote 3.9: la schermata di sblocco (griglia segno / tastierino PIN)
     * e' davvero pronta a ricevere il gesto? La si cerca nell'albero di
     * accessibilita' di TUTTE le finestre (SystemUI inclusa): id o classe
     * che richiamano pattern/pin/keyguard. Ritorna false se la vista non
     * e' esposta nell'albero (possibile su superfici protette Samsung):
     * in quel caso il chiamante usa l'attesa minima di assestamento.
     */
    fun isUnlockViewReady(): Boolean {
        val needles = listOf("lockpattern", "pattern", "pin_view", "keyguard_pin", "keyguard_password", "num_pad", "numpad")
        fun scan(node: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (node == null || depth > 25) return false
            val id = node.viewIdResourceName?.lowercase() ?: ""
            val cls = node.className?.toString()?.lowercase() ?: ""
            if (needles.any { id.contains(it) || cls.contains(it) }) return true
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = scan(child, depth + 1)
                child.recycle()
                if (found) return true
            }
            return false
        }
        try {
            if (scan(rootInActiveWindow, 0)) return true
            for (win in windows) {
                val root = win.root ?: continue
                if (scan(root, 0)) return true
            }
        } catch (e: Exception) { /* albero non leggibile: non e' una prova */ }
        return false
    }

    /**
     * Attesa guidata dallo stato dopo lo swipe di presentazione (3.9):
     * esce appena la vista di sblocco compare nell'albero; se non compare
     * mai (superficie protetta), garantisce comunque un assestamento
     * minimo di 1200 ms prima del gesto — il difetto del 2026-12-29 13:32
     * (gesto subito dopo un blocco remoto, schermata non ancora pronta,
     * sblocco fallito; riuscito al secondo tentativo dopo 5 s).
     */
    private fun waitForUnlockSurface() {
        val start = System.currentTimeMillis()
        while (System.currentTimeMillis() - start < 2500) {
            if (isUnlockViewReady()) {
                // piccolo margine: vista presente ma animazione in corso
                Thread.sleep(250)
                return
            }
            Thread.sleep(100)
        }
    }

    fun enterPin(pin: CharArray, colsOverride: FloatArray?, rowsOverride: FloatArray?): Boolean {
        val (w, h) = displaySize()
        if (w <= 0 || h <= 0) return false
        // presenta il tastierino: swipe dal basso verso il centro
        if (!swipe(w * 0.5f, h * 0.85f, w * 0.5f, h * 0.42f, 300)) return false
        waitForUnlockSurface()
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
        val passthrough = isTapBlockActive()
        if (passthrough) setBlockPassthrough(true)
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1))
        val dispatched = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(false)
                    ok.set(true); latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(false)
                    latch.countDown()
                }
            }, null
        )
        if (!dispatched) {
            if (passthrough) setBlockPassthrough(false)
            return false
        }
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
        waitForUnlockSurface()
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

    /**
     * Firma leggera della finestra attiva (Remote 3.11, attese adattive):
     * pacchetto + id finestra + numero nodi + somma lunghezze testi.
     * Costa pochi ms e distingue «schermata cambiata» da «ferma».
     */
    fun windowSignature(): String {
        val root = rootInActiveWindow ?: return "null"
        val counter = intArrayOf(0)
        val textLen = intArrayOf(0)
        fun scan(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || counter[0] > 300) return
            counter[0]++
            textLen[0] += node.text?.length ?: 0
            textLen[0] += node.contentDescription?.length ?: 0
            if (depth < 12) {
                for (i in 0 until node.childCount) scan(node.getChild(i), depth + 1)
            }
        }
        scan(root, 0)
        return "${root.packageName}|${root.windowId}|${counter[0]}|${textLen[0]}"
    }

    /**
     * Attesa adattiva (Remote 3.11): ritorna appena la finestra cambia
     * rispetto a [before] (controllo ogni 50 ms), al piu' dopo [maxMs].
     * Ritorna i ms effettivamente attesi. Sostituisce le pause fisse da
     * 350 ms dopo tap/swipe/tasti: se la schermata reagisce in 80 ms,
     * il comando riparte dopo 80 ms.
     */
    fun waitForWindowChange(before: String, maxMs: Long = 400): Long {
        val start = System.currentTimeMillis()
        while (true) {
            val waited = System.currentTimeMillis() - start
            if (waited >= maxMs) return waited
            try { Thread.sleep(50) } catch (e: InterruptedException) { return waited }
            if (windowSignature() != before) return System.currentTimeMillis() - start
        }
    }

    /** Attende che l'app [pkg] arrivi in primo piano (max [maxMs]). */
    fun waitForPackage(pkg: String, maxMs: Long = 1500): Long {
        val start = System.currentTimeMillis()
        while (true) {
            val waited = System.currentTimeMillis() - start
            if (rootInActiveWindow?.packageName?.toString() == pkg) return waited
            if (waited >= maxMs) return waited
            try { Thread.sleep(60) } catch (e: InterruptedException) { return waited }
        }
    }

    /** Albero UI della finestra attiva: nodi visibili con testo e coordinate. */
    /**
     * Click di accessibilita' su un nodo per testo (Remote 3.16).
     * Canale diverso dal tap simulato: performAction(ACTION_CLICK)
     * sul nodo trovato (o sul primo antenato cliccabile). Nato per
     * il pulsante «Aggiorna» dell'installatore Samsung, che il
     * 2026-12-30 ha ignorato i gesti iniettati (2 tap + pressione
     * lunga, mentre «Annulla» sulla stessa scheda rispondeva):
     * la protezione guarda i tocchi, questa e' un'azione sul nodo.
     * Ritorna la descrizione del nodo premuto, o null.
     */
    fun clickByText(query: String, contains: Boolean = false): String? {
        val q = query.trim()
        if (q.isEmpty()) return null
        fun matches(node: AccessibilityNodeInfo): Boolean {
            val t = node.text?.toString() ?: return false
            return if (contains) t.contains(q, ignoreCase = true)
            else t.equals(q, ignoreCase = true)
        }
        fun clickFrom(node: AccessibilityNodeInfo): String? {
            var cur: AccessibilityNodeInfo? = node
            var hops = 0
            while (cur != null && hops <= 6) {
                if (cur.isClickable) {
                    val b = Rect()
                    cur.getBoundsInScreen(b)
                    val desc = (cur.text?.toString()
                        ?: cur.contentDescription?.toString() ?: "") +
                        " @ [" + b.left + "," + b.top + "," + b.right + "," +
                        b.bottom + "] (" + (cur.className?.toString() ?: "") + ")"
                    val ok = try {
                        cur.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    } catch (t: Throwable) { false }
                    return if (ok) desc else null
                }
                cur = cur.parent
                hops++
            }
            return null
        }
        fun dfs(node: AccessibilityNodeInfo, depth: Int): String? {
            if (depth > 25) return null
            if (matches(node)) return clickFrom(node)
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val r = dfs(child, depth + 1)
                child.recycle()
                if (r != null) return r
            }
            return null
        }
        try {
            val active = rootInActiveWindow
            if (active != null) {
                val r = dfs(active, 0)
                if (r != null) return r
            }
            for (win in windows) {
                val root = win.root ?: continue
                if (root === active) continue
                val r = dfs(root, 0)
                if (r != null) return r
            }
        } catch (t: Throwable) { /* albero non leggibile */ }
        return null
    }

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
