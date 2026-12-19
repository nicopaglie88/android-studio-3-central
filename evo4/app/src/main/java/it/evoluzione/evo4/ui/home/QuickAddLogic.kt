package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.navigation.QuickAddAction

/**
 * Logica pura del foglio di inserimento rapido del «+» (SPEC-HOME §2.8) —
 * nessuna dipendenza Compose/Android, verificabile su host. Regole:
 * - voci e ordine sono quelli SPEC: Pasto · Misura · Allenamento · Acqua/nota;
 * - una voce e' attiva SOLO se esiste una destinazione reale che la completa:
 *   Pasto -> Diario (aggiunta pasto reale su Room), Allenamento -> sezione
 *   Allenamento (avvio/ripresa seduta reale), Misura -> schermata Misura
 *   (pesata reale su daily weight_kg), Acqua/nota -> stessa schermata con
 *   aggiunta acqua reale su daily water_liters;
 * - la NOTA libera resta non disponibile (nessun contenitore note nel
 *   backend): la voce Acqua/nota lo dichiara nel suo stato e la schermata
 *   lo ribadisce — mai presentata come funzionante.
 */
data class QuickAddEntry(
    val action: QuickAddAction,
    val route: String?,
    val statusText: String,
) {
    val available: Boolean get() = route != null
}

val QUICK_ADD_ENTRIES: List<QuickAddEntry> = listOf(
    QuickAddEntry(QuickAddAction.PASTO, "diario", "Aggiungi un pasto nel Diario di oggi"),
    QuickAddEntry(QuickAddAction.MISURA, "misura", "Registra la pesata di oggi"),
    QuickAddEntry(QuickAddAction.ALLENAMENTO, "allenamento", "Avvia o riprendi un allenamento"),
    QuickAddEntry(QuickAddAction.ACQUA_NOTA, "acqua", "Registra l'acqua di oggi · nota libera non ancora disponibile"),
)

const val QUICK_ADD_TITLE: String = "Inserimento rapido"

/** Rotta reale per un'azione, o null se l'azione non e' ancora disponibile. */
fun quickAddRoute(action: QuickAddAction): String? =
    QUICK_ADD_ENTRIES.firstOrNull { it.action == action }?.route
