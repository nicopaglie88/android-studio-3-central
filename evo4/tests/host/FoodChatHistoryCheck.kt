import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.foodchat.*

/**
 * Verifica host CORREZIONE CHAT ALIMENTI (passo 361, collaudo reale
 * 2026-12-23 15:04): (A) il catalogo integrato nasce dallo storico
 * backend REALE (38 pasti 2026-11-20→2026-12-14, 75 voci, 44 alimenti
 * distinti — conteggi verificati via SQL sul backend): fixture con i
 * nomi veri lunghi del backend («Riso bianco basmati cotto al vapore»)
 * e la query breve di Nicola («riso») deve trovarlo per contenimento;
 * (B) flusso web Open Food Facts: proposta in attesa (mai pronta da
 * sola), conferma -> pronta e nuovo alimento da salvare, rifiuto ->
 * nessun valore trattenuto.
 */
fun main() {
    // Fixture dalla forma reale del backend (valori letti via SQL il 2026-12-23).
    val risoBasmati = FoodItemRecord("Riso bianco basmati cotto al vapore", 230.0, "g", 269.1, null, null, null, null, null)
    val risoNero = FoodItemRecord("Riso nero integrale precotto", 125.0, "g", 263.75, null, null, null, null, null)
    val albume = FoodItemRecord("Albume Esselunga", 200.0, "g", 88.0, 20.4, 1.8, 0.0, null, "Esselunga")
    val meals = listOf(
        FoodMealRecord("h1", "2026-11-20", "lunch", "chat", null, null, listOf(risoBasmati, albume)),
        FoodMealRecord("h2", "2026-12-14", "lunch", "chat", null, null, listOf(risoNero)),
    )
    val catalog = buildIntegratedCatalog(meals, emptyList())
    check(catalog.size == 3) { "catalogo storico: attesi 3 alimenti distinti, ottenuti ${catalog.size}: $catalog" }

    // La foto del collaudo: Nicola scrive «riso» — deve trovarlo (contenimento).
    val parse = parseFoodChat("200 g riso", catalog)
    check(parse.lines.size == 1 && parse.lines[0].found) { "«riso» deve trovare lo storico: $parse" }
    check(parse.lines[0].caloriesKcal != null && parse.lines[0].caloriesKcal!! > 0.0) { "kcal scalate: ${parse.lines[0]}" }

    // (B) Cibo assente: proposta web in attesa, NON pronta, fuori dal pasto.
    val missing = parseFoodChat("150 g quinoa andina", catalog)
    check(missing.lines.size == 1 && !missing.lines[0].found) { "quinoa assente: $missing" }
    val offQuinoa = FoodItemRecord("Quinoa", 100.0, "g", 368.0, 14.1, 64.2, 6.1, 7.0, null)
    val pending = withWebProposal(missing.lines[0], offQuinoa)
    check(!pending.ready && pending.caloriesKcal == null) { "proposta in attesa non deve dare valori: $pending" }
    check(pending.statusText.contains("PROPOSTI")) { "stato proposta dichiarata: ${pending.statusText}" }
    val mealPending = buildChatMeal("w1", "2026-12-23", "lunch", listOf(pending))
    check(mealPending.meal == null && mealPending.newFoods.isEmpty()) { "in attesa: niente pasto ne' salvataggi: $mealPending" }

    // Conferma: pronta, entra nel pasto e tra i nuovi alimenti da salvare.
    val confirmed = confirmWebProposal(pending)
    check(confirmed.ready && Math.abs(confirmed.caloriesKcal!! - 552.0) < 0.1) { "confermata scalata 150 g: $confirmed" }
    val mealOk = buildChatMeal("w2", "2026-12-23", "lunch", listOf(confirmed.copy(saveToDb = true))) // lotto 748: creazione in DB solo con spunta
    check(mealOk.meal != null && mealOk.newFoods.size == 1 && mealOk.newFoods[0].foodName == "Quinoa") { "pasto+nuovo alimento: $mealOk" }
    // E la volta dopo si trova nel catalogo locale senza rete.
    val saved = mergeChatFoods(emptyList(), mealOk.newFoods)
    val catalog2 = buildIntegratedCatalog(meals, saved)
    check(parseFoodChat("quinoa", catalog2).lines[0].found) { "dopo il salvataggio la quinoa si trova senza rete" }

    // Rifiuto: nessun valore trattenuto, riga di nuovo non pronta.
    val rejected = rejectWebProposal(pending)
    check(!rejected.ready && rejected.webProposal == null && rejected.webPer100 == null) { "rifiuto pulito: $rejected" }

    // Proposta web su riga gia' trovata = ignorata (il database vince sulla rete).
    val foundLine = parse.lines[0]
    check(withWebProposal(foundLine, offQuinoa) == foundLine) { "trovata nel db: la rete non sovrascrive" }

    println("FoodChatHistoryCheck OK: catalogo dallo storico reale (riso trovato per contenimento), proposta web in attesa/confermata/rifiutata con salvataggio locale")
}
