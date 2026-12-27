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
    // E21 (lotto 671/672): l'elenco a scomparsa «Pasto fissato» e'
    // SOSTITUITO dalla scelta nel RIEPILOGO PASTI del Diario; la
    // logica pura 661 resta per lo storico, la card non la rende piu'.
    check(!card.contains("ExposedDropdownMenuBox"), "card E21: elenco a scomparsa sostituito dal riepilogo-scelta")
    check(!card.contains("\"Pasto fissato\""), "card E21: via il campo «Pasto fissato» (scelta nel riepilogo)")
    check(card.contains("PhotoCamera") && card.contains("CHAT_PLUS_MENU"),
        "card: fotocamera sotto il «+» del riquadro (E21)")
    check(card.contains("ActivityResultContracts.TakePicture()"), "card: la fotocamera scatta in app (TakePicture)")
    check(card.contains("FileProvider.getUriForFile"), "card: file dello scatto via FileProvider")
    check(card.contains("filled.Mic") || card.contains("Icons.Filled.Mic"), "card: tasto microfono ripristinato")
    check(card.contains("contentDescription = \"Microfono\""), "card: microfono dichiarato")
    check(card.contains("RecognizerIntent.ACTION_RECOGNIZE_SPEECH"), "card: dettatura di sistema nel campo testo")
    check(card.contains("speechResultText("), "card: il dettato entra nel campo via speechResultText")
    check(card.contains("Icons.Filled.Image") && card.contains("QrCodeScanner"),
        "card: galleria e codice a barre restano, sotto il «+» (E21)")
    // E21: lo scatto diventa ANTEPRIMA nel riquadro; all'invio va a
    // handleOcrImage come la galleria (stesso percorso di analisi).
    val cameraBlock = card.substringAfter("val cameraLauncher").substringBefore("val photoPicker")
    check(cameraBlock.contains("pendingPhotos = pendingPhotos + uri"), "card E21: lo scatto diventa anteprima")
    check(card.contains("photos.forEach { handleOcrImage(it) }"), "card E21: all'invio le anteprime vanno a handleOcrImage")
    val diario = File("app/src/main/java/it/evoluzione/evo4/ui/diario/DiarioScreen.kt").readText()
    check(diario.contains("panelMealCode == slot.mealType"),
        "Diario E21: la riga scelta nel riepilogo e' evidenziata ed e' la scelta del pasto")

    // (3) misura tocchi E21: vedi DiarioPratico658Check (stessa tabella)
    check(DIARIO_TAP_FLOWS.size == 6, "i flussi misurati sono 6")

    println("DIARIO PANNELLO 661+662/E21 OK — scelta pasto nel riepilogo (elenco sostituito, dichiarato), " +
        "fotocamera+microfono conservati; tocchi: " +
        DIARIO_TAP_FLOWS.joinToString("; ") { "${it.name} ${it.beforeCount}->${it.afterCount}" })
}
