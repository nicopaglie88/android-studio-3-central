import it.evoluzione.evo4.ui.altro.*
import java.io.File

/**
 * Lotto 944 (sezione B, rimozione 10, scheda n. 24): rimozione
 * schermata Barcode (pacchetto ui/barcode Screen+ViewModel).
 * Il catalogo Altro non deve piu' contenere la voce «Barcode»
 * ne' la rotta «barcode»; i file schermata/VM non devono esistere;
 * BarcodeLogic (catalogo condiviso) RESTA.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Barcode" }) {
        "voce Barcode ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "barcode" }) {
        "rotta barcode ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 23) { "catalogo Altro atteso a 24 voci dopo la rimozione: ${s.entries.size}" }
    val root = File("app/src/main/java/it/evoluzione/evo4")
    check(!File(root, "ui/barcode/BarcodeScreen.kt").exists()) { "BarcodeScreen.kt ancora presente" }
    check(!File(root, "ui/barcode/BarcodeViewModel.kt").exists()) { "BarcodeViewModel.kt ancora presente" }
    check(File(root, "ui/barcode/BarcodeLogic.kt").exists()) { "BarcodeLogic.kt deve restare (catalogo condiviso)" }
    val main = File(root, "MainActivity.kt").readText()
    check(!main.contains("showBarcode")) { "MainActivity cita ancora showBarcode" }
    check(!main.contains("BarcodeScreen")) { "MainActivity cita ancora BarcodeScreen" }
    check(main.contains("parseBarcodeCatalog")) { "MainActivity deve restare col catalogo condiviso parseBarcodeCatalog" }
    val wiring = File(root, "FoodToolsWiring.kt").readText()
    check(!wiring.contains("createBarcodeViewModel")) { "FoodToolsWiring cita ancora createBarcodeViewModel" }
    check(!wiring.contains("parseBarcodeCatalog")) { "FoodToolsWiring: parseBarcodeCatalog uscito col lotto 946 (era solo di createFoodSearchViewModel); resta in MainActivity" }
    println("RimozioneBarcode944Check OK")
}
