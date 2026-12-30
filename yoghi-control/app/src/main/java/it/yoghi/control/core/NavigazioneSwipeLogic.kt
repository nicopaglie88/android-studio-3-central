package it.yoghi.control.core

/**
 * L-SWIPE (richiesta Nicola 2026-12-30 16:36) — logica pura della
 * navigazione con swipe tra le sezioni della barra.
 *
 * Semantica = scheda 38 di EVO, approvata:
 * - swipe SINISTRA = sezione successiva;
 * - swipe DESTRA = sezione precedente;
 * - STOP AI BORDI: alla prima/ultima sezione il gesto non fa nulla
 *   (niente giro completo / wraparound);
 * - la barra sotto resta la via principale e sempre allineata:
 *   questa logica calcola solo la destinazione, lo stato della
 *   sezione corrente resta unico in YoghiApp.
 */
object NavigazioneSwipeLogic {

    /** Soglia minima del gesto (dp) perché conti come swipe di sezione. */
    const val SOGLIA_DP: Float = 72f

    /**
     * Indice di destinazione, o null se il gesto deve restare senza
     * effetto (bordo raggiunto, indice fuori intervallo, una sola
     * sezione). [versoSinistra] = dito verso sinistra = successiva.
     */
    fun destinazione(
        indiceCorrente: Int,
        totaleSezioni: Int,
        versoSinistra: Boolean,
    ): Int? {
        if (totaleSezioni <= 1) return null
        if (indiceCorrente !in 0 until totaleSezioni) return null
        return if (versoSinistra) {
            if (indiceCorrente < totaleSezioni - 1) indiceCorrente + 1 else null
        } else {
            if (indiceCorrente > 0) indiceCorrente - 1 else null
        }
    }

    /** Il trascinamento accumulato supera la soglia di sezione. */
    fun superaSoglia(totalePx: Float, sogliaPx: Float): Boolean =
        kotlin.math.abs(totalePx) >= sogliaPx
}
