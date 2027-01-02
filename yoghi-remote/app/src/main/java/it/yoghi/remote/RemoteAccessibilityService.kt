package it.yoghi.remote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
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
import android.widget.Button
import android.widget.FrameLayout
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

        // Remote 3.49 (SPEC-349 punto 2): la sbirciata NON ha
        // piu' durata — PEEK_MS (Remote 3.28, 10 s) e' rimossa:
        // il tocco sulla pillola e' un interruttore (vedi peekOn).

        // Pressione minima sulla pillola di attesa «Telefono
        // pronto» (Remote 3.39, Nicola 2026-12-31 10:39): sotto
        // questa durata il tocco NON attiva — deve essere una
        // pressione deliberata, non un tap semplice.
        const val WAITING_PILL_PRESS_MS = 1_000L

        // Pacchetti della schermata di chiamata in corso (Remote
        // 3.33, specifica di Nicola 2026-12-30 16:13): se uno di
        // questi e' in primo piano, c'e' una chiamata — la maschera
        // deve stare giu', sempre.
        private val INCALL_PACKAGES = setOf(
            "com.samsung.android.incallui",
            "com.android.incallui",
            "com.google.android.dialer"
        )

        // Pacchetti di sistema le cui finestre possono contenere un
        // consenso per Nicola (euristica consensi, Remote 3.27).
        private val CONSENT_WATCH_PACKAGES = setOf(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.google.android.gms",
            "com.android.vending",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )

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
     * Remote 3.12: istante dell'ultima uscita registrata dal blocco
     * tap (0 = mai). PollService lo legge per NON riarmare il blocco
     * automatico nella stessa sessione: l'uscita registrata vince
     * sempre.
     */
    @Volatile
    var tapBlockUserDismissedAt: Long = 0L
        private set

    /**
     * Remote 3.37: tipo di innesco dell'ultima uscita registrata
     * («pressione 3 s» oppure «swipe dx=<px> dt=<ms>»; "" = mai).
     * Le etichette degli eventi NON attribuiscono piu' il tocco a
     * Nicola: tocchi iniettati o di sistema sulla pillola generano
     * gli stessi eventi (rilievo di Nicola 2026-12-31 10:00).
     * L'innesco registrato e' il dato grezzo per attribuire in
     * futuro, non un'attribuzione gia' fatta.
     */
    @Volatile
    var tapBlockExitKind: String = ""
        private set

    /**
     * Remote 3.33: true mentre la schermata di una chiamata e' in
     * primo piano. Aggiornato a ogni evento finestra (anche a
     * maschera giu', altrimenti non vedremmo la fine della
     * chiamata). PollService lo legge: maschera giu' finche' dura.
     */
    @Volatile
    var incallWindowActive: Boolean = false
        private set

    private var lastIncallEvalAt: Long = 0L

    // --- Remote 3.38: attivita' recente osservata (proxy
    // dichiarato in SPEC-338) — istante e pacchetto dell'ultimo
    // cambio finestra osservato, ESCLUSE le finestre di Remote
    // stessa. E' meta' della condizione che PollService valuta
    // per il cancello di consenso (Remote 3.41 · S2: l'etichetta
    // dice la condizione osservata — keyguard sbloccato + cambio
    // finestra entro 3 minuti — non l'inferenza «telefono in uso»).
    @Volatile
    var lastWindowChangeAt: Long = 0L
        private set

    @Volatile
    var lastWindowPackage: String = ""
        private set

    // --- Remote 3.41 · S2 (SPEC-S2-CHAT6 parte A): ultimo
    // pacchetto in primo piano per l'evento «finestra» in scatola
    // nera. A differenza di lastWindowPackage, questo tracciamento
    // include ANCHE i pacchetti di Remote stessa: l'evento
    // registra ogni cambio di primo piano osservato dal sensore
    // finestre, senza attribuire cause o persone (il 2026-12-31 i
    // cambi di primo piano venivano letti a inferenza perche' la
    // scatola nera non li registrava).
    @Volatile
    var lastForegroundPackage: String = ""
        private set

    // --- Remote 3.38: scheda di consenso e pillola di attesa ---
    // La scheda e' una finestra propria di Remote (overlay di
    // accessibilita', come la maschera): la vede e la tocca solo
    // il proprietario. La risposta («SI»/«NO», "" = nessuna) la
    // scrive il tocco sui pulsanti e la legge PollService.
    @Volatile
    var consentCardShown: Boolean = false
        private set

    @Volatile
    var consentAnswer: String = ""
        private set

    @Volatile
    var consentAnsweredAt: Long = 0L
        private set

    private var consentView: View? = null
    private var consentParams: WindowManager.LayoutParams? = null

    // Pillola di attesa dopo un NO: piccola, in alto, NON
    // bloccante (la finestra copre solo la pillola: i tocchi
    // altrove passano alle app sotto). Vale «Telefono pronto»
    // SOLO una pressione lunga >= WAITING_PILL_PRESS_MS
    // (Remote 3.39): l'istante si registra in waitingPillTappedAt
    // e la durata misurata in waitingPillPressMs; le pressioni
    // piu' brevi sono ignorate e registrate in scatola nera.
    @Volatile
    var waitingPillShown: Boolean = false
        private set

    @Volatile
    var waitingPillTappedAt: Long = 0L
        private set

    // Durata (ms) della pressione che ha attivato la pillola:
    // la dichiara l'evento «telefono dichiarato pronto» di
    // PollService (attribuzione, Remote 3.39).
    @Volatile
    var waitingPillPressMs: Long = 0L
        private set

    private var waitingPillView: View? = null

    private var blockView: View? = null
    private var blockParams: WindowManager.LayoutParams? = null

    // --- Finestra antitocco (Remote 3.13; FULL per tutta la
    // sessione da Remote 3.21, Nicola 2026-12-30 09:51) ---
    // OFF: nessuna finestra. FULL: blocca i tocchi per tutta la
    // sessione (durata, uscite dalla pillola: pressione 3 s e
    // scorrimento). LIGHT: resta nel codice ma la macchina di
    // sessione non lo chiede piu' (era l'alleggerimento a 15 minuti,
    // abolito). Variante NERA di FULL: il Display spento (3.21).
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

    // --- Display spento (Remote 3.21, Nicola 2026-12-30 09:51/10:02) ---
    // Stato NERO della maschera FULL: velo opaco nero, cornice spenta,
    // resta accesa solo la pillola «Yoghi attivo» (con le sue uscite:
    // pressione 3 s e scorrimento, invariate). Lo governa PollService
    // (pausa operatore in sessione + impostazione di Nicola, default
    // acceso). darkHoldUntilMs: grazia anti-ribuio durante una cattura
    // screenshot (il nero si solleva solo per lo scatto).
    @Volatile
    var darkMode: Boolean = false

    @Volatile
    var darkHoldUntilMs: Long = 0L

    // Istante dell'ultima transizione del Display spento (Remote
    // 3.22): serve alla cattura per attendere che il fotogramma
    // riacceso sia davvero presentato prima dello scatto.
    @Volatile
    var darkChangedAtMs: Long = 0L

    // --- Remote 3.28: NERO FISSO + SBIRCIATA (Nicola 2026-12-30
    // 15:05) --- Una volta entrato, il nero resta agganciato fino a
    // fine sessione (darkLatched): i comandi dell'operatore NON lo
    // sollevano piu' — sotto il nero il lavoro continua identico
    // (canale accessibilita'), si solleva solo per le catture
    // (grazia), per i consensi e per la sbirciata.
    // --- Remote 3.49 (SPEC-349 punto 2, Nicola 2027-01-02): la
    // SBIRCIATA diventa un INTERRUTTORE — tocco breve sulla
    // pillola: peekOn=true e il nero resta sollevato STABILE,
    // senza timer; secondo tocco: peekOn=false e il nero torna.
    // Prima (3.28) era peekUntilMs = ora + PEEK_MS: 10 s e
    // ritorno automatico — meccanismo rimosso su parola di
    // Nicola («non rendere piu' lo schermo visibile solo per
    // 10 secondi ma libero sempre... ritornasse nero solo ad
    // un altro tap della bolla»). NON e' un'uscita (le uscite
    // restano pressione 3 s e swipe).
    @Volatile
    var darkLatched: Boolean = false

    @Volatile
    var peekOn: Boolean = false

    private var blockRoot: FrameLayout? = null
    private var blockFrameView: View? = null
    private var blockPill: FrameLayout? = null
    private var darkShiftTicks: Int = 0

    // --- Remote 3.27: pillola che parla (azione richiesta + operatore) ---
    // Riferimenti alle viste della pillola per aggiornarle dal ticker:
    // punto colorato (verde = normale, ambra = serve Nicola) e titolo
    // (testo d'azione oppure «Yoghi attivo · <operatore> ·»).
    private var blockDotView: View? = null
    private var blockTitleView: TextView? = null
    private var pillShownText: String = ""

    // Ultimo stato di trasparenza ai tocchi applicato per i consensi
    // (scheda di installazione o azione richiesta): un solo punto di
    // verita' per velo/tocchi, ricalcolato dal ticker e dagli inneschi.
    private var consentPassthrough: Boolean = false

    // Ultima valutazione finestre per l'euristica consensi (3.27).
    private var lastWindowEvalAt: Long = 0L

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
                // Remote 3.27: la pillola riflette testo d'azione e
                // nome operatore (Prefs) e lo stato consensi si
                // riallinea — entro ~1 s da quando cambiano.
                refreshPillContent()
                refreshConsentVisuals()
                // Remote 3.21: a Display spento la pillola si sposta
                // di pochi dp ogni ~60 s (anti-impronta OLED: nessun
                // elemento resta mai fermo sullo stesso punto).
                if (darkMode) {
                    darkShiftTicks++
                    if (darkShiftTicks % 60 == 0) shiftPillForDark()
                }
                mainHandler.postDelayed(this, 1000)
            }
        }
        blockTicker = ticker
        mainHandler.post(ticker)
    }

    /** Micro-spostamento verticale della pillola in Display spento. */
    private fun shiftPillForDark() {
        val pill = blockPill ?: return
        val offsets = intArrayOf(6, 20, 34, 48)
        val idx = (darkShiftTicks / 60) % offsets.size
        val lp = pill.layoutParams as? FrameLayout.LayoutParams ?: return
        lp.topMargin = dpI(offsets[idx])
        pill.layoutParams = lp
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
        blockRoot = null
        blockFrameView = null
        blockPill = null
        blockDotView = null
        blockTitleView = null
        pillShownText = ""
        consentPassthrough = false
        darkMode = false
        darkLatched = false
        // Remote 3.49 (SPEC-349 punto 2): l'interruttore della
        // sbirciata si spegne con gli altri stati del nero.
        peekOn = false
        darkShiftTicks = 0
    }

    // Uscita dalla pillola (pressione 3 s o swipe): registra
    // istante e innesco e toglie subito. Etichetta neutra
    // (Remote 3.37): il tocco puo' essere iniettato o di sistema,
    // non e' detto che sia la mano di Nicola.
    private fun userExitOnMain(kind: String) {
        // Remote 3.33: azione e attivita' NON decadono piu' qui —
        // la prima uscita non e' piu' una cessione (PollService la
        // conta e riarma; la pillola deve continuare a dichiarare
        // il collaudo non finito). Decadono alla cessione vera
        // (seconda uscita) o alla chiusura sessione, lato PollService.
        tapBlockUserDismissedAt = System.currentTimeMillis()
        tapBlockExitKind = kind
        removeBlockWindowOnMain()
        tapBlockState = "OFF"
    }

    private fun dpF(v: Float): Float = v * resources.displayMetrics.density
    private fun dpI(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /**
     * Pillola della maschera (Remote 3.18, layout di Nicola
     * 2026-12-30): sta in alto all'altezza dell'orologio e contiene
     * tutte le voci — punto verde, «Yoghi attivo», durata della
     * sessione (blockDurationView, aggiornata dal ticker) e, nello
     * stato FULL, l'invito allo scorrimento. Il riempimento verde
     * sotto il contenuto mostra l'avanzamento della pressione lunga
     * di uscita. Struttura: FrameLayout [fill, riga contenuti].
     */
    private fun buildPill(full: Boolean): FrameLayout {
        val pill = FrameLayout(this)
        // Remote 3.28: pillola cliccabile via accessibilita' — un
        // ACTION_CLICK sulla pillola vale come il tocco breve fisico
        // (sbirciata), cosi' la via e' provabile anche da remoto.
        // I tocchi fisici passano dal listener di attachPillExit,
        // che li consuma: niente doppia attivazione.
        pill.isClickable = true
        pill.setOnClickListener { requestPeek() }
        pill.background = GradientDrawable().apply {
            setColor(Color.argb(222, 14, 16, 22))
            cornerRadius = dpF(24f)
        }
        val fill = View(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(90, 123, 216, 143))
                cornerRadius = dpF(24f)
            }
            visibility = View.INVISIBLE
        }
        // Remote 3.20 — CORREZIONE BANDA (campo 2026-12-30 07:02, foto
        // di Nicola): l'altezza NON deve essere MATCH_PARENT. Dentro
        // una pillola a WRAP_CONTENT, un figlio MATCH_PARENT in
        // altezza viene misurato contro tutto lo spazio offerto e la
        // pillola si gonfia a tutto schermo in verticale: il suo
        // sfondo scuro disegnava la «banda» centrale (larga quanto la
        // pillola, alta quanto lo schermo, sopra la cornice verde).
        // Altezza 0 a riposo; il passo di riempimento la porta a
        // pill.height (l'altezza vera della pillola) durante la
        // pressione.
        pill.addView(fill, FrameLayout.LayoutParams(0, 0))
        pill.tag = fill
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpI(14), dpI(7), dpI(14), dpI(7))
        }
        val dot = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(123, 216, 143))
            }
        }
        row.addView(dot, LinearLayout.LayoutParams(dpI(9), dpI(9)).apply { marginEnd = dpI(8) })
        blockDotView = dot
        // Remote 3.29 (Nicola 2026-12-30 15:29): LED e durata
        // restano FISSI in testa alla pillola; il resto (attivita'
        // o istruzione) sta nel titolo e SCORRE se supera la
        // larghezza utile. Via la scritta «scorri →»: il gesto
        // ormai e' imparato, e la pillola guadagna spazio.
        val dur = TextView(this).apply {
            text = "00:00"
            textSize = 13f
            setTextColor(Color.LTGRAY)
            setPadding(0, 0, dpI(8), 0)
        }
        row.addView(dur)
        blockDurationView = dur
        val title = TextView(this).apply {
            text = "Yoghi attivo \u00b7"
            textSize = 13.5f
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            setSelected(true)
            // Remote 3.31 (Nicola 2026-12-30 15:55): pillola LUNGA
            // come prima, non piu' corta — la fascia scorrevole usa
            // quasi tutta la larghezza (tolto il tetto stretto della
            // 3.30 che accorciava la pillola).
            maxWidth = (resources.displayMetrics.widthPixels * 0.80f).toInt()
        }
        row.addView(title)
        blockTitleView = title
        pillShownText = "Yoghi attivo \u00b7"
        pill.addView(row, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        return pill
    }

    /**
     * Uscita DALLA PILLOLA (Remote 3.18): pressione lunga
     * 3 s sulla pillola (il riempimento verde avanza) oppure
     * scorrimento sinistra -> destra rapido sulla pillola. Stesse
     * azioni della 3.13 (pulsante + fascia), trasferite nella
     * pillola in alto come da layout approvato.
     */
    private fun attachPillExit(pill: FrameLayout) {
        val fill = pill.tag as? View
        var downX = 0f
        var downAt = 0L
        var holding = false
        val release = Runnable { userExitOnMain("pressione 3 s") }
        val fillStep = object : Runnable {
            override fun run() {
                if (!holding) return
                val frac = ((System.currentTimeMillis() - downAt) / 3000f).coerceIn(0f, 1f)
                fill?.let {
                    it.visibility = View.VISIBLE
                    val lp = it.layoutParams
                    lp.width = (pill.width * frac).toInt()
                    lp.height = pill.height
                    it.layoutParams = lp
                }
                if (frac < 1f) mainHandler.postDelayed(this, 50)
            }
        }
        fun resetFill() {
            fill?.let {
                it.visibility = View.INVISIBLE
                val lp = it.layoutParams
                lp.width = 0
                lp.height = 0
                it.layoutParams = lp
            }
        }
        pill.setOnTouchListener { _, ev ->
            when (ev.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = ev.rawX
                    downAt = System.currentTimeMillis()
                    holding = true
                    mainHandler.postDelayed(release, 3000)
                    mainHandler.post(fillStep)
                    true
                }
                android.view.MotionEvent.ACTION_UP -> {
                    val dx = ev.rawX - downX
                    val dt = System.currentTimeMillis() - downAt
                    mainHandler.removeCallbacks(release)
                    holding = false
                    resetFill()
                    // Remote 3.21: soglie allargate (Nicola 2026-12-30
                    // 08:18: «lo swipe non funziona» — 40% in 800 ms
                    // era troppo fiscale): 25% della pillola in 1200 ms.
                    if (dx >= pill.width * 0.25f && dt <= 1200) {
                        userExitOnMain("swipe dx=${dx.toInt()} dt=$dt")
                    } else if (dt < 1200 && kotlin.math.abs(dx) < pill.width * 0.25f) {
                        // Remote 3.51 (SPEC-351, difetto 2): tocco =
                        // sbirciata con fascia allargata — dt < 1200 ms
                        // e |dx| sotto la soglia di scorrimento (25%
                        // della pillola, complementare all'uscita).
                        // La regola 3.28 (dt < 350 ms e |dx| < 24dp)
                        // lasciava una fascia morta: un tocco piu'
                        // lento o con piccolo scostamento non era ne'
                        // tocco ne' uscita e non succedeva niente.
                        // Le pressioni 1200-3000 ms restano inerti.
                        // (Solo a Display spento; fuori dal nero
                        // requestPeek non fa nulla.)
                        requestPeek()
                    }
                    true
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(release)
                    holding = false
                    resetFill()
                    true
                }
                else -> true
            }
        }
    }

    /** Cornice sui bordi dello schermo (Remote 3.18): doppio tratto verde. */
    private class EdgeFrameView(ctx: Context) : View(ctx) {
        private val outer = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(123, 216, 143)
            alpha = 235
            strokeWidth = 7f
        }
        private val inner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.rgb(123, 216, 143)
            alpha = 100
            strokeWidth = 3f
        }
        override fun onDraw(canvas: Canvas) {
            val r = 26f
            canvas.drawRoundRect(4f, 4f, width - 4f, height - 4f, r, r, outer)
            canvas.drawRoundRect(14f, 14f, width - 14f, height - 14f, r, r, inner)
        }
    }

    // Da chiamare SOLO sul filo principale.
    private fun buildBlockWindowOnMain(state: String) {
        val wm = getSystemService(WindowManager::class.java)
        if (state == "LIGHT") {
            // Remote 3.18: dopo 15 min resta solo la mini-pillola
            // «Yoghi attivo» con la durata; tocchi liberi.
            val pill = buildPill(full = false)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.y = dpI(6)
            wm.addView(pill, params)
            blockView = pill
            blockParams = params
            startBlockTicker()
            return
        }
        // FULL — Remote 3.19: velo scuro a TUTTO SCHERMO + cornice e
        // pillola sopra (layout di Nicola 2026-12-30 06:17: «la banda
        // scura a tutto schermo, e sopra il profilo perimetrico verde
        // come e' ora»). Nella 3.18 la radice non disegnava nulla e
        // sul campo e' comparsa una banda scura centrale di origine
        // non identificata nel codice (margini liberi, segnalazione
        // di Nicola 04:55): il velo ora e' disegnato da noi, uniforme
        // su tutto lo schermo, stesso tono della banda osservata —
        // lo schermo sotto resta leggibile (screenshot e albero) e
        // la protezione si vede ovunque. La radice resta a schermo
        // intero e toccabile: consuma i tocchi veri su tutta la
        // superficie. Cornice verde sui bordi e pillola in alto
        // all'altezza dell'orologio sono figli disegnati SOPRA il
        // velo; la pillola contiene tutte le voci e le due uscite di
        // Nicola (pressione lunga 3 s con riempimento, scorrimento
        // sulla pillola). L'operatore naviga con le azioni sui nodi
        // (click_text / click_node), che passano sotto lo strato per
        // costruzione.
        val root = FrameLayout(this).apply {
            isClickable = true
            background = GradientDrawable().apply {
                setColor(Color.argb(120, 10, 12, 18))
            }
        }
        val frame = EdgeFrameView(this)
        root.addView(frame, FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        val pill = buildPill(full = true)
        attachPillExit(pill)
        // Remote 3.21: riferimenti per il Display spento (il nero
        // agisce su radice e cornice di QUESTA finestra; la pillola
        // resta quella, uscite comprese).
        blockRoot = root
        blockFrameView = frame
        blockPill = pill
        val pillParams = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            topMargin = dpI(6)
        }
        root.addView(pill, pillParams)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        wm.addView(root, params)
        blockView = root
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

    /**
     * Sbirciata a INTERRUTTORE (Remote 3.49, SPEC-349 punto 2;
     * prima Remote 3.28: sollevamento a tempo, 10 s). A Display
     * spento, un tocco breve sulla pillola COMMUTA il nero: se
     * e' giu' lo solleva e resta sollevato STABILE, senza timer
     * — chi guarda vede cosa succede e se Yoghi sta lavorando,
     * senza uscire dalla sessione; un secondo tocco lo
     * riabbassa. Fuori dal nero non fa nulla. Registrata in
     * scatola nera con etichetta neutra (Remote 3.37): anche la
     * sbirciata puo' scattare per un tocco iniettato o di
     * sistema, non solo per un dito di Nicola — il click remoto
     * (ACTION_CLICK) richiama lo stesso listener e commuta
     * come il dito.
     */
    fun requestPeek() {
        // Remote 3.49: a sbirciata accesa il velo e' gia'
        // sollevato e darkMode e' false (la riconciliazione ha
        // applicato il velo trasparente) — il secondo tocco
        // deve poter riabbassare: si agisce se il nero e'
        // attivo OPPURE l'interruttore e' acceso. Fuori da
        // entrambi (nessun nero in questa sessione) resta
        // senza effetto, come oggi.
        if (!darkMode && !peekOn) return
        peekOn = !peekOn
        Prefs.logEvent(
            this,
            if (peekOn) "sbirciata: nero sollevato dal tocco (visibile stabile)"
            else "sbirciata: nero riabbassato dal tocco"
        )
        // Remote 3.51 (SPEC-351, difetto 1): il velo si muove SUL
        // POSTO, non al passaggio successivo del giro darkWant di
        // PollService (ritardo misurato 1-2 s). A sbirciata accesa
        // si solleva subito; a sbirciata spenta si riabbassa subito
        // solo se il contesto nero sta ancora in piedi (radice
        // presente) e non siamo nella grazia screenshot — dentro
        // la grazia si salta: alla scadenza chiude il giro. Il giro
        // resta la rete di sicurezza (darkMode == darkWant: non
        // tocca nulla).
        if (peekOn) {
            applyDarkMode(false)
        } else if (blockRoot != null &&
            System.currentTimeMillis() >= darkHoldUntilMs
        ) {
            applyDarkMode(true)
        }
    }

    /**
     * Display spento ON/OFF sulla maschera FULL esistente (Remote
     * 3.21): ON = radice NERA opaca e cornice spenta, resta accesa
     * solo la pillola con le sue uscite; OFF = velo e cornice normali.
     * Sincrono e idempotente come applyTapBlockState.
     */
    fun applyDarkMode(on: Boolean): Boolean {
        if (on == darkMode && blockRoot != null) return true
        if (Looper.myLooper() == Looper.getMainLooper()) {
            return applyDarkModeOnMain(on)
        }
        val latch = CountDownLatch(1)
        val ok = AtomicReference(false)
        mainHandler.post {
            ok.set(applyDarkModeOnMain(on))
            latch.countDown()
        }
        latch.await(5, TimeUnit.SECONDS)
        return ok.get()
    }

    // Da chiamare SOLO sul filo principale.
    private fun applyDarkModeOnMain(on: Boolean): Boolean {
        val root = blockRoot ?: run {
            darkMode = false
            return false
        }
        return try {
            if (on) {
                root.background = GradientDrawable().apply {
                    setColor(Color.BLACK)
                }
                blockFrameView?.visibility = View.GONE
            } else {
                root.background = GradientDrawable().apply {
                    setColor(Color.argb(120, 10, 12, 18))
                }
                blockFrameView?.visibility = View.VISIBLE
            }
            darkMode = on
            darkChangedAtMs = System.currentTimeMillis()
            if (on) {
                darkShiftTicks = 0
                // Remote 3.28: il nero, una volta entrato, resta
                // agganciato fino a fine sessione (vedi darkLatched).
                darkLatched = true
            }
            true
        } catch (t: Throwable) {
            lastTapBlockError =
                (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160)
            false
        }
    }

    // --- Remote 3.38: SCHEDA DI CONSENSO e PILLOLA DI ATTESA ---
    // Entrambe finestre proprie (overlay di accessibilita'), come
    // la maschera: i nodi sono visibili nell'albero; i pulsanti
    // della scheda sono cliccabili via ACTION_CLICK (click_node),
    // cosi' il collaudo P2/P3 di SPEC-338 si fa da remoto senza
    // la mano del proprietario. La pillola di attesa NO (Remote
    // 3.39): si attiva solo con una pressione vera >= 1000 ms —
    // da remoto si prova con uno swipe stazionario di pari
    // durata sulla pillola (eventi MotionEvent veri), non con
    // ACTION_CLICK.
    // Qui solo mostra/nascondi e registrazione delle risposte:
    // la macchina a stati (timeout, coda, avvio del lavoro) e'
    // di PollService, che legge i campi pubblici a ogni giro.

    /** Mostra la scheda di consenso (idempotente). */
    fun showConsentCard() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showConsentCardOnMain()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post { showConsentCardOnMain(); latch.countDown() }
        latch.await(5, TimeUnit.SECONDS)
    }

    /** Nasconde la scheda di consenso (idempotente). */
    fun hideConsentCard() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideConsentCardOnMain()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post { hideConsentCardOnMain(); latch.countDown() }
        latch.await(5, TimeUnit.SECONDS)
    }

    /** Azzera la risposta registrata (dopo che PollService l'ha letta). */
    fun clearConsentAnswer() {
        consentAnswer = ""
        consentAnsweredAt = 0L
    }

    // Da chiamare SOLO sul filo principale.
    private fun showConsentCardOnMain() {
        if (consentView != null) {
            consentCardShown = true
            return
        }
        try {
            consentAnswer = ""
            consentAnsweredAt = 0L
            val wm = getSystemService(WindowManager::class.java)
            val root = FrameLayout(this).apply {
                isClickable = true
                background = GradientDrawable().apply {
                    setColor(Color.argb(150, 6, 8, 12))
                }
            }
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.rgb(20, 23, 32))
                    cornerRadius = dpF(20f)
                }
                setPadding(dpI(24), dpI(22), dpI(24), dpI(22))
            }
            val title = TextView(this).apply {
                text = "Yoghi ha bisogno del telefono"
                textSize = 18f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            }
            card.addView(title)
            // Attivita' dichiarata dall'operatore (Prefs): dice a
            // Nicola PER COSA serve il telefono; se nessuno l'ha
            // dichiarata, testo generico onesto.
            val act = Prefs.activityText(this)
            val sub = TextView(this).apply {
                text = if (act.isNotEmpty()) act else "per un controllo"
                textSize = 14f
                setTextColor(Color.LTGRAY)
                setPadding(0, dpI(8), 0, dpI(18))
            }
            card.addView(sub)
            val yes = Button(this).apply {
                text = "S\u00cc, usa il telefono"
                textSize = 16f
                setOnClickListener { onConsentAnswerOnMain(true) }
            }
            card.addView(yes, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dpI(10) })
            val no = Button(this).apply {
                text = "NO, sto usando io"
                textSize = 16f
                setOnClickListener { onConsentAnswerOnMain(false) }
            }
            card.addView(no, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))
            val cardParams = FrameLayout.LayoutParams(
                (resources.displayMetrics.widthPixels * 0.86f).toInt(),
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply { gravity = Gravity.CENTER }
            root.addView(card, cardParams)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            wm.addView(root, params)
            consentView = root
            consentParams = params
            consentCardShown = true
        } catch (t: Throwable) {
            lastTapBlockError =
                (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160)
            consentCardShown = false
        }
    }

    // Risposta dalla scheda: si registra e la scheda scende
    // subito (riscontro immediato per chi ha toccato); PollService
    // legge consentAnswer al suo giro e governa l'esito.
    private fun onConsentAnswerOnMain(yes: Boolean) {
        if (consentAnswer.isNotEmpty()) return
        consentAnswer = if (yes) "SI" else "NO"
        consentAnsweredAt = System.currentTimeMillis()
        hideConsentCardOnMain()
    }

    // Da chiamare SOLO sul filo principale.
    private fun hideConsentCardOnMain() {
        try {
            consentView?.let { getSystemService(WindowManager::class.java).removeView(it) }
        } catch (t: Throwable) {
            // gia' rimossa dal sistema
        }
        consentView = null
        consentParams = null
        consentCardShown = false
    }

    /** Mostra la pillola di attesa «Yoghi in attesa» (idempotente). */
    fun showWaitingPill() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            showWaitingPillOnMain()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post { showWaitingPillOnMain(); latch.countDown() }
        latch.await(5, TimeUnit.SECONDS)
    }

    /** Nasconde la pillola di attesa (idempotente). */
    fun hideWaitingPill() {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            hideWaitingPillOnMain()
            return
        }
        val latch = CountDownLatch(1)
        mainHandler.post { hideWaitingPillOnMain(); latch.countDown() }
        latch.await(5, TimeUnit.SECONDS)
    }

    // Da chiamare SOLO sul filo principale.
    private fun showWaitingPillOnMain() {
        if (waitingPillView != null) {
            waitingPillShown = true
            return
        }
        try {
            val wm = getSystemService(WindowManager::class.java)
            val pill = FrameLayout(this)
            // Punto ambra: convenzione 3.27 — «serve il
            // proprietario»; qui serve il suo tocco «pronto».
            pill.background = GradientDrawable().apply {
                setColor(Color.argb(222, 14, 16, 22))
                cornerRadius = dpF(24f)
            }
            pill.isClickable = true
            pill.contentDescription = "Telefono pronto"
            // Remote 3.40 (Nicola 2026-12-31 10:54): barra di
            // caricamento della pressione, come il riempimento
            // dell'uscita sulla pillola di sessione (buildPill +
            // attachPillExit): un figlio «fill» sotto la riga,
            // 0x0 a riposo (mai MATCH_PARENT: lezione banda 3.20),
            // che durante la pressione si allarga in proporzione
            // a tempo trascorso/soglia. Stesso disegno del
            // riempimento di sessione (alpha 90, raggio 24), nel
            // colore di questa pillola: ambra come il punto
            // (convenzione 3.27, «serve il proprietario»).
            val fill = View(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.argb(90, 245, 176, 65))
                    cornerRadius = dpF(24f)
                }
                visibility = View.INVISIBLE
            }
            pill.addView(fill, FrameLayout.LayoutParams(0, 0))
            // Remote 3.39 (Nicola 2026-12-31 10:39): attivazione
            // SOLO con pressione lunga >= WAITING_PILL_PRESS_MS,
            // misurata DOWN->UP come nelle uscite della pillola
            // di sessione (attachPillExit). Un tap semplice non
            // attiva piu': pressione breve = ignorata e registrata
            // in scatola nera con la durata (attribuzione). Niente
            // OnClickListener: un ACTION_CLICK da accessibilita'
            // (click_node) NON deve attivare — serve il dito, o
            // uno swipe stazionario di pari durata.
            var pillDownAt = 0L
            var pillHolding = false
            // Passo di riempimento della barra (Remote 3.40):
            // stesso ciclo di attachPillExit — ogni 50 ms la
            // larghezza segue la frazione tempo/soglia; a soglia
            // la barra resta piena fino al rilascio.
            val fillStep = object : Runnable {
                override fun run() {
                    if (!pillHolding || pillDownAt <= 0L) return
                    val frac = ((System.currentTimeMillis() - pillDownAt) /
                        WAITING_PILL_PRESS_MS.toFloat()).coerceIn(0f, 1f)
                    fill.visibility = View.VISIBLE
                    val lp = fill.layoutParams
                    lp.width = (pill.width * frac).toInt()
                    lp.height = pill.height
                    fill.layoutParams = lp
                    if (frac < 1f) mainHandler.postDelayed(this, 50)
                }
            }
            fun resetFill() {
                fill.visibility = View.INVISIBLE
                val lp = fill.layoutParams
                lp.width = 0
                lp.height = 0
                fill.layoutParams = lp
            }
            pill.setOnTouchListener { _, ev ->
                when (ev.action) {
                    android.view.MotionEvent.ACTION_DOWN -> {
                        pillDownAt = System.currentTimeMillis()
                        pillHolding = true
                        mainHandler.post(fillStep)
                        true
                    }
                    android.view.MotionEvent.ACTION_UP -> {
                        val down = pillDownAt
                        pillDownAt = 0L
                        pillHolding = false
                        mainHandler.removeCallbacks(fillStep)
                        resetFill()
                        if (down > 0L) {
                            val dt = System.currentTimeMillis() - down
                            if (dt >= WAITING_PILL_PRESS_MS) {
                                waitingPillPressMs = dt
                                waitingPillTappedAt =
                                    System.currentTimeMillis()
                            } else {
                                Prefs.logEvent(
                                    this,
                                    "attivazione pillola ignorata: " +
                                        "pressione breve ($dt ms)"
                                )
                            }
                        }
                        true
                    }
                    android.view.MotionEvent.ACTION_CANCEL -> {
                        pillDownAt = 0L
                        pillHolding = false
                        mainHandler.removeCallbacks(fillStep)
                        resetFill()
                        true
                    }
                    else -> true
                }
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dpI(14), dpI(7), dpI(14), dpI(7))
            }
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(245, 176, 65))
                }
            }
            row.addView(dot, LinearLayout.LayoutParams(dpI(9), dpI(9)).apply {
                marginEnd = dpI(8)
            })
            val label = TextView(this).apply {
                text = "Yoghi in attesa \u2014 tieni premuto per dare il telefono"
                textSize = 13.5f
                typeface = android.graphics.Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                isSingleLine = true
                // Remote 3.40 (Nicola 2026-12-31 10:54): la
                // scritta SCORRE come il titolo della pillola di
                // sessione (buildPill): stesso marquee —
                // ellipsize MARQUEE, ripetizione infinita, vista
                // selezionata — e stesso tetto di larghezza
                // (80% dello schermo).
                ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                marqueeRepeatLimit = -1
                setSelected(true)
                maxWidth = (resources.displayMetrics.widthPixels * 0.80f).toInt()
            }
            row.addView(label)
            pill.addView(row, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ))
            // Finestra grande quanto la pillola e TOCCABILE solo
            // li': niente FLAG_NOT_TOUCHABLE, ma i tocchi fuori
            // dalla pillola cadono sulle app sotto — la pillola
            // NON blocca il telefono (SPEC-338 punto 3).
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            )
            params.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            params.y = dpI(6)
            wm.addView(pill, params)
            waitingPillView = pill
            waitingPillShown = true
        } catch (t: Throwable) {
            lastTapBlockError =
                (t.javaClass.simpleName + ": " + (t.message ?: "")).take(160)
            waitingPillShown = false
        }
    }

    // Da chiamare SOLO sul filo principale.
    private fun hideWaitingPillOnMain() {
        try {
            waitingPillView?.let { getSystemService(WindowManager::class.java).removeView(it) }
        } catch (t: Throwable) {
            // gia' rimossa dal sistema
        }
        waitingPillView = null
        waitingPillShown = false
    }

    /**
     * Remote 3.25 — MODO SCHEDA INSTALLAZIONE: mentre una sessione
     * PackageInstaller attende l'azione di Nicola (PENDING), la
     * scheda di sistema deve essere visibile e premibile: velo nero
     * sollevato e finestra antitocco trasparente ai tocchi. Cornice
     * e pillola restano disegnate (segnale «Yoghi attivo»). Alla
     * registrazione dell'esito la trasparenza si richiude e il velo
     * torna alle regole normali della riconciliazione.
     */
    @Volatile
    var installSheetMode: Boolean = false

    fun applyInstallSheetMode(on: Boolean) {
        installSheetMode = on
        if (Looper.myLooper() == Looper.getMainLooper()) refreshConsentVisuals()
        else mainHandler.post { refreshConsentVisuals() }
    }

    /**
     * Remote 3.27 — STATO CONSENSI, unico punto di verita' visivo:
     * trasparenza ai tocchi e velo sollevato valgono mentre (a) una
     * scheda di installazione attende Nicola (3.25) OPPURE (b) uno
     * stato «azione richiesta» e' attivo (pillola col testo). Nicola
     * deve VEDERE la scheda (schermo acceso: niente velo nero) e
     * poterla PREMERE (tocchi liberi); cornice e pillola restano.
     * Da chiamare sul filo principale.
     */
    private fun refreshConsentVisuals() {
        val want = installSheetMode || Prefs.actionText(this).isNotEmpty()
        if (want == consentPassthrough) return
        consentPassthrough = want
        if (want && darkMode) applyDarkModeOnMain(false)
        setBlockPassthrough(want)
    }

    /**
     * Remote 3.27 — contenuto della pillola: se un'azione e' richiesta
     * mostra il TESTO D'AZIONE col punto ambra («serve Nicola»);
     * altrimenti «Yoghi attivo» col nome di chi sta operando, se
     * impostato. Da chiamare sul filo principale (ticker, 1 s).
     */
    private fun refreshPillContent() {
        val title = blockTitleView ?: return
        val action = Prefs.actionText(this)
        if (action.isNotEmpty()) {
            if (pillShownText != action) {
                title.text = action
                blockDotView?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(245, 176, 65))
                }
                pillShownText = action
            }
            return
        }
        // Remote 3.29: se l'operatore ha dichiarato cosa sta
        // facendo, la pillola mostra quello (scorre se lungo);
        // il punto resta verde — l'ambra e' solo per le azioni.
        // Remote 3.30 (Nicola 2026-12-30 15:38): sulla pillola ci
        // sta anche LA CHAT che sta lavorando — se la targhetta
        // operatore e' impostata, segue l'attivita' nel testo
        // scorrevole («Installazione EVO · Chat Remote»).
        val activity = Prefs.activityText(this)
        if (activity.isNotEmpty()) {
            val op = Prefs.operatorLabel(this)
            val want = activity + (if (op.isNotEmpty()) " \u00b7 $op" else "")
            if (pillShownText != want) {
                title.text = want
                blockDotView?.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.rgb(123, 216, 143))
                }
                pillShownText = want
            }
            return
        }
        val label = Prefs.operatorLabel(this)
        val want = "Yoghi attivo" +
            (if (label.isNotEmpty()) " \u00b7 $label" else "") + " \u00b7"
        if (pillShownText != want) {
            title.text = want
            blockDotView?.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.rgb(123, 216, 143))
            }
            pillShownText = want
        }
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

    /**
     * Remote 3.27 — EURISTICA CONSENSI (dichiarata euristica finche'
     * non e' provata sul campo): alcune schede che attendono Nicola
     * non generano nessun segnale verso l'app — il caso guida e' il
     * gate Play Protect «Analisi dell'app consigliata» (giro YOGHI-5,
     * 2026-12-30: ~5 minuti invisibile sotto il velo). Il servizio
     * osserva i cambi di finestra: se la finestra in primo piano e'
     * di un pacchetto di sistema noto (installatore, Play Protect,
     * permessi) e contiene i testi attesi, alza da solo lo stato
     * «azione richiesta» con l'istruzione derivata; quando la
     * finestra sparisce, lo stato rientra. Non sovrascrive MAI uno
     * stato alzato dall'operatore o dall'installazione.
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val t = event.eventType
        if (t != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            t != AccessibilityEvent.TYPE_WINDOWS_CHANGED
        ) return
        // Remote 3.38: tracciamento dell'ultimo cambio finestra
        // (segnale per il cancello di consenso: la condizione
        // osservata e' keyguard sbloccato + cambio finestra entro
        // 3 minuti — vedi decideConsentGate in PollService).
        // Le finestre di Remote stessa (maschera, scheda, pillola)
        // non contano: non sono attivita' del proprietario.
        if (t == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrEmpty() && pkg != packageName) {
                lastWindowChangeAt = System.currentTimeMillis()
                lastWindowPackage = pkg
            }
            // Remote 3.41 · S2: evento «finestra» in scatola nera
            // a OGNI cambio di pacchetto in primo piano (anche
            // verso/da Remote stessa; esclusi solo i duplicati
            // consecutivi dello stesso pacchetto). L'evento dice
            // cosa il sensore ha visto: nessun nome di persona,
            // nessuna causa.
            if (!pkg.isNullOrEmpty() && pkg != lastForegroundPackage) {
                val prev = lastForegroundPackage
                lastForegroundPackage = pkg
                Prefs.logEvent(
                    this,
                    "finestra: da ${if (prev.isEmpty()) "(non noto)" else prev} a $pkg " +
                        "(sessione attiva: ${PollService.instance?.isSessionActive() ?: false}; " +
                        "visto da: sensore finestre del sistema)"
                )
            }
        }
        // Remote 3.33: il rilevatore chiamata vive anche a maschera
        // giu' (e' cosi' che vediamo la chiamata finire).
        val nowI = System.currentTimeMillis()
        if (nowI - lastIncallEvalAt >= 400) {
            lastIncallEvalAt = nowI
            mainHandler.post { updateIncallFlag() }
        }
        if (blockView == null) return // maschera giu': non e' un momento da collaudo
        val now = System.currentTimeMillis()
        if (now - lastWindowEvalAt < 400) return
        lastWindowEvalAt = now
        mainHandler.post { evaluateTopWindowForConsents() }
    }

    /** Remote 3.33: aggiorna incallWindowActive dal pacchetto in primo piano. */
    private fun updateIncallFlag() {
        val root = try {
            rootInActiveWindow
        } catch (t: Throwable) {
            null
        } ?: return
        try {
            val pkg = root.packageName?.toString() ?: return
            if (pkg == packageName) return // le nostre finestre non contano
            val incall = pkg in INCALL_PACKAGES
            if (incall != incallWindowActive) {
                incallWindowActive = incall
                Prefs.logEvent(
                    this,
                    if (incall) "chiamata in primo piano: maschera giu' (sblocco automatico)"
                    else "chiamata finita: la maschera puo' risalire se la sessione e' viva"
                )
            }
        } catch (t: Throwable) {
            // best-effort
        } finally {
            @Suppress("DEPRECATION")
            try { root.recycle() } catch (t: Throwable) { /* gia' riciclato */ }
        }
    }

    private fun evaluateTopWindowForConsents() {
        val root = try {
            rootInActiveWindow
        } catch (t: Throwable) {
            null
        } ?: return
        try {
            val topPkg = root.packageName?.toString() ?: return
            if (topPkg == packageName) return // le nostre finestre non contano
            val watched = topPkg in CONSENT_WATCH_PACKAGES
            if (!watched) {
                // La finestra osservata e' sparita: rientro solo se
                // lo stato era nostro (sorgente auto-window).
                if (Prefs.actionSource(this) == "auto-window") {
                    Prefs.clearAction(this)
                    Prefs.logEvent(this, "azione richiesta (auto): finestra consenso sparita, rientro")
                }
                return
            }
            val texts = ArrayList<String>()
            collectWindowTexts(root, texts, 0)
            val joined = texts.joinToString(" ")
            when {
                joined.contains("Play Protect") || joined.contains("Analisi dell'app") ->
                    raiseAutoWindowAction("Premi \u00abAnalizza l'app\u00bb")
                topPkg.contains("permissioncontroller") && texts.any { it.trim() == "Consenti" } ->
                    raiseAutoWindowAction("Premi \u00abConsenti\u00bb")
            }
        } catch (t: Throwable) {
            // euristica best-effort: un errore qui non deve mai
            // disturbare il servizio
        } finally {
            @Suppress("DEPRECATION")
            try { root.recycle() } catch (t: Throwable) { /* gia' riciclato */ }
        }
    }

    private fun raiseAutoWindowAction(text: String) {
        val current = Prefs.actionText(this)
        val source = Prefs.actionSource(this)
        if (current.isNotEmpty() && source != "auto-window") return // non sovrascrivere
        if (current == text) return
        Prefs.setAction(this, text, "auto-window")
        Prefs.logEvent(this, "azione richiesta (auto, euristica finestre): $text")
    }

    /** Raccolta limitata dei testi di una finestra (euristica consensi). */
    private fun collectWindowTexts(
        node: android.view.accessibility.AccessibilityNodeInfo,
        out: ArrayList<String>,
        depth: Int
    ) {
        if (out.size > 200 || depth > 12) return
        try {
            node.text?.toString()?.let { if (it.isNotBlank()) out.add(it) }
            node.contentDescription?.toString()?.let { if (it.isNotBlank()) out.add(it) }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                try {
                    collectWindowTexts(child, out, depth + 1)
                } finally {
                    @Suppress("DEPRECATION")
                    try { child.recycle() } catch (t: Throwable) { /* no-op */ }
                }
            }
        } catch (t: Throwable) {
            // nodo sparito durante la lettura: si tiene il raccolto
        }
    }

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
        // Remote 3.21: a Display spento lo scatto vedrebbe solo il
        // nero — il velo si solleva per la sola cattura (velo normale
        // e cornice) e si rimette subito dopo; la grazia
        // darkHoldUntilMs impedisce alla riconciliazione di ribuire
        // a meta' scatto.
        val liftedDark = darkMode
        if (liftedDark) {
            darkHoldUntilMs = System.currentTimeMillis() + 4000
            applyDarkMode(false)
            Thread.sleep(250)
        } else if (darkChangedAtMs > 0 &&
            System.currentTimeMillis() - darkChangedAtMs < 600
        ) {
            // Remote 3.22 — gara trovata sul campo (collaudo 3.21,
            // 2026-12-30 10:14): se il nero e' stato sollevato un
            // attimo prima (dalla riconciliazione all'arrivo del
            // comando), il fotogramma riacceso puo' non essere ancora
            // PRESENTATO quando lo scatto parte, e la foto esce nera
            // pur col sollevamento riuscito. Breve attesa di
            // assestamento anche in questo caso.
            Thread.sleep(250)
        }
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
                    if (liftedDark) applyDarkMode(true)
                    latch.countDown()
                }
            }

            override fun onFailure(errorCode: Int) {
                if (liftedDark) applyDarkMode(true)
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
        // Remote 3.19: l'apertura del passthrough e' sincrona lato app
        // (latch sul filo principale) ma il sistema applica la nuova
        // regione toccabile con un suo ritardo: senza una pausa di
        // assestamento il gesto puo' partire mentre la finestra
        // cattura ancora, e il tocco si perde (tocchi operatore
        // intermittenti sotto maschera, campo 2026-12-30). Pausa
        // breve prima dell'invio, solo a maschera attiva.
        val passthrough = isTapBlockActive()
        if (passthrough) {
            setBlockPassthrough(true)
            Thread.sleep(150)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, durationMs.coerceAtLeast(1))
        val dispatched = dispatchGesture(
            GestureDescription.Builder().addStroke(stroke).build(),
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(installSheetMode)
                    ok.set(true); latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(installSheetMode)
                    latch.countDown()
                }
            }, null
        )
        if (!dispatched) {
            if (passthrough) setBlockPassthrough(installSheetMode)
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
     * Remote 3.46 (SPEC-346): la schermata Samsung «Protezione da
     * tocchi involontari» (sensore di prossimita' coperto) e' presente?
     * La si cerca nell'albero di accessibilita' di TUTTE le finestre
     * (SystemUI inclusa, come per la vista di sblocco): un nodo il cui
     * testo o descrizione contiene «tocchi involontari», senza
     * distinzione maiuscole/minuscole. Albero vuoto o illeggibile =
     * schermata assente: il rilevamento non lancia mai eccezioni
     * fuori dal flusso.
     */
    fun isAccidentalTouchProtectionShown(): Boolean {
        fun scan(node: AccessibilityNodeInfo?, depth: Int): Boolean {
            if (node == null || depth > 25) return false
            val text = node.text?.toString()?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            if (text.contains("tocchi involontari") || desc.contains("tocchi involontari")) return true
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val found = scan(child, depth + 1)
                child.recycle()
                if (found) return true
            }
            return false
        }
        return try {
            if (scan(rootInActiveWindow, 0)) return true
            var found = false
            for (win in windows) {
                val root = win.root ?: continue
                if (scan(root, 0)) { found = true; break }
            }
            found
        } catch (e: Exception) {
            false // albero non leggibile = schermata assente (SPEC-346)
        }
    }

    /**
     * Remote 3.46 (SPEC-346): rimuove la schermata «Protezione da
     * tocchi involontari» col gesto che la schermata stessa chiede:
     * trascinamento continuo verso l'alto dall'icona del lucchetto
     * (frazioni osservate sul campo il 2027-01-01: partenza
     * (0.50, 0.62), arrivo (0.50, 0.26), ~600 ms — la rimozione
     * manuale dell'operatore con lo stesso trascinamento ha fatto
     * cadere la protezione). Ritorna true se il trascinamento e'
     * stato inoltrato e completato.
     */
    fun dismissAccidentalTouchProtection(): Boolean {
        val (w, h) = displaySize()
        if (w <= 0 || h <= 0) return false
        return swipe(w * 0.50f, h * 0.62f, w * 0.50f, h * 0.26f, 600)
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
        // Remote 3.24 (miglioramento sblocco al primo tentativo,
        // Nicola 2026-12-30 10:35): la prontezza deve essere STABILE,
        // non istantanea — la vista deve risultare pronta in due
        // rilevazioni consecutive a 150 ms di distanza (la prima
        // comparsa puo' precedere la fine dell'animazione della
        // griglia: il gesto partiva su una superficie ancora in
        // movimento e il primo punto si perdeva — tentativi doppi
        // osservati il 2026-12-29 13:32 e il 2026-12-30 10:20).
        // Poi 400 ms di assestamento (erano 250). Se la vista non
        // compare mai (superficie protetta), resta il tetto di
        // 2500 ms e si procede comunque, come prima.
        val start = System.currentTimeMillis()
        var consecutive = 0
        while (System.currentTimeMillis() - start < 2500) {
            if (isUnlockViewReady()) {
                consecutive++
                if (consecutive >= 2) {
                    Thread.sleep(400)
                    return
                }
            } else {
                consecutive = 0
            }
            Thread.sleep(150)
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
                    if (passthrough) setBlockPassthrough(installSheetMode)
                    ok.set(true); latch.countDown()
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (passthrough) setBlockPassthrough(installSheetMode)
                    latch.countDown()
                }
            }, null
        )
        if (!dispatched) {
            if (passthrough) setBlockPassthrough(installSheetMode)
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

    /**
     * Click di accessibilita' sul nodo sotto un punto (Remote 3.18).
     * Trova il nodo piu' piccolo i cui confini contengono (x, y) e
     * preme lui o il primo antenato cliccabile con ACTION_CLICK:
     * l'azione viaggia nel canale di accessibilita', non nella
     * pipeline dei tocchi, quindi passa sotto la maschera
     * antitocco senza sollevarla. Ritorna la descrizione del nodo
     * premuto, o null se in quel punto non c'e' nulla di cliccabile.
     */
    fun clickNodeAt(x: Int, y: Int): String? {
        fun smallestBounds(node: AccessibilityNodeInfo, depth: Int, acc: Rect?): Rect? {
            if (depth > 25) return acc
            var best = acc
            val b = Rect()
            node.getBoundsInScreen(b)
            if (b.contains(x, y)) {
                val area = b.width().toLong() * b.height()
                val bestArea = best?.let { it.width().toLong() * it.height() } ?: Long.MAX_VALUE
                if (area >= 1 && area < bestArea) best = Rect(b)
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                best = smallestBounds(child, depth + 1, best)
                child.recycle()
            }
            return best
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
        fun dfsClick(node: AccessibilityNodeInfo, depth: Int, target: Rect): String? {
            if (depth > 25) return null
            val b = Rect()
            node.getBoundsInScreen(b)
            if (b == target) return clickFrom(node)
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                val r = dfsClick(child, depth + 1, target)
                child.recycle()
                if (r != null) return r
            }
            return null
        }
        try {
            val active = rootInActiveWindow
            val roots = mutableListOf<AccessibilityNodeInfo>()
            if (active != null) roots.add(active)
            for (win in windows) {
                val r = win.root ?: continue
                if (r === active) continue
                roots.add(r)
            }
            for (root in roots) {
                val target = smallestBounds(root, 0, null) ?: continue
                val r = dfsClick(root, 0, target)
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
