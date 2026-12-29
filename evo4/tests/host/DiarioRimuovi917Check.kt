import it.evoluzione.evo4.ui.diario.*

/**
 * Test di regressione T6-35 (lotto 917, metodo N — scritto PRIMA della
 * correzione): «Rimuovi pasto» a tap singolo eliminava il pasto vero
 * (Pranzo di Nicola, collaudo chat 6 sulla 1118). Regola: il primo tap
 * ARMA soltanto quel pasto (nessuna eliminazione), il secondo tap sullo
 * STESSO pasto esegue; un tap su un altro pasto arma quello e non
 * esegue nulla; senza canRemove nessun tap ha effetto; le etichette
 * dicono lo stato («Confermi? Tocca ancora…» solo sul pasto armato).
 */
fun main() {
    // Primo tap: arma, non elimina
    check(mealRemovalAction(null, "lunch", true) == MealRemovalAction.ARM) { "primo tap arma" }
    // Secondo tap sullo stesso pasto: esegue
    check(mealRemovalAction("lunch", "lunch", true) == MealRemovalAction.EXECUTE) { "secondo tap esegue" }
    // Tap su altro pasto mentre uno e' armato: arma il nuovo, non esegue
    check(mealRemovalAction("lunch", "dinner", true) == MealRemovalAction.ARM) { "altro pasto ri-arma" }
    // Pasto non rimovibile (vuoto/senza backend): nessun effetto
    check(mealRemovalAction(null, "lunch", false) == MealRemovalAction.IGNORE) { "non rimovibile ignorato" }
    check(mealRemovalAction("lunch", "lunch", false) == MealRemovalAction.IGNORE) { "armato ma non rimovibile ignorato" }
    // Etichette oneste
    check(mealRemovalLabel(null, "lunch") == "Rimuovi pasto") { "etichetta base" }
    check(mealRemovalLabel("dinner", "lunch") == "Rimuovi pasto") { "etichetta altro pasto non armato" }
    check(mealRemovalLabel("lunch", "lunch") == "Confermi? Tocca ancora per rimuovere") { "etichetta armata: ${mealRemovalLabel("lunch", "lunch")}" }
    println("DiarioRimuovi917Check OK")
}
