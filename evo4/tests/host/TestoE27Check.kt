import it.evoluzione.evo4.data.model.FoodItemRecord
import it.evoluzione.evo4.ui.foodchat.*
import java.io.File

/**
 * Lotti 685+686 (E27, rilievo di Nicola sulla 938, 2026-12-27
 * 07:41: «Inserito e non preso»). Frase ESATTA del rilievo:
 * «Skyr lidl 25g proteine 200g post workout» nel pannello
 * Colazione.
 * Diagnosi (FRONTI E27): (a) il percorso locale spezzava la
 * frase in due righe con le quantita' scambiate («skyr lidl»
 * 25 g + «proteine» 200 g, totale 0); (b) il layout rende
 * stato e righe dentro la card, sopra il campo — regolare;
 * (c) il percorso Gemini-testo (quello reale sul telefono) non
 * pubblicava alcuno stato prima/durante la chiamata e il corpo
 * della coroutine non era protetto fuori dai try/catch
 * puntuali: invio muto o perso in silenzio.
 * 686 = i descrittori nutrizionali non sono alimenti.
 * 685 = attesa pubblicata subito + ripiego locale su qualsiasi
 * eccezione della coroutine (verifica sul sorgente del VM,
 * come i check 650/656/664/667).
 */
fun checkE27(cond: Boolean, msg: String) { if (!cond) throw AssertionError("E27: $msg") }

private fun geminiReply(innerJson: String): String =
    """{"candidates":[{"content":{"parts":[{"text":"${innerJson.replace("\\", "\\\\").replace("\"", "\\\"")}"}]},"finishReason":"STOP"}]}"""

fun main() {
    val phrase = "Skyr lidl 25g proteine 200g post workout"
    val catalog = listOf(
        FoodItemRecord("Pollo", 100.0, "g", 110.0, 23.0, 0.0, 2.0, null, null),
        FoodItemRecord("Riso", 100.0, "g", 130.0, 2.7, 28.0, 0.3, null, null),
    )

    // --- 686: frase ESATTA, percorso locale, pasto fissato Colazione ---
    val local = parseFoodChatWithMeal(phrase, catalog, "breakfast")
    checkE27(local.parse.lines.size == 1,
        "frase esatta: UNA riga attesa, erano ${local.parse.lines.map { it.requestedName to it.quantityG }}")
    val line = local.parse.lines.single()
    checkE27(line.requestedName == "skyr lidl", "nome del prodotto intero: «${line.requestedName}»")
    checkE27(line.quantityG == 200.0 && !line.quantityWasProposed,
        "la quantita' vera e' 200 g (non i 25 g del descrittore): ${line.quantityG}")
    checkE27(!line.found, "skyr non e' nel catalogo di prova: riga non trovata, percorso OFF/manuale")
    checkE27(local.mealType == "breakfast" && !local.mealMissing, "pasto fissato Colazione rispettato")

    // --- 686: forme varianti del descrittore ---
    val v1 = parseFoodChat("200g skyr lidl 25g proteine", catalog)
    checkE27(v1.lines.size == 1 && v1.lines[0].quantityG == 200.0,
        "descrittore in coda: ${v1.lines.map { it.requestedName to it.quantityG }}")
    val v2 = parseFoodChat("skyr 200g proteine 25g", catalog)
    checkE27(v2.lines.size == 1 && v2.lines[0].quantityG == 200.0,
        "descrittore nutriente-prima: ${v2.lines.map { it.requestedName to it.quantityG }}")
    val v3 = parseFoodChat("skyr lidl 25 g di proteine 200 g", catalog)
    checkE27(v3.lines.size == 1 && v3.lines[0].quantityG == 200.0,
        "descrittore con «di» e unita' staccata: ${v3.lines.map { it.requestedName to it.quantityG }}")
    checkE27(stripNutrientDescriptors("proteine in polvere 25g") == "proteine in polvere 25g",
        "prodotto vero «proteine in polvere» non toccato")

    // --- 686: regressioni — le forme ordinarie restano identiche ---
    val reg = parseFoodChat("200g pollo 100g riso", catalog)
    checkE27(reg.lines.size == 2 && reg.lines.all { it.found },
        "forma ordinaria invariata: ${reg.lines.map { it.requestedName to it.quantityG }}")
    checkE27(reg.lines[0].quantityG == 200.0 && reg.lines[1].quantityG == 100.0, "quantita' ordinarie invariate")

    // --- Percorso Gemini sulla frase esatta (risposta simulata) ---
    val r = parseGeminiTextResponse(geminiReply("""{"voci":[{"nome":"Skyr Lidl","grammi":200}]}"""))
    checkE27(r.status == GeminiTextStatus.FOUND && r.items.single().grams == 200.0, "Gemini: voce e quantita' giuste")
    val applied = applyGeminiTextItems(r.items, catalog)
    checkE27(applied.lines.size == 1 && applied.lines[0].quantityG == 200.0 && !applied.lines[0].found,
        "Gemini ancorato: una riga 200 g non trovata (OFF a seguire)")
    checkE27(GEMINI_TEXT_PROMPT.contains("NON e' un alimento"),
        "il prompt dichiara che la quantita' di un nutriente non e' un alimento")

    // --- 685: attesa visibile e protezioni sul sorgente del ViewModel ---
    checkE27(geminiAnalyzingText().isNotBlank() && geminiAnalyzingText().contains("corso"),
        "testo di attesa dichiarato: «${geminiAnalyzingText()}»")
    val vm = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatViewModel.kt").readText()
    val geminiFun = vm.substringAfter("private fun tryGeminiText").substringBefore("private fun analyzeLocal")
    val attesaIdx = geminiFun.indexOf("geminiAnalyzingText()")
    val launchIdx = geminiFun.indexOf("viewModelScope.launch")
    checkE27(attesaIdx >= 0 && launchIdx > attesaIdx,
        "lo stato di attesa si pubblica PRIMA di lanciare la coroutine")
    checkE27(geminiFun.indexOf("_state.value = current()", attesaIdx) in attesaIdx..launchIdx,
        "la pubblicazione dell'attesa e' immediata, non dentro la coroutine")
    val catchIdx = geminiFun.indexOf("catch (e: Exception)")
    checkE27(catchIdx > launchIdx && geminiFun.indexOf("analyzeLocal(text, fixedMealType)", catchIdx) > catchIdx,
        "qualsiasi eccezione della coroutine scende nell'analisi locale: mai un invio muto")
    checkE27(geminiFun.contains("CancellationException"),
        "la cancellazione resta distinta (non mascherata da ripiego)")

    println("TestoE27Check OK")
}
