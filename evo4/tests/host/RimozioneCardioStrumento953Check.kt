import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.cardio.measuredMaxHr
import it.evoluzione.evo4.ui.impostazioni.fcMaxSettingsText
import java.io.File

/**
 * Lotto 953 (sezione B, rimozione 13, scheda n. 24): rimozione della
 * schermata Cardio-strumento (ui/cardio Screen+ViewModel) e delle sue
 * sedute proprie dichiarate a mano. Il catalogo Altro non deve piu'
 * contenere la voce «Cardio» ne' la rotta «cardio»; CardioLogic e
 * CardioLiveLogic RESTANO (mandato del dossier); il riferimento FCmax
 * resta leggibile dalla sede Impostazioni (lotto 929).
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Cardio" }) {
        "voce Cardio ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "cardio" }) {
        "rotta cardio ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 22) { "catalogo Altro atteso a 22 voci dopo la rimozione: ${s.entries.size}" }
    val root = File("app/src/main/java/it/evoluzione/evo4")
    check(!File(root, "ui/cardio/CardioScreen.kt").exists()) { "CardioScreen.kt ancora presente" }
    check(!File(root, "ui/cardio/CardioViewModel.kt").exists()) { "CardioViewModel.kt ancora presente" }
    check(File(root, "ui/cardio/CardioLogic.kt").exists()) { "CardioLogic.kt deve restare (mandato dossier)" }
    check(File(root, "ui/cardio/CardioLiveLogic.kt").exists()) { "CardioLiveLogic.kt deve restare (mandato dossier)" }
    val main = File(root, "MainActivity.kt").readText()
    check(!main.contains("showCardio")) { "MainActivity cita ancora showCardio" }
    check(!main.contains("CardioScreen")) { "MainActivity cita ancora CardioScreen" }
    check(!main.contains("createCardioViewModel")) { "MainActivity cita ancora createCardioViewModel" }
    check(main.contains("readCardioMaxHrReference")) {
        "MainActivity deve leggere il riferimento FCmax dallo store condiviso per la riga live"
    }
    val wiring = File(root, "FoodToolsWiring.kt").readText()
    check(!wiring.contains("createCardioViewModel")) { "FoodToolsWiring cita ancora createCardioViewModel" }
    check(!wiring.contains("ui.cardio")) { "FoodToolsWiring importa ancora ui.cardio" }
    val settingsWiring = File(root, "SettingsWiring.kt").readText()
    check(settingsWiring.contains("readCardioMaxHrReference")) {
        "SettingsWiring deve offrire la lettura del riferimento FCmax condiviso"
    }
    check(fcMaxSettingsText(measuredMaxHr(185)).contains("185")) {
        "testo FCmax in Impostazioni deve restare calcolabile dalla Logic rimasta"
    }
    println("RimozioneCardioStrumento953Check OK")
}
