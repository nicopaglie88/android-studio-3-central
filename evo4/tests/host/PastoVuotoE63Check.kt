// Lotto 797 (E63, fuga T6-11, metodo N): test di regressione del
// blocco anti-pasto-vuoto e delle micro-copie Diario.
// T6-11 (chat 6 sulla 1017): una proposta con TUTTI i cibi senza
// valori poteva chiudersi in un pasto vuoto da 0 kcal negli
// Storici. Ora: blocco esplicito dedicato al salvataggio.
import it.evoluzione.evo4.ui.foodchat.FoodChatLine
import it.evoluzione.evo4.ui.foodchat.allLinesWithoutValues
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.chatTotalsText
import it.evoluzione.evo4.ui.foodchat.emptyMealBlockText

fun main() {
    val noValues = listOf(
        FoodChatLine("ignoto uno", 100.0, false, null),
        FoodChatLine("ignoto due", 50.0, false, null))
    check(allLinesWithoutValues(noValues)) { "tutte senza valori" }
    check(!allLinesWithoutValues(emptyList())) { "vuoto non e' «tutte senza valori»" }
    val emptySave = buildChatMeal("id4", "2026-12-27", "lunch", noValues)
    check(emptySave.meal == null) { "pasto vuoto mai creato" }
    check(emptySave.statusText == emptyMealBlockText(noValues)) {
        "testo di blocco dedicato: ${emptySave.statusText}" }
    check(emptyMealBlockText(noValues).contains("NON salvato")) {
        "blocco esplicito: ${emptyMealBlockText(noValues)}" }
    // Accordo singolare/plurale (micro-copia chat 6).
    check(chatTotalsText(listOf(FoodChatLine("ignoto", 100.0, false, null))).contains("1 cibo senza valori")) {
        "singolare" }
    check(chatTotalsText(noValues).contains("2 cibi senza valori")) { "plurale" }
    // Micro-copie a sorgente: «Quantità» con accento nella chat Diario.
    val screen = java.io.File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    check(screen.contains("Quantità dal messaggio")) { "copia Quantità dal messaggio" }
    check(screen.contains("Text(\"Quantità g\")")) { "copia Quantità g" }
    check(!screen.contains("Quantita' dal messaggio") && !screen.contains("Quantita' g")) {
        "nessuna copia senza accento residua nella chat" }
    println("PastoVuotoE63Check OK")
}
