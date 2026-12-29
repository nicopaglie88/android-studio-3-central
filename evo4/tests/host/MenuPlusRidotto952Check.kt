import it.evoluzione.evo4.navigation.QuickAddAction
import it.evoluzione.evo4.ui.home.QUICK_ADD_ENTRIES
import it.evoluzione.evo4.ui.home.quickAddRoute
import java.io.File

/**
 * Lotto 952 (sezione B, dossier unico, scheda n. 24): menu' «+» ridotto.
 * Restano solo Misura e Acqua (sola acqua, niente nota); Pasto e
 * Allenamento fuori dal menu' e dall'enum delle azioni.
 */
fun main() {
    check(QUICK_ADD_ENTRIES.map { it.action } == listOf(QuickAddAction.MISURA, QuickAddAction.ACQUA)) {
        "catalogo ridotto Misura+Acqua: ${QUICK_ADD_ENTRIES.map { it.action }}"
    }
    check(QUICK_ADD_ENTRIES.map { it.action.label } == listOf("Misura", "Acqua")) {
        "label ridotte: ${QUICK_ADD_ENTRIES.map { it.action.label }}"
    }
    check(quickAddRoute(QuickAddAction.MISURA) == "misura") { "misura -> misura" }
    check(quickAddRoute(QuickAddAction.ACQUA) == "acqua") { "acqua -> acqua" }
    check(QUICK_ADD_ENTRIES.all { it.available }) { "entrambe le voci attive con rotta reale" }
    check(QUICK_ADD_ENTRIES.none { it.statusText.contains("nota") }) {
        "nessuna menzione della nota nel menu' ridotto: ${QUICK_ADD_ENTRIES.map { it.statusText }}"
    }
    val nav = File("app/src/main/java/it/evoluzione/evo4/navigation/EvoNav.kt").readText()
    val enumBody = nav.substringAfter("enum class QuickAddAction").substringBefore("}")
    check(!enumBody.contains("PASTO")) { "PASTO fuori dall'enum QuickAddAction" }
    check(!enumBody.contains("ALLENAMENTO")) { "ALLENAMENTO fuori dall'enum QuickAddAction" }
    check(!enumBody.contains("ACQUA_NOTA")) { "ACQUA_NOTA rinominato: resta la sola acqua" }
    println("MenuPlusRidotto952Check OK: menu' «+» ridotto a Misura + Acqua (sola acqua), Pasto/Allenamento rimossi")
}
