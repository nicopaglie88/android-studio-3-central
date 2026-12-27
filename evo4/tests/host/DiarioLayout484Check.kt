import it.evoluzione.evo4.data.model.*
import it.evoluzione.evo4.ui.diario.*
import it.evoluzione.evo4.ui.foodchat.*

/** Passo 484: nuovo layout Diario — (a) riconoscimento pasto+alimento+quantita' dal testo
 *  (esempio guida «postworkout 50g farina avena», quantita' mai richiesta una seconda volta),
 *  (b) riepilogo a 6 pasti con somme per pasto e giornata, (c) nessun blocco informativo iniziale in chat. */
fun main() {
    // sei pasti, ordine fisso
    check(MEAL_TYPES.map { it.second } == listOf("Colazione", "Postworkout", "Pranzo", "Spuntino", "Cena", "Prenanna")) { "sei pasti in ordine: $MEAL_TYPES" }
    check(createMeal("u1", "2026-12-24", "postworkout") != null && createMeal("u2", "2026-12-24", "prenanna") != null) { "nuovi tipi creabili" }

    // (a) esempio guida di Nicola
    val catalog = listOf(FoodItemRecord("Farina avena", 100.0, "g", 370.0, 13.0, 60.0, 7.0, null, null))
    val parsed = parseFoodChatWithMeal("postworkout 50g farina avena", catalog)
    check(parsed.mealType == "postworkout" && !parsed.mealMissing) { "pasto riconosciuto: $parsed" }
    check(parsed.statusText.contains("Postworkout")) { "stato dichiara il pasto: ${parsed.statusText}" }
    check(parsed.parse.lines.size == 1) { "una riga alimento: ${parsed.parse.lines}" }
    val line = parsed.parse.lines.single()
    check(line.requestedName.contains("farina", true) && line.quantityG == 50.0) { "alimento+quantita': $line" }
    check(!line.quantityWasProposed) { "quantita' scritta da Nicola: mai proposta/ri-richiesta" }
    check(line.found && Math.abs((line.caloriesKcal ?: 0.0) - 185.0) < 0.001) { "valori scalati su 50 g: ${line.caloriesKcal}" }

    // pasto assente: chiesto esplicitamente, mai indovinato
    val noMeal = parseFoodChatWithMeal("50g farina avena", catalog)
    check(noMeal.mealType == null && noMeal.mealMissing && noMeal.statusText.contains("per quale pasto")) { "pasto mancante chiesto: $noMeal" }
    // pasto fissato dalla Lista pasti: non si riconosce dal testo
    val fixed = parseFoodChatWithMeal("50g farina avena", catalog, fixedMealType = "dinner")
    check(fixed.mealType == "dinner" && !fixed.mealMissing) { "pasto fissato: $fixed" }
    // parola chiave dentro una parola piu' lunga non vale
    check(detectMealInText("cenare 100g riso").mealType == null) { "confine di parola rispettato" }
    check(detectMealInText("Prenanna: 200g yogurt").mealType == "prenanna") { "prenanna riconosciuta" }

    // (b) riepilogo a 6 pasti con somme da voci reali
    var breakfast = createMeal("m1", "2026-12-24", "breakfast")!!
    breakfast = addItem(breakfast, "Riso basmati", 200.0, "g", 316.0, 8.0, 64.0, 4.0)
    var post = createMeal("m2", "2026-12-24", "postworkout")!!
    post = addItem(post, "Farina avena", 50.0, "g", 185.0, 7.0, 30.0, 4.0)
    val diary = DayDiary("2026-12-24", listOf(post, breakfast))
    val st = buildDiario("2026-12-24", diary, null)
    check(st.summary.size == 6 && st.summary.map { it.mealType } == MEAL_TYPES.map { it.first }) { "sei slot in ordine fisso" }
    check(st.summary[0].totalsText.startsWith("316 kcal") && st.summary[1].totalsText.startsWith("185 kcal")) { "somme per pasto: ${st.summary.map { it.totalsText }}" }
    check(st.summary[2].isEmpty && st.summary[5].isEmpty) { "slot vuoti dichiarati" }
    check(st.dayTotalText.startsWith("501 kcal")) { "totale giornata 501: ${st.dayTotalText}" }
    val emptyDay = buildDiario("2026-12-24", DayDiary("2026-12-24", emptyList()), null)
    check(emptyDay.summary.size == 6 && emptyDay.summary.all { it.isEmpty } && emptyDay.dayTotalText.startsWith("0 kcal")) { "giornata vuota: sei slot vuoti onesti" }

    // (c) nessun blocco informativo iniziale; fonti solo nel pannello
    check(CHAT_INITIAL_TEXTS.none { it.contains("Database integrato") || it.contains("milioni") }) { "testi iniziali senza muro informativo: $CHAT_INITIAL_TEXTS" }
    check(CHAT_INITIAL_TEXTS.contains("Database e fonti ›")) { "link alle fonti presente in testata" }
    check(CHAT_SOURCES_PANEL_LINES.size == 5 && CHAT_SOURCES_PANEL_LINES[0].contains("privato") && CHAT_SOURCES_PANEL_LINES[1].contains("Open Food Facts") && CHAT_SOURCES_PANEL_LINES[4].contains("Gemini") && CHAT_SOURCES_PANEL_LINES[4].contains("Testo")) { "pannello fonti completo (anche Gemini testo, lotto 666): $CHAT_SOURCES_PANEL_LINES" }
    println("DiarioLayout484Check OK")
}
