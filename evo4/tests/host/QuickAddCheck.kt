import it.evoluzione.evo4.navigation.QuickAddAction
import it.evoluzione.evo4.ui.home.*

/**
 * Verifica host foglio inserimento rapido «+» — forma RIDOTTA
 * (lotto 952, sezione B, scheda n. 24): catalogo 2 voci, Misura e
 * Acqua (sola acqua), entrambe con destinazione reale
 * (Misura->misura, Acqua->acqua). Pasto e Allenamento fuori dal
 * menu' per decisione di Nicola 2026-12-29.
 */
fun main() {
    check(QUICK_ADD_ENTRIES.map { it.action } == listOf(
        QuickAddAction.MISURA, QuickAddAction.ACQUA,
    )) { "ordine ridotto: ${QUICK_ADD_ENTRIES.map { it.action }}" }
    check(QUICK_ADD_ENTRIES.map { it.action.label } == listOf("Misura", "Acqua")) {
        "label ridotte: ${QUICK_ADD_ENTRIES.map { it.action.label }}"
    }
    check(QUICK_ADD_TITLE == "Inserimento rapido") { "titolo: $QUICK_ADD_TITLE" }

    check(quickAddRoute(QuickAddAction.MISURA) == "misura") { "misura -> misura" }
    check(quickAddRoute(QuickAddAction.ACQUA) == "acqua") { "acqua -> acqua" }

    val available = QUICK_ADD_ENTRIES.filter { it.available }
    check(available.map { it.route } == listOf("misura", "acqua")) {
        "attive reali 2/2: $available"
    }
    check(QUICK_ADD_ENTRIES.all { it.statusText.isNotBlank() }) { "stato sempre dichiarato" }
    check(QUICK_ADD_ENTRIES.none { it.statusText.contains("nota") }) { "nessuna nota nel menu' ridotto" }

    println("QuickAddCheck OK: catalogo ridotto 2 voci Misura->misura, Acqua->acqua, attive 2/2")
}
