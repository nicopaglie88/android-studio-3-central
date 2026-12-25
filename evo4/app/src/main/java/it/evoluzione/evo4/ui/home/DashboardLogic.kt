package it.evoluzione.evo4.ui.home

import kotlin.math.roundToLong

/**
 * Pagina DASHBOARD (lotto 582, decisioni di Nicola del 2026-12-25
 * 15:04–15:33; mockup approvato «07-Dashboard-EVO4.png»):
 * - si apre dal tasto CENTRALE della barra inferiore, che diventa
 *   un cerchio verde con icona riepilogo ed etichetta «Dashboard»
 *   (il vecchio «+» centrale sparisce dalla barra);
 * - UNA sola facciata, nessuno scorrimento: Aggiorna, allenamento
 *   attivo, BILANCIO (delta atteso), macro a confronto, Peso/Passi/
 *   Distanza, minuti attivi a sole icone, Salute·Sonno compatto;
 * - l'inserimento manuale vive SOLO come ultima voce della barra
 *   scorrevole, «+ Inserisci» dopo «Altro» (scelta finale di Nicola
 *   15:33): nessun pulsante flottante, nessuna pressione lunga.
 * Logica pura, verificabile su host; la schermata rende solo questo.
 */
object DashboardLogic {
    const val ROUTE: String = "dashboard"
    const val LABEL: String = "Dashboard"
    const val INSERT_LABEL: String = "+ Inserisci"

    /** Colori icone minuti attivi fissati da Nicola (2026-12-25 15:31). */
    const val CARDIO_ICON_HEX: String = "#E5484D"
    const val STRENGTH_ICON_HEX: String = "#2FCE7E"

    /** Etichetta del delta atteso: negativo = deficit, positivo = surplus, zero = in pari. */
    fun deltaTag(deltaKcal: Double?): String = when {
        deltaKcal == null -> "N/D"
        deltaKcal < 0 -> "DEFICIT ATTESO"
        deltaKcal > 0 -> "SURPLUS ATTESO"
        else -> "IN PARI"
    }

    /** Testo del delta: segno esplicito e «kcal»; null = «N/D». */
    fun deltaText(deltaKcal: Double?): String =
        deltaKcal?.let { fmtSignedKcal(it) } ?: "N/D"

    /** Frazione barra macro [0,1]; obiettivo nullo/negativo = nessuna barra (0). */
    fun macroFraction(takenG: Double, goalG: Int): Float =
        if (goalG <= 0) 0f else (takenG / goalG).toFloat().coerceIn(0f, 1f)

    /** Riga macro: «assunti / obiettivo g». */
    fun macroText(takenG: Double, goalG: Int): String =
        "${takenG.roundToLong()} / $goalG g"

    // ---- Dashboard dinamica MIX2 (lotto 592, approvata 2026-12-25 18:30) ----

    /** Colori macro dentro il Bilancio (mockup 11): proteine/carboidrati/grassi. */
    const val PROTEIN_HEX: String = "#4DA3E8"
    const val CARBS_HEX: String = "#E8B54D"
    const val FAT_HEX: String = "#B07FE8"

    /**
     * Percentuale dell'anello Bilancio: consumate finora / presunte
     * fine giornata, 0-100 intero. Motore assente o presunto non
     * positivo = null (anello non disegnato, mai una percentuale inventata).
     */
    fun ringPercent(soFarKcal: Double?, projectedKcal: Double?): Int? {
        if (soFarKcal == null || projectedKcal == null || projectedKcal <= 0) return null
        return (soFarKcal / projectedKcal * 100).toInt().coerceIn(0, 100)
    }

    /** Frazione barra confronto nel Bilancio [0,1] rispetto al presunto. */
    fun vsFraction(valueKcal: Double?, projectedKcal: Double?): Float {
        if (valueKcal == null || projectedKcal == null || projectedKcal <= 0) return 0f
        return (valueKcal / projectedKcal).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Chip delta peso 7 giorni dalla sparkline esistente (TrendSparkline):
     * disponibile solo con sparkline disponibile (>=3 pesate) e delta
     * calcolabile; formato del mockup 11, es. «▼ −0,6 kg in 7 giorni».
     * Calo = freccia giu' (verde in schermata), aumento = freccia su'.
     */
    fun weightDeltaChipText(spark: WeekSparkline?): String? {
        val d = spark?.takeIf { it.available }?.deltaKg?.let { kotlin.math.round(it * 10) / 10 } ?: return null
        val arrow = when { d < -0.05 -> "▼"; d > 0.05 -> "▲"; else -> "■" }
        val sign = when { d > 0 -> "+"; d < 0 -> "−"; else -> "" }
        val absText = kotlin.math.abs(d).toString().replace('.', ',')
            .let { if (it.contains(',')) it.trimEnd('0').trimEnd(',') else it }
        return "$arrow $sign$absText kg in 7 giorni"
    }

    /** Il calo di peso e' l'esito positivo della chip (verde); l'aumento no. */
    fun weightDeltaIsDrop(spark: WeekSparkline?): Boolean =
        (spark?.deltaKg ?: 0.0) < -0.05

    /** Minuti attivi per icona: assente = «—», mai i minuti di un altro giorno. */
    fun minutesText(min: Double?): String = min?.let { "${it.roundToLong()}′" } ?: "—"

    /** Blocchi della facciata: ognuno porta al suo dettaglio (spec. approvata). */
    enum class Block { ACTIVE_WORKOUT, BALANCE, WEIGHT, STEPS, DISTANCE, ACTIVE_MINUTES, HEALTH_SLEEP }

    /**
     * Rotta di navigazione per blocco: BILANCIO -> Diario (assunte/macro),
     * Peso -> Misura (dettaglio corpo/pesate), Passi e Distanza -> Oggi
     * (sezione ATTIVITA' della Home), allenamento e minuti -> Allenamento,
     * Salute-Sonno -> dettaglio andamento. Rotte gia' gestite dal
     * contenitore (barNavigate), nessuna rotta inventata.
     */
    fun tapRouteFor(block: Block): String = when (block) {
        Block.ACTIVE_WORKOUT -> "allenamento"
        Block.BALANCE -> "diario"
        Block.WEIGHT -> "misura"
        Block.STEPS -> "oggi"
        Block.DISTANCE -> "oggi"
        Block.ACTIVE_MINUTES -> "allenamento"
        Block.HEALTH_SLEEP -> "andamento"
    }
}
