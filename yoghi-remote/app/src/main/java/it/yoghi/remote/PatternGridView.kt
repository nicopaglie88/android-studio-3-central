package it.yoghi.remote

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Griglia 3x3 per disegnare il segno di sblocco (Remote 3.1).
 *
 * Nicola disegna il segno col dito: la vista registra la sequenza degli
 * indici punto (0..8, riga per riga dall'alto a sinistra) e la consegna a
 * [onPatternComplete] al sollevamento del dito. Come sulla schermata di
 * blocco vera, muovendosi tra due punti allineati il punto intermedio non
 * ancora toccato viene aggiunto da solo (es. 0 -> 2 aggiunge 1, 0 -> 8
 * aggiunge 4): cosi' la sequenza registrata e' quella che il sistema si
 * aspetta. La vista non conserva nulla dopo la consegna: la custodia e'
 * di PinStore, cifrata.
 */
class PatternGridView(ctx: Context) : View(ctx) {

    var onPatternComplete: ((IntArray) -> Unit)? = null

    private val selected = mutableListOf<Int>()
    private var fingerX = -1f
    private var fingerY = -1f
    private var tracking = false

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(120, 180, 255)
        strokeWidth = 10f
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(160, 160, 160)
        style = Paint.Style.FILL
    }
    private val dotSelectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(120, 180, 255)
        style = Paint.Style.FILL
    }

    init {
        layoutParams = android.widget.LinearLayout.LayoutParams(
            android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 720
        )
        setBackgroundColor(Color.rgb(32, 32, 32))
    }

    /** Centri dei 9 punti in coordinate vista; lato = min(larghezza, altezza). */
    private fun centers(): Array<Pair<Float, Float>> {
        val side = min(width, height).toFloat()
        val offX = (width - side) / 2f
        val offY = (height - side) / 2f
        val step = side / 3f
        return Array(9) { i ->
            val col = i % 3
            val row = i / 3
            Pair(offX + step * (col + 0.5f), offY + step * (row + 0.5f))
        }
    }

    private fun hitRadius(): Float = min(width, height) / 9f

    /** Punto il cui centro e' entro il raggio dal dito, o -1. */
    private fun hitDot(x: Float, y: Float): Int {
        val centers = centers()
        val r = hitRadius()
        for (i in centers.indices) {
            val dx = x - centers[i].first
            val dy = y - centers[i].second
            if (sqrt(dx * dx + dy * dy) <= r) return i
        }
        return -1
    }

    /**
     * Punto intermedio allineato tra a e b (griglia 3x3), o -1 se non c'e':
     * stessa riga/colonna a distanza 2, o diagonale principale/anti a
     * distanza 2 (centro indice 4).
     */
    private fun intermediate(a: Int, b: Int): Int {
        val ax = a % 3; val ay = a / 3
        val bx = b % 3; val by = b / 3
        val dx = bx - ax; val dy = by - ay
        if ((abs(dx) == 2 && dy == 0) || (abs(dy) == 2 && dx == 0) ||
            (abs(dx) == 2 && abs(dy) == 2)
        ) {
            return (ax + bx) / 2 + 3 * ((ay + by) / 2)
        }
        return -1
    }

    private fun addDot(dot: Int) {
        if (dot in selected) return
        val last = selected.lastOrNull()
        if (last != null) {
            val mid = intermediate(last, dot)
            if (mid >= 0 && mid !in selected) selected.add(mid)
        }
        selected.add(dot)
    }

    fun clearPattern() {
        selected.clear()
        tracking = false
        fingerX = -1f; fingerY = -1f
        invalidate()
    }

    /** Sequenza corrente (copia), per controlli locali della schermata. */
    fun currentSequence(): IntArray = selected.toIntArray()

    /**
     * La griglia vive dentro la ScrollView delle Impostazioni (Remote 3.2):
     * senza questo blocco la ScrollView intercetta il gesto per scorrere la
     * pagina, la sequenza si interrompe dopo 1-2 punti e la registrazione
     * fallisce con «Segno troppo corto». All'ACTION_DOWN chiediamo a tutta
     * la catena dei genitori, fino alla ScrollView inclusa, di NON
     * intercettare il tocco finche' il dito non si solleva; all'UP/CANCEL
     * rilasciamo il blocco. Cosi' l'intero disegno resta alla griglia.
     */
    private fun setParentsDisallowIntercept(disallow: Boolean) {
        var p: android.view.ViewParent? = parent
        while (p != null) {
            p.requestDisallowInterceptTouchEvent(disallow)
            if (p is android.widget.ScrollView) break
            p = (p as? View)?.parent ?: break
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                setParentsDisallowIntercept(true)
                selected.clear()
                tracking = true
                fingerX = event.x; fingerY = event.y
                val dot = hitDot(event.x, event.y)
                if (dot >= 0) addDot(dot)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!tracking) return false
                fingerX = event.x; fingerY = event.y
                val dot = hitDot(event.x, event.y)
                if (dot >= 0) addDot(dot)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                setParentsDisallowIntercept(false)
                if (!tracking) return false
                tracking = false
                fingerX = -1f; fingerY = -1f
                val seq = selected.toIntArray()
                invalidate()
                if (seq.isNotEmpty()) onPatternComplete?.invoke(seq)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centers = centers()
        // tratti tra i punti selezionati, in ordine
        for (i in 0 until selected.size - 1) {
            val a = centers[selected[i]]
            val b = centers[selected[i + 1]]
            canvas.drawLine(a.first, a.second, b.first, b.second, linePaint)
        }
        // tratto "vivo" dal'ultimo punto al dito
        if (tracking && selected.isNotEmpty() && fingerX >= 0) {
            val a = centers[selected.last()]
            canvas.drawLine(a.first, a.second, fingerX, fingerY, linePaint)
        }
        val r = hitRadius() * 0.32f
        for (i in centers.indices) {
            canvas.drawCircle(
                centers[i].first, centers[i].second, r,
                if (i in selected) dotSelectedPaint else dotPaint
            )
        }
    }
}
