import it.evoluzione.evo4.ui.altro.*
import it.evoluzione.evo4.ui.sicurezza.*

/**
 * Lotto 939 (sezione B, scheda n. 24): rimozione schermata Sicurezza.
 * Il catalogo Altro non deve piu' contenere la voce «Sicurezza» ne' la
 * rotta «sicurezza»; la SicurezzaLogic resta archiviata nel repo e
 * funzionante (mandato espresso del dossier unico, sezione B/D).
 * Scritto PRIMA della rimozione (rosso atteso sul codice pre-lotto).
 */
fun main() {
    val s = buildAltroState(localDays = 0, planCount = 0)
    check(s.entries.none { it.label == "Sicurezza" }) {
        "voce Sicurezza ancora nel catalogo Altro: ${s.entries.map { it.label }}"
    }
    check(s.entries.none { routeFor(it) == "sicurezza" }) {
        "rotta sicurezza ancora presente nel catalogo Altro"
    }
    check(s.entries.size == 30) { "catalogo Altro atteso a 30 voci dopo le rimozioni fino al lotto 940: ${s.entries.size}" }
    check(s.entries.map { it.label }.take(3) == listOf("Evoluzione", "Storici", "Impostazioni")) {
        "testa del catalogo invariata: ${s.entries.map { it.label }.take(3)}"
    }
    // Logic archiviata: presente e funzionante (stato di fabbrica onesto).
    val stOff = buildSicurezzaState(SicurezzaPrefs(), biometricAvailable = false)
    check(!stOff.active && stOff.statusText.contains("non attivo")) {
        "SicurezzaLogic archiviata: stato default atteso non attivo: ${stOff.statusText}"
    }
    check(validateNewPin("5820") == null && validateNewPin("1234") != null) {
        "SicurezzaLogic archiviata: validazione PIN invariata"
    }
    println("RimozioneSicurezza939Check OK")
}
