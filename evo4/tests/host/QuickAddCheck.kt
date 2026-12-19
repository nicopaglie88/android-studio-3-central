import it.evoluzione.evo4.navigation.QuickAddAction
import it.evoluzione.evo4.ui.home.*

/**
 * Verifica host foglio inserimento rapido «+» (SPEC-HOME §2.8): catalogo
 * 4 voci in ordine SPEC, tutte con destinazione reale (Pasto->diario,
 * Misura->misura, Allenamento->allenamento, Acqua/nota->acqua); la nota
 * libera resta dichiarata non disponibile nello stato della voce acqua.
 */
fun main() {
    check(QUICK_ADD_ENTRIES.map { it.action } == listOf(
        QuickAddAction.PASTO, QuickAddAction.MISURA, QuickAddAction.ALLENAMENTO, QuickAddAction.ACQUA_NOTA,
    )) { "ordine SPEC: ${QUICK_ADD_ENTRIES.map { it.action }}" }
    check(QUICK_ADD_ENTRIES.map { it.action.label } == listOf("Pasto", "Misura", "Allenamento", "Acqua/nota")) {
        "label SPEC: ${QUICK_ADD_ENTRIES.map { it.action.label }}"
    }
    check(QUICK_ADD_TITLE == "Inserimento rapido") { "titolo: $QUICK_ADD_TITLE" }

    check(quickAddRoute(QuickAddAction.PASTO) == "diario") { "pasto -> diario" }
    check(quickAddRoute(QuickAddAction.MISURA) == "misura") { "misura -> misura" }
    check(quickAddRoute(QuickAddAction.ALLENAMENTO) == "allenamento") { "allenamento -> allenamento" }
    check(quickAddRoute(QuickAddAction.ACQUA_NOTA) == "acqua") { "acqua/nota -> acqua" }

    val available = QUICK_ADD_ENTRIES.filter { it.available }
    check(available.map { it.route } == listOf("diario", "misura", "allenamento", "acqua")) {
        "attive reali 4/4: $available"
    }
    val acqua = QUICK_ADD_ENTRIES.first { it.action == QuickAddAction.ACQUA_NOTA }
    check(acqua.statusText.contains("nota libera non ancora disponibile")) {
        "nota onesta nella voce acqua: ${acqua.statusText}"
    }
    check(QUICK_ADD_ENTRIES.all { it.statusText.isNotBlank() }) { "stato sempre dichiarato" }

    println("QuickAddCheck OK: catalogo 4 voci SPEC in ordine, attive 4/4 Pasto->diario, Misura->misura, Allenamento->allenamento, Acqua/nota->acqua, nota libera dichiarata non disponibile")
}
