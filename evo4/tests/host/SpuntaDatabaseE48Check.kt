// Lotto 748 (E48-b, direttiva di Nicola 2026-12-27 17:23): la creazione
// nel database locale avviene SOLO con la spunta «salva nel database»
// attiva sulla riga (default OFF). Il pasto si salva in entrambi i casi.
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.manualPer100Food
import it.evoluzione.evo4.ui.foodchat.parseFoodChat
import it.evoluzione.evo4.ui.foodchat.withManualValues

fun main() {
    val parse = parseFoodChat("150 g quinoa andina", emptyList())
    check(parse.lines.size == 1 && !parse.lines[0].found) { "base non trovata: $parse" }
    val manual = manualPer100Food("Quinoa andina", 368.0, 14.0, 64.0, 6.0)!!
    val line = withManualValues(parse.lines[0], manual)
    check(!line.saveToDb) { "spunta default OFF: $line" }

    val off = buildChatMeal("e48a", "2026-12-27", "lunch", listOf(line))
    check(off.meal != null && off.meal!!.items.size == 1) { "pasto salvato anche senza spunta: $off" }
    check(off.newFoods.isEmpty()) { "senza spunta NESSUNA creazione in DB: ${off.newFoods}" }
    check(!off.statusText.contains("nuovi alimenti salvati")) { "stato onesto senza spunta: ${off.statusText}" }

    val on = buildChatMeal("e48b", "2026-12-27", "lunch", listOf(line.copy(saveToDb = true)))
    check(on.meal != null && on.newFoods.size == 1 && on.newFoods[0].foodName == "Quinoa andina") {
        "con spunta la voce entra in DB una volta: ${on.newFoods}" }
    println("SpuntaDatabaseE48Check OK")
}
