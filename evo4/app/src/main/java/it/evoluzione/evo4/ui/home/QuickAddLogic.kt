package it.evoluzione.evo4.ui.home

import it.evoluzione.evo4.navigation.QuickAddAction

/**
 * Logica pura del foglio di inserimento rapido del «+» (SPEC-HOME §2.8) —
 * nessuna dipendenza Compose/Android, verificabile su host. Forma
 * RIDOTTA (lotto 952, sezione B del dossier unico, scheda n. 24,
 * decisione di Nicola 2026-12-29): restano solo Misura e Acqua —
 * - Pasto tolto (il pasto si inserisce dal Diario e dalla sua chat);
 * - Allenamento tolto (si avvia dalla sezione Allenamento);
 * - Acqua ridotta alla SOLA acqua (la nota libera esce dal menu':
 *   nessun contenitore note nel backend, mai presentata come voce);
 * - Misura tenuta: schermata Misura (pesata reale su daily weight_kg);
 *   Acqua -> stessa schermata con aggiunta acqua reale su daily
 *   water_liters.
 */
data class QuickAddEntry(
    val action: QuickAddAction,
    val route: String?,
    val statusText: String,
) {
    val available: Boolean get() = route != null
}

val QUICK_ADD_ENTRIES: List<QuickAddEntry> = listOf(
    QuickAddEntry(QuickAddAction.MISURA, "misura", "Registra la pesata di oggi"),
    QuickAddEntry(QuickAddAction.ACQUA, "acqua", "Registra l'acqua di oggi"),
)

const val QUICK_ADD_TITLE: String = "Inserimento rapido"

/** Rotta reale per un'azione, o null se l'azione non e' ancora disponibile. */
fun quickAddRoute(action: QuickAddAction): String? =
    QUICK_ADD_ENTRIES.firstOrNull { it.action == action }?.route
