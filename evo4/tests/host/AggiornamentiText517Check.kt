import it.evoluzione.evo4.ui.aggiornamenti.buildOtaState
import java.io.File

/**
 * Lotto 517 — rilievo E della verifica remota EVO4-826: testi tecnici
 * residui in «Aggiornamenti». Lo stato mostrato in testa alla schermata
 * deve essere breve e in linguaggio utente (una frase per fatto), e la
 * schermata non deve contenere i paragrafi tecnici segnalati sul campo.
 */
fun main() {
    val none = buildOtaState("0.1.0", 826, null, null, null, "2026-12-24T12:00")
    check(none.statusText == "Aggiornamenti da file APK. Nessuna versione piu' nuova indicata qui.") { "stato breve: ${none.statusText}" }
    check(none.statusText.length <= 90) { "stato corto: ${none.statusText.length}" }
    val banned = listOf("Istante di riferimento dichiarato", "mai «sei aggiornato» presunto",
        "non viene mai sostituito", "non calcolabile", "DICHIARATI", "canale OTA reale")
    check(banned.none { none.statusText.contains(it) }) { "niente gergo tecnico nello stato: ${none.statusText}" }

    // La schermata (sorgente) non deve piu' contenere i paragrafi segnalati.
    val screen = File("app/src/main/java/it/evoluzione/evo4/ui/aggiornamenti/AggiornamentiScreen.kt").readText()
    check(banned.none { screen.contains(it) }) { "schermata ripulita dai paragrafi tecnici" }
    check(screen.contains("Gli aggiornamenti arrivano come file APK.")) { "testo breve in testa presente" }
    println("AggiornamentiText517Check OK: stato Aggiornamenti breve e in linguaggio utente; paragrafi tecnici rimossi dalla schermata")
}
