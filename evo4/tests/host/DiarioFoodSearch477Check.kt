import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.diario.diarioItemFill
import it.evoluzione.evo4.ui.diario.diarioSearchStatusText
import it.evoluzione.evo4.ui.diario.diarioShouldSearchWeb
import it.evoluzione.evo4.ui.foodchat.OffSearchStatus

/**
 * Passo 477 (B) — ricerca alimenti nel modulo «Aggiungi voce» del
 * Diario: rete solo se il locale non trova nulla; compilazione campi
 * scalata sulla quantita' scritta; stati onesti distinti.
 */
fun main() {
    val per100 = FoodItemRecord(foodName = "Riso", quantity = 100.0, quantityUnit = "g",
        caloriesKcal = 360.0, proteinG = 7.0, carbohydrateG = 80.0, fatG = 1.0, fiberG = null, brand = null)

    // Rete automatica SOLO a locale vuoto.
    check(!diarioShouldSearchWeb(listOf(per100))) { "locale con risultati: niente rete" }
    check(diarioShouldSearchWeb(emptyList())) { "locale vuoto: la rete parte in automatico" }

    // Compilazione con quantita' scritta (200 g): valori scalati x2.
    val fill200 = diarioItemFill(per100, 200.0)
    check(fill200.scaledToQuantity && fill200.kcal == 720.0 && fill200.proteinG == 14.0 &&
        fill200.carbsG == 160.0 && fill200.fatG == 2.0) { "scalatura su 200 g: $fill200" }
    // Senza quantita': valori per 100 g, non scalati.
    val fill100 = diarioItemFill(per100, null)
    check(!fill100.scaledToQuantity && fill100.kcal == 360.0 && fill100.carbsG == 80.0) { "per 100 g: $fill100" }
    // Quantita' non valida (0): trattata come assente, mai divisione/scalatura assurda.
    check(!diarioItemFill(per100, 0.0).scaledToQuantity) { "quantita' 0 = per 100 g" }
    // Valori assenti restano assenti, mai inventati.
    val partial = FoodItemRecord(foodName = "X", quantity = 100.0, quantityUnit = "g", caloriesKcal = 100.0, proteinG = null, carbohydrateG = null, fatG = null, fiberG = null, brand = null)
    val fillP = diarioItemFill(partial, 50.0)
    check(fillP.kcal == 50.0 && fillP.proteinG == null && fillP.fatG == null) { "assenti restano null: $fillP" }

    // Stati onesti: rete guasta MAI «non trovato»; vuoto distinto da rete.
    val netText = diarioSearchStatusText("riso", 0, OffSearchStatus.NETWORK_ERROR, 0)
    check(netText.contains("NON e' un")) { "rete guasta dichiarata, mai non trovato: $netText" }
    val emptyText = diarioSearchStatusText("riso", 0, OffSearchStatus.EMPTY, 0)
    check(emptyText.contains("Nessun risultato") && !emptyText.contains("connessione")) { "vuoto onesto: $emptyText" }
    val localText = diarioSearchStatusText("riso", 3, null, 0)
    check(localText.contains("3 risultati")) { "locale trovato dichiarato: $localText" }
    val webText = diarioSearchStatusText("riso", 0, OffSearchStatus.OK, 5)
    check(webText.contains("5 risultati")) { "web trovato dichiarato: $webText" }

    println("DiarioFoodSearch477Check OK")
}
