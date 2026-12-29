import it.evoluzione.evo4.ui.altro.*
import java.io.File

/**
 * Lotto 946 (sezione B, rimozione 11, scheda n. 24): rimozione
 * schermata Ricerca alimenti (pacchetto ui/foodsearch Screen+ViewModel).
 * Il catalogo Altro non deve piu' contenere la voce «Ricerca alimenti»
 * ne' la rotta «foodsearch»; i file schermata/VM non devono esistere;
 * FoodSearchLogic (ricerca condivisa) RESTA, con FoodSearchStore/
 * FoodSearchRecentsStore definiti in essa.
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Ricerca alimenti" }) {
        "voce Ricerca alimenti ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "foodsearch" }) {
        "rotta foodsearch ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 23) { "catalogo Altro atteso a 23 voci dopo la rimozione: ${s.entries.size}" }
    val root = File("app/src/main/java/it/evoluzione/evo4")
    check(!File(root, "ui/foodsearch/FoodSearchScreen.kt").exists()) { "FoodSearchScreen.kt ancora presente" }
    check(!File(root, "ui/foodsearch/FoodSearchViewModel.kt").exists()) { "FoodSearchViewModel.kt ancora presente" }
    check(File(root, "ui/foodsearch/FoodSearchLogic.kt").exists()) { "FoodSearchLogic.kt deve restare (ricerca condivisa)" }
    val main = File(root, "MainActivity.kt").readText()
    check(!main.contains("showFoodSearch")) { "MainActivity cita ancora showFoodSearch" }
    check(!main.contains("FoodSearchScreen")) { "MainActivity cita ancora FoodSearchScreen" }
    check(main.contains("parseBarcodeCatalog")) { "MainActivity deve restare col catalogo condiviso parseBarcodeCatalog" }
    val wiring = File(root, "FoodToolsWiring.kt").readText()
    check(!wiring.contains("createFoodSearchViewModel")) { "FoodToolsWiring cita ancora createFoodSearchViewModel" }
    check(!wiring.contains("parseBarcodeCatalog")) { "FoodToolsWiring: parseBarcodeCatalog era solo di createFoodSearchViewModel, deve uscire dal wiring" }
    println("RimozioneRicercaAlimenti946Check OK")
}
