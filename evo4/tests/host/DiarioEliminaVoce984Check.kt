import it.evoluzione.evo4.ui.diario.*

/**
 * Test di regressione E101 (lotto 984, metodo N — scritto PRIMA della
 * correzione): «Elimina voce» nel dettaglio pasto del Diario eliminava
 * la singola voce a tap singolo, stessa classe distruttiva senza
 * conferma di T6-35 («Rimuovi pasto», lotto 917). Regola: il primo tap
 * ARMA soltanto quella voce, il secondo tap sulla STESSA voce esegue;
 * un tap su un'altra voce arma quella e non esegue nulla; le etichette
 * dicono lo stato.
 */
fun main() {
    check(itemRemovalAction(null, "lunch:0") == MealRemovalAction.ARM) { "primo tap arma" }
    check(itemRemovalAction("lunch:0", "lunch:0") == MealRemovalAction.EXECUTE) { "secondo tap stessa voce esegue" }
    check(itemRemovalAction("lunch:0", "lunch:1") == MealRemovalAction.ARM) { "altra voce ri-arma" }
    check(itemRemovalAction("lunch:0", "dinner:0") == MealRemovalAction.ARM) { "voce di altro pasto ri-arma" }
    check(itemRemovalLabel(null, "lunch:0") == "Elimina voce") { "etichetta base" }
    check(itemRemovalLabel("lunch:1", "lunch:0") == "Elimina voce") { "etichetta altra voce non armata" }
    check(itemRemovalLabel("lunch:0", "lunch:0") == "Confermi? Tocca ancora per eliminare") { "etichetta armata: ${itemRemovalLabel("lunch:0", "lunch:0")}" }
    println("DiarioEliminaVoce984Check OK")
}
