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
