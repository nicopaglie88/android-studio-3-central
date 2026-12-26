import it.evoluzione.evo4.ui.diario.*
import java.io.File

/**
 * Lotti 661+662 — CORREZIONI DI NICOLA SULLA 924 (2026-12-26 23:02):
 * (1) scelta del pasto con ELENCO A SCOMPARSA nel pannello: sei pasti
 *     in ordine fisso, preimpostato sul pasto aperto, cambiabile da
 *     li' (codice valido = nuovo pasto; codice sconosciuto = nessun
 *     cambio, mai un pasto inventato);
 * (2) RIPRISTINO fotocamera diretta e microfono nel pannello:
 *     fotocamera che scatta in app (TakePicture+FileProvider) e
 *     analizza con lo stesso percorso della galleria, microfono per
 *     la dettatura vocale nel campo testo, accanto a galleria e
 *     codice a barre;
 * (3) misura tocchi aggiornata: i due flussi ripristinati (fotocamera,
 *     voce) sono misurati e accorciati come gli altri; i flussi 658
 *     restano invariati (il cambio pasto e' fuori dai flussi base).
 */
fun main() {
    fun check(cond: Boolean, msg: String) { if (!cond) throw AssertionError(msg) }

    // (1) elenco a scomparsa: opzioni = i sei pasti, ordine fisso
    val options = panelMealOptions()
    check(options == MEAL_TYPES, "le opzioni dell'elenco sono i sei pasti in ordine fisso")
    check(options.map { it.second } == listOf("Colazione", "Postworkout", "Pranzo", "Spuntino", "Cena", "Prenanna"),
        "etichette elenco: ${options.map { it.second }}")
    // preimpostato sul pasto aperto, cambiabile da li'
    check(panelMealSelection("lunch", "dinner") == "dinner", "cambio pasto valido: pranzo -> cena")
    check(panelMealSelection("breakfast", "prenanna") == "prenanna", "cambio pasto valido: colazione -> prenanna")
    check(panelMealSelection("lunch", "lunch") == "lunch", "stesso pasto = nessun cambio")
    check(panelMealSelection("lunch", "brunch") == "lunch", "codice sconosciuto = nessun cambio (mai inventato)")
    check(panelMealSelection("lunch", "") == "lunch", "codice vuoto = nessun cambio")

    // (2)+(3) sorgenti della card e del Diario
    val card = File("app/src/main/java/it/evoluzione/evo4/ui/foodchat/FoodChatScreen.kt").readText()
    check(card.contains("ExposedDropdownMenuBox"), "card: elenco a scomparsa (ExposedDropdownMenuBox)")
    check(card.contains("panelMealOptions()"), "card: le voci dell'elenco vengono da panelMealOptions")
    check(card.contains("panelMealSelection(fixedMealType, code)"), "card: la scelta passa da panelMealSelection")
    check(card.contains("onFixedMealChange"), "card: il cambio pasto risale al chiamante")
    check(card.contains("\"Pasto fissato\""), "card: il campo elenco dichiara «Pasto fissato»")
    check(card.contains("PhotoCamera") && card.contains("contentDescription = \"Fotocamera\""),
        "card: tasto fotocamera ripristinato sulla riga")
    check(card.contains("ActivityResultContracts.TakePicture()"), "card: la fotocamera scatta in app (TakePicture)")
    check(card.contains("FileProvider.getUriForFile"), "card: file dello scatto via FileProvider")
    check(card.contains("filled.Mic") || card.contains("Icons.Filled.Mic"), "card: tasto microfono ripristinato")
    check(card.contains("contentDescription = \"Microfono\""), "card: microfono dichiarato")
    check(card.contains("RecognizerIntent.ACTION_RECOGNIZE_SPEECH"), "card: dettatura di sistema nel campo testo")
    check(card.contains("speechResultText("), "card: il dettato entra nel campo via speechResultText")
    check(card.contains("Icons.Filled.Image") && card.contains("QrCodeScanner"),
        "card: galleria e codice a barre restano sulla riga")
    // la foto della fotocamera entra nello stesso percorso della galleria
    val cameraBlock = card.substringAfter("val cameraLauncher").substringBefore("val photoPicker")
    check(cameraBlock.contains("handleOcrImage(uri)"), "card: lo scatto va a handleOcrImage come la galleria")
    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    check(diario.contains("onFixedMealChange = { panelMealCode = it }"),
        "Diario: il cambio dall'elenco rifissa il pannello sul nuovo pasto")

    // (3) misura tocchi: 6 flussi, tutti accorciati, valori attesi esatti
    check(DIARIO_TAP_FLOWS.size == 6, "i flussi misurati sono 6 (4 del 658 + fotocamera + voce)")
    val expected = mapOf(
        "testo" to (5 to 4), "foto" to (5 to 4), "barcode" to (3 to 2), "come ieri" to (4 to 3),
        "fotocamera" to (5 to 4), "voce" to (6 to 5))
    for (f in DIARIO_TAP_FLOWS) {
        val (b, a) = expected.getValue(f.name)
        check(f.beforeCount == b, "flusso ${f.name}: prima atteso $b, trovato ${f.beforeCount}")
        check(f.afterCount == a, "flusso ${f.name}: dopo atteso $a, trovato ${f.afterCount}")
        check(f.afterCount < f.beforeCount, "flusso ${f.name}: deve accorciarsi (${f.beforeCount} -> ${f.afterCount})")
    }

    println("DIARIO PANNELLO 661+662 OK — elenco a scomparsa (6 pasti, cambio valido/sconosciuto onesto), " +
        "fotocamera+microfono ripristinati; tocchi: " +
        DIARIO_TAP_FLOWS.joinToString("; ") { "${it.name} ${it.beforeCount}->${it.afterCount}" })
}
