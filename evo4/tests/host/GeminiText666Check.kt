import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.*
import java.io.File

/**
 * Lotti 666+667 (richiesta di Nicola del 2026-12-27 01:00:
 * «GEMINI ANCHE SULLA CHAT TESTO»).
 * 666 = logica pura: richiesta solo-testo, parser onesto,
 * ancoraggio delle voci al catalogo (i valori li danno SOLO
 * database privato/storico e Open Food Facts: il prompt non li
 * chiede e il parser scarta quelli che arrivassero comunque).
 * 667 = cablaggio nel ViewModel (verifica sul sorgente, come i
 * check 650/656/664): Gemini prima, analisi locale invariata
 * come ripiego.
 * Frasi di prova: forme vere del Diario di Nicola (pasti con
 * quantita' in testa/coda, correzioni in linguaggio libero,
 * «postworkout 50g farina avena», alimento non risolvibile).
 */
fun check666(cond: Boolean, msg: String) { if (!cond) throw AssertionError("666: $msg") }

private fun geminiReply(innerJson: String): String =
    """{"candidates":[{"content":{"parts":[{"text":"${innerJson.replace("\\", "\\\\").replace("\"", "\\\"")}"}]},"finishReason":"STOP"}]}"""

fun main() {
    // Catalogo minimo con valori noti (per 100 g).
    val catalog = listOf(
        FoodItemRecord("Pollo", 100.0, "g", 110.0, 23.0, 0.0, 2.0, null, null),
        FoodItemRecord("Riso", 100.0, "g", 130.0, 2.7, 28.0, 0.3, null, null),
        FoodItemRecord("Yogurt greco", 100.0, "g", 97.0, 9.0, 4.0, 5.0, null, null),
        FoodItemRecord("Farina avena", 100.0, "g", 389.0, 13.0, 66.0, 7.0, null, null),
    )

    // --- Richiesta: solo testo, uscita JSON, mai valori chiesti ---
    val req = buildGeminiTextRequestJson("a pranzo ho mangiato 200 grammi di pollo e 100 di riso")!!
    check666(req.contains("200 grammi di pollo"), "il messaggio di Nicola va nella richiesta")
    check666(req.contains("responseMimeType"), "uscita JSON forzata")
    check666(!req.contains("inlineData"), "nessuna immagine nella rotta testo")
    // Lotto 796 (E64, decisione di Nicola 2026-12-27 22:27): asserzione
    // aggiornata — la regola 666 «mai valori da Gemini» e' SUPERATA:
    // il prompt ora chiede i valori per 100 g come STIMA dichiarata,
    // utilizzabile solo con la spunta di conferma (GeminiProponeE64Check).
    check666(GEMINI_TEXT_PROMPT.contains("STIME dichiarate"), "il prompt chiede i valori come stime dichiarate (E64)")
    check666(buildGeminiTextRequestJson("   ") == null, "testo vuoto = nessuna chiamata")
    check666(buildGeminiTextRequestJson(null) == null, "testo assente = nessuna chiamata")

    // --- Frase vera 1: pranzo libero, due voci risolvibili ---
    val r1 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Pollo","grammi":200},{"nome":"Riso","grammi":100}]}"""))
    check666(r1.status == GeminiTextStatus.FOUND, "frase 1 FOUND, era ${r1.status}")
    check666(r1.items.size == 2 && r1.items[0].grams == 200.0, "voci e grammi della frase 1: ${r1.items}")
    val a1 = applyGeminiTextItems(r1.items, catalog)
    check666(a1.lines.size == 2 && a1.lines.all { it.found }, "frase 1: entrambe ancorate al database")
    check666(kotlin.math.abs((a1.lines[0].caloriesKcal ?: -1.0) - 220.0) < 0.001,
        "pollo 200 g = 220 kcal DAL DATABASE (110/100 g): ${a1.lines[0].caloriesKcal}")
    check666(a1.statusText.startsWith("Interpretato da Gemini:"), "fonte dichiarata: ${a1.statusText}")
    check666(a1.statusText.contains("valori dal tuo database"), "ancoraggio dichiarato")

    // --- Frase vera 2: correzione in linguaggio libero + aggiunta senza quantita' ---
    // «no, il pollo erano 150 grammi non 200, e aggiungi uno yogurt»:
    // Gemini applica la correzione (150 vince) e lo yogurt resta
    // senza grammi -> proposta 100 g dichiarata, come in locale.
    val r2 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Pollo","grammi":150},{"nome":"Yogurt greco","grammi":null}]}"""))
    val a2 = applyGeminiTextItems(r2.items, catalog)
    check666(a2.lines[0].quantityG == 150.0 && !a2.lines[0].quantityWasProposed, "correzione applicata: 150 g non proposti")
    check666(a2.lines[1].quantityG == 100.0 && a2.lines[1].quantityWasProposed, "senza quantita': proposta 100 g dichiarata")

    // --- Frase vera 3: postworkout compatto ---
    val r3 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Farina avena","grammi":50}]}"""))
    val a3 = applyGeminiTextItems(r3.items, catalog)
    check666(a3.lines.single().found && kotlin.math.abs((a3.lines.single().caloriesKcal ?: -1.0) - 194.5) < 0.001,
        "farina avena 50 g = 194,5 kcal dal database")

    // --- Prodotto NON risolvibile: nessun valore, mai inventato ---
    val r4 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Lasagna della nonna","grammi":300}]}"""))
    val a4 = applyGeminiTextItems(r4.items, catalog)
    check666(a4.lines.single().per100 == null && a4.lines.single().caloriesKcal == null,
        "non risolvibile = riga senza valori (seguira' Open Food Facts con conferma)")
    check666(a4.statusText.contains("Open Food Facts"), "percorso dichiarato per i non trovati")

    // --- Valori spacciati da Gemini: SCARTATI per costruzione ---
    val r5 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Pollo","grammi":100,"kcal":999,"proteine_g":99}]}"""))
    val a5 = applyGeminiTextItems(r5.items, catalog)
    check666(kotlin.math.abs((a5.lines.single().caloriesKcal ?: -1.0) - 110.0) < 0.001,
        "kcal 999 di Gemini ignorate: valgono le 110 del database")

    // --- Mai-nomi e voci sporche: scartate voce per voce ---
    val r6 = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"foto","grammi":200},{"nome":"","grammi":10},{"nome":"Riso","grammi":-5},{"nome":"Riso","grammi":80}]}"""))
    check666(r6.items.size == 2 && r6.items[0].name == "Riso" && r6.items[0].grams == null && r6.items[1].grams == 80.0,
        "foto/nome vuoto scartati; grammi negativi = quantita' assente (proposta dichiarata, come in locale): ${r6.items}")
    val onlyRef = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"questo","grammi":200}]}"""))
    check666(onlyRef.status == GeminiTextStatus.NO_ITEMS, "solo riferimenti = NO_ITEMS (rientrano i rami foto/riferimento locali)")

    // --- Esiti onesti: il ViewModel scende in locale, senza blocchi ---
    check666(parseGeminiTextResponse(null).status == GeminiTextStatus.NETWORK_ERROR, "null = NETWORK_ERROR")
    check666(parseGeminiTextResponse("""{"error":{"code":400,"message":"x"}}""").status == GeminiTextStatus.API_ERROR, "error = API_ERROR")
    check666(parseGeminiTextResponse("non json").status == GeminiTextStatus.UNREADABLE, "non JSON = UNREADABLE")
    check666(parseGeminiTextResponse(geminiReply("""{"voci":[]}""")).status == GeminiTextStatus.NO_ITEMS, "voci vuote = NO_ITEMS")

    // --- 667: cablaggio nel ViewModel (sorgente) ---
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    check666(vm.contains("tryGeminiText(text, fixedMealType)"), "analyze() tenta Gemini sul testo")
    check666(vm.indexOf("if (tryGeminiText(text, fixedMealType)) return") <
        vm.indexOf("private fun analyzeLocal"), "Gemini PRIMA, locale come ripiego dichiarato")
    // Lotto 767 (E49): asserzione aggiornata (classe test obsoleto,
    // stantia dal 747/E48 «solo Gemini»): l'analisi locale resta nel
    // codice per gli altri percorsi ma il testo NON vi ripiega piu'
    // come analisi visibile; tryGeminiText dichiara l'esito distinto.
    check666(vm.contains("private fun analyzeLocal") && vm.contains("parseFoodChatWithMeal(text, catalog, fixedMealType)"),
        "analisi locale presente nel codice, invariata")
    check666(!vm.substringAfter("private fun tryGeminiText").substringBefore("private fun analyzeLocal").contains("analyzeLocal("),
        "dal 747 il testo non ripiega in locale come analisi visibile")
    check666(vm.contains("GeminiTextStatus.FOUND") && vm.contains("applyGeminiTextItems(result.items, catalog)"),
        "esito FOUND ancorato al catalogo nel ViewModel")
    val geminiBranch = vm.substringAfter("private fun tryGeminiText").substringBefore("private fun analyzeLocal")
    check666(!geminiBranch.contains("kcal"), "nel ramo Gemini-testo non entra nessun valore nutrizionale")
    println("GeminiText666Check OK")
}
