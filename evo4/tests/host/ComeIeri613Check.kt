import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.data.model.FoodMealRecord
import it.evoluzione.evo4.ui.foodchat.buildChatMeal
import it.evoluzione.evo4.ui.foodchat.buildComeIeriLines
import it.evoluzione.evo4.ui.foodchat.chatTotalKcal
import it.evoluzione.evo4.ui.foodchat.detectComeIeri

/** Lotto 613 (E16, SPEC-06 «come ieri»): «colazione come ieri» propone
 *  le voci ESATTE dello stesso pasto di ieri (nomi, quantita', valori),
 *  pronte da salvare; ieri vuoto = dichiarato, mai inventato; testo
 *  normale mai intercettato; voci senza quantita' in g/ml o senza kcal
 *  non copiate e dichiarate; il pasto costruito dalle righe copia ha
 *  gli stessi totali del pasto di ieri. */
fun main() {
    fun item(name: String, qty: Double?, unit: String?, kcal: Double?, p: Double?, c: Double?, f: Double?) =
        FoodItemRecord(name, qty, unit, kcal, p, c, f, null, null)
    fun meal(type: String, items: List<FoodItemRecord>) =
        FoodMealRecord("id-$type", "2026-12-25", type, "app", null, null, items)

    val breakfast = meal("breakfast", listOf(
        item("Yogurt greco", 150.0, "g", 90.0, 15.0, 6.0, 0.5),
        item("Pane integrale", 60.0, "g", 150.0, 5.0, 28.0, 1.8),
    ))
    val lunch = meal("lunch", listOf(
        item("Petto di pollo", 200.0, "g", 330.0, 62.0, 0.0, 7.0),
    ))
    val yesterday = listOf(breakfast, lunch)

    // (a) riconoscimento: pasto dal testo, per tutti i tipi parola chiave
    check(detectComeIeri("colazione come ieri").let { it.isRequest && it.mealType == "breakfast" }) { "detect colazione" }
    check(detectComeIeri("Pranzo come ieri!").let { it.isRequest && it.mealType == "lunch" }) { "detect pranzo" }
    check(detectComeIeri("come ieri").let { it.isRequest && it.mealType == null }) { "detect solo frase" }
    check(!detectComeIeri("200g pollo e riso").isRequest) { "testo normale non intercettato" }
    check(!detectComeIeri("ieri ho mangiato pollo").isRequest) { "ieri senza «come» non intercettato" }

    // (b) copia esatta: nomi, quantita', valori e totale del pasto di ieri
    val r = buildComeIeriLines(yesterday, "breakfast")
    check(r.yesterdayHadMeal && r.skippedItems == 0 && r.lines.size == 2) { "copia colazione: $r" }
    check(r.lines[0].requestedName == "Yogurt greco" && r.lines[0].quantityG == 150.0) { "riga 1 nome/qta" }
    check(kotlin.math.abs((r.lines[0].caloriesKcal ?: -1.0) - 90.0) < 0.001) { "riga 1 kcal esatte: ${r.lines[0].caloriesKcal}" }
    check(kotlin.math.abs((r.lines[1].proteinG ?: -1.0) - 5.0) < 0.001) { "riga 2 proteine esatte" }
    check(kotlin.math.abs(chatTotalKcal(r.lines) - breakfast.totalCaloriesKcal) < 0.001) { "totale uguale a ieri" }
    check(r.lines.all { it.ready && !it.quantityWasProposed }) { "righe pronte, quantita' vere non proposte" }

    // (c) solo il pasto chiesto: il pranzo non porta la colazione
    val rl = buildComeIeriLines(yesterday, "lunch")
    check(rl.lines.size == 1 && rl.lines[0].requestedName == "Petto di pollo") { "copia solo pranzo" }

    // (d) ieri vuoto = dichiarato onesto, nessuna riga
    val empty = buildComeIeriLines(yesterday, "dinner")
    check(!empty.yesterdayHadMeal && empty.lines.isEmpty() && empty.statusText.contains("non hai registrato nulla")) { "ieri vuoto dichiarato: ${empty.statusText}" }

    // (e) voci non copiabili onestamente: saltate e dichiarate
    val weird = meal("snack", listOf(
        item("Barretta", 1.0, "pz", 180.0, 10.0, 20.0, 6.0),
        item("Succo", 200.0, "ml", 90.0, 1.0, 21.0, 0.0),
        item("Senza kcal", 50.0, "g", null, null, null, null),
    ))
    val rw = buildComeIeriLines(listOf(weird), "snack")
    check(rw.lines.size == 1 && rw.lines[0].requestedName == "Succo" && rw.skippedItems == 2) { "skip onesti: $rw" }
    check(rw.statusText.contains("non copiate")) { "skip dichiarati nello stato" }

    // (f) giro completo: dalle righe copia si costruisce il pasto di oggi
    //     con gli stessi valori del pasto di ieri
    val built = buildChatMeal("new-id", "2026-12-26", "breakfast", r.lines)
    check(built.meal != null && built.excludedLines.isEmpty()) { "pasto costruito dalla copia" }
    check(kotlin.math.abs((built.meal!!.totalCaloriesKcal) - breakfast.totalCaloriesKcal) < 0.001) { "totale pasto copiato = ieri" }
    check(built.meal.items.map { it.foodName } == listOf("Yogurt greco", "Pane integrale")) { "voci pasto copiato" }

    println("ComeIeri613Check OK")
}
